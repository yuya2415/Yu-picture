package com.yy.yupicture.controller;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.yy.yupicture.annotation.AuthCheck;
import com.yy.yupicture.api.aliyunai.AliYunAiApi;
import com.yy.yupicture.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.yy.yupicture.api.aliyunai.model.GetOutPaintingTaskResponse;
import com.yy.yupicture.api.imageSearch.ImageSearchApiFacade;
import com.yy.yupicture.api.imageSearch.model.ImageSearchResult;
import com.yy.yupicture.common.BaseResponse;
import com.yy.yupicture.common.DeleteRequest;
import com.yy.yupicture.common.ResultUtil;
import com.yy.yupicture.constant.UserConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.exception.ThrowUtil;
import com.yy.yupicture.manager.auth.SpaceUserAuthManager;
import com.yy.yupicture.manager.auth.StpKit;
import com.yy.yupicture.manager.auth.annotation.SaSpaceCheckPermission;
import com.yy.yupicture.manager.auth.model.SpaceUserPermissionConstant;
import com.yy.yupicture.model.dto.picture.*;
import com.yy.yupicture.model.entity.Space;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.enums.PictureReviewStatusEnum;
import com.yy.yupicture.model.vo.PictureVO;
import com.yy.yupicture.service.PictureService;
import com.yy.yupicture.service.SpaceService;
import com.yy.yupicture.service.UserService;
import com.yy.yupicture.model.entity.Picture;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/picture")
public class PictureController {
    @Resource
    private PictureService pictureService;
    @Resource
    private UserService userService;
    @Resource
    private SpaceService spaceService;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private HttpServletRequest request;
    @Resource
    private AliYunAiApi aliYunAiApi;
    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;


    private final Cache<String, String> Local_CACHE = Caffeine.newBuilder()
            .initialCapacity(1024)
            .maximumSize(100L)
            // 5 分钟后过期
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .build();

    /**
     * 创建 AI 扩图任务
     */
    @PostMapping("/out_painting/create_task")
    @SaSpaceCheckPermission(value= SpaceUserPermissionConstant.PICTURE_EDIT)
    public BaseResponse<CreateOutPaintingTaskResponse> createPictureOutPaintingTask(@RequestBody CreatePictureOutPaintingTaskRequest createPictureOutPaintingTaskRequest,
                                                                                    HttpServletRequest request) {
        if (createPictureOutPaintingTaskRequest == null || createPictureOutPaintingTaskRequest.getPictureId() == null) {
            throw new MyException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        CreateOutPaintingTaskResponse response = pictureService.createPictureOutPaintingTask(createPictureOutPaintingTaskRequest, loginUser);
        return ResultUtil.success(response);
    }

    /**
     * 查询 AI 扩图任务
     */
    @GetMapping("/out_painting/get_task")
    public BaseResponse<GetOutPaintingTaskResponse> getPictureOutPaintingTask(String taskId) {
        ThrowUtil.throwIf(StrUtil.isBlank(taskId), ErrorCode.PARAMS_ERROR);
        GetOutPaintingTaskResponse task = aliYunAiApi.getOutPaintingTask(taskId);
        return ResultUtil.success(task);
    }




    @PostMapping("/search/color")
    @SaSpaceCheckPermission(value= SpaceUserPermissionConstant.PICTURE_VIEW)
    public BaseResponse<List<PictureVO>> searchByColor(@RequestBody PictureSearchByColorRequest pictureSearchByColorRequest, HttpServletRequest request) {
        ThrowUtil.throwIf(pictureSearchByColorRequest== null, ErrorCode.PARAMS_ERROR);
       List<PictureVO> result = pictureService.searchPictureByColor(pictureSearchByColorRequest.getSpaceId(), pictureSearchByColorRequest.getPicColor(), userService.getLoginUser( request));
       return ResultUtil.success(result);
    }

    /**
     * 以图搜图
     *
     * @param  pictureSearchByPictureRequest
     * @return List<ImageSearchResult>
     */
    @PostMapping("/search/picture")
    public BaseResponse<List<ImageSearchResult>> searchByPicture(@RequestBody PictureSearchByPictureRequest  pictureSearchByPictureRequest) {
        ThrowUtil.throwIf(pictureSearchByPictureRequest== null, ErrorCode.PARAMS_ERROR);
        Long pictureId = pictureSearchByPictureRequest.getPictureId();
        ThrowUtil.throwIf(pictureId <= 0||pictureId==null, ErrorCode.PARAMS_ERROR);
        Picture picture = pictureService.getById(pictureId);
        ThrowUtil.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        List<ImageSearchResult> imageSearchResults = ImageSearchApiFacade.searchImage(picture.getUrl());
        return ResultUtil.success(imageSearchResults);
    }




    /**
     * 获取列表（封装类）多级缓存实现方案
     *
     * @param pictureQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page/vo/cache")
    public BaseResponse<Page<PictureVO>> listPictureVOByPageWithCache(@RequestBody PictureQueryRequest pictureQueryRequest, HttpServletRequest request) {
        long pageNum = pictureQueryRequest.getPageNum();
        long size = pictureQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtil.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 普通用户默认只能查看已过审的数据
        pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());


        // 构建缓存 key
        String queryCondition = JSONUtil.toJsonStr(pictureQueryRequest);
        String hashKey = DigestUtils.md5DigestAsHex(queryCondition.getBytes());
        String cacheKey = "yupicture:listPictureVOByPage:" + hashKey;
        //1.获取本地缓存
        String cachedValue = Local_CACHE.getIfPresent(cacheKey);
        if (cachedValue != null) {
            // 如果缓存命中，返回结果
            Page<PictureVO> cachedPage = JSONUtil.toBean(cachedValue, Page.class);
            return ResultUtil.success(cachedPage);
        }
        //2.查询分布式缓存redis
        ValueOperations<String, String> valueOps = stringRedisTemplate.opsForValue();
        cachedValue = stringRedisTemplate.opsForValue().get(cacheKey);
        if (cachedValue != null) {
            // 如果缓存命中，存入本地缓存
            Local_CACHE.put(cacheKey, cachedValue);
            Page<PictureVO> cachedPage = JSONUtil.toBean(cachedValue, Page.class);
            return ResultUtil.success(cachedPage);
        }

        //3.都为命中，查询数据库
        Page<Picture> picturePageForRedis = pictureService.page(new Page<>(pageNum, size),
                pictureService.getQueryWrapper(pictureQueryRequest));
        // 获取封装类
        Page<PictureVO> pictureVOPage = pictureService.getPictureVOPage(picturePageForRedis, request);
        String cacheValue = JSONUtil.toJsonStr(pictureVOPage);

        //更新本地缓存
        Local_CACHE.put(cacheKey, cacheValue);

        // 存入 Redis 缓存，5 - 10 分钟随机过期，防止雪崩
        int cacheExpireTime = 300 + RandomUtil.randomInt(0, 300);
        valueOps.set(cacheKey, cacheValue, cacheExpireTime, TimeUnit.SECONDS);

        // 返回结果
        return ResultUtil.success(pictureVOPage);
    }

    @PostMapping("/upload/batch")
    public BaseResponse<Integer> uploadPictureByBatch(@RequestBody PictureUploadByBatchRequest pictureUploadByBatchRequest, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtil.success(pictureService.uploadPictureByBatch(pictureUploadByBatchRequest, loginUser));
    }

    /**
     * 图片上传  图片上传如果是大文件，需要在配置调大Tomcat的允许范围，默认为1MB:
     * spring-servlet.multipart.max-file-size=
     *
     * @param multipartFile
     * @param pictureUploadRequest
     * @param request
     * @return
     */
    @PostMapping("/upload")
    @SaSpaceCheckPermission(value= SpaceUserPermissionConstant.PICTURE_UPLOAD)
    public BaseResponse<PictureVO> uploadPicture(@RequestPart("file") MultipartFile multipartFile, PictureUploadRequest pictureUploadRequest, HttpServletRequest request) {
        return ResultUtil.success(pictureService.uploadPicture(multipartFile, pictureUploadRequest, userService.getLoginUser(request)));
    }

    @PostMapping("/upload/url")
    @SaSpaceCheckPermission(value= SpaceUserPermissionConstant.PICTURE_UPLOAD)
    public BaseResponse<PictureVO> uploadPictureByUrl(@RequestBody PictureUploadRequest pictureUploadRequest, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        String fileUrl = pictureUploadRequest.getFileUrl();
        PictureVO  pictureVO=pictureService.uploadPicture(fileUrl, pictureUploadRequest, loginUser);
        return ResultUtil.success(pictureVO);
    }


    /**
     * 删除图片
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    @SaSpaceCheckPermission(value= SpaceUserPermissionConstant.PICTURE_DELETE)
    public BaseResponse<Boolean> deletePicture(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        long pictureId = deleteRequest.getId();
        pictureService.deletePicture(pictureId, userService.getLoginUser(request));
        return ResultUtil.success(true);
    }


    /**
     * 更新图片
     *
     * @param pictureUpdateRequest
     * @param request
     * @return
     */
    @PostMapping("/update")
    public BaseResponse<Boolean> updatePicture(@RequestBody PictureUpdateRequest pictureUpdateRequest, HttpServletRequest request) {
        if (pictureUpdateRequest == null || pictureUpdateRequest.getId() <= 0)
            throw new MyException(ErrorCode.PARAMS_ERROR);
        Picture picture =new Picture();
        BeanUtils.copyProperties(pictureUpdateRequest,picture);

        picture.setTags(JSONUtil.toJsonStr(pictureUpdateRequest.getTags()));

        pictureService.validPicture( picture);

        long id = pictureUpdateRequest.getId();
        Picture oldPicture = pictureService.getById(id);
        ThrowUtil.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);

        User loginUser = userService.getLoginUser(request);
        if(!userService.isAdmin(loginUser)&&!picture.getUserId().equals(loginUser.getId()))
            throw new MyException(ErrorCode.NO_AUTH_ERROR);

        pictureService.fillReviewParamS(picture, loginUser);

        boolean b = pictureService.updateById(picture);
        ThrowUtil.throwIf(!b, ErrorCode.OPERATION_ERROR);
        return ResultUtil.success(true);
    }

    /**
     * 获取图片
     *
     * @param id
     * @return
     */
    @GetMapping("/get")
    public BaseResponse<PictureVO> getPictureById(long id) {
        if (id <= 0)
            throw new MyException(ErrorCode.PARAMS_ERROR);
        Picture picture = pictureService.getById(id);
        ThrowUtil.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        Long spaceId = picture.getSpaceId();
        if(spaceId!=null)
        {
            User loginUser = userService.getLoginUser(request);
            pictureService.checkPictureAuth(picture, loginUser);
        }
        return ResultUtil.success(pictureService.getPictureVO(picture));
    }

    /**
     * 获取图片VO--用户获取
     *
     * @param id
     * @return
     */
    @GetMapping("/get/vo")
    public BaseResponse<PictureVO> getPictureVOById(long id) {
        if (id <= 0)
            throw new MyException(ErrorCode.PARAMS_ERROR);
        Picture picture = pictureService.getById(id);
        ThrowUtil.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);

        //空间图片，需要检验
        Long spaceId = picture.getSpaceId();
        Space space = null;
        if(spaceId!=null)
        {
            boolean hasPermission = StpKit.SPACE.hasPermission(SpaceUserPermissionConstant.PICTURE_VIEW);
            ThrowUtil.throwIf(!hasPermission, ErrorCode.NO_AUTH_ERROR);
            space = spaceService.getById(spaceId);
            ThrowUtil.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        List<String> permissionList = spaceUserAuthManager.getPermissionList(space,loginUser);
       PictureVO pictureVO = pictureService.getPictureVO(picture);
       pictureVO.setPermissionList(permissionList);
       return ResultUtil.success(pictureVO);
    }

    /**
     * 分页获取图片列表
     *
     * @param pictureQueryRequest
     * @return
     */
    @PostMapping("/list/page/vo")
    public BaseResponse<Page<PictureVO>> listPictureVOByPage(@RequestBody PictureQueryRequest pictureQueryRequest, HttpServletRequest request) {
        long current = pictureQueryRequest.getPageNum();
        long size = pictureQueryRequest.getPageSize();

        //限制爬虫
        ThrowUtil.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        Long spaceId=pictureQueryRequest.getSpaceId();
        if(spaceId!=null)
        {
           boolean hasPermission = StpKit.SPACE.hasPermission(SpaceUserPermissionConstant.PICTURE_VIEW);
           if(!hasPermission)
               throw new MyException(ErrorCode.NO_AUTH_ERROR);
        }
        else {
            //普通用户只能查看已经过审的公共图片
            pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());
            pictureQueryRequest.setNullSpaceId(true);
        }
        Page< Picture> page = pictureService.page(new Page<>(current, size),
                pictureService.getQueryWrapper(pictureQueryRequest));
        return ResultUtil.success(pictureService.getPictureVOPage(page,request));
    }

    /**
     * 编辑图片
     *
     * @param pictureEditRequest
     * @param request
     * @return
     */
    @PostMapping("/edit")
    @SaSpaceCheckPermission(value= SpaceUserPermissionConstant.PICTURE_EDIT)
    public BaseResponse<Boolean> editPicture(@RequestBody PictureEditRequest pictureEditRequest, HttpServletRequest request) {
        pictureService.editPicture(pictureEditRequest, userService.getLoginUser(request));
        return ResultUtil.success(true);
    }

    /**
     * 图片审核
     *
     * @param pictureReviewRequest
     * @param request
     * @return
     */
    @PostMapping("/review")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> reviewPicture(@RequestBody PictureReviewRequest pictureReviewRequest,HttpServletRequest  request) {
        ThrowUtil.throwIf(pictureReviewRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        pictureService.doPictureReview(pictureReviewRequest,loginUser);
        return ResultUtil.success(true);
    }
}

