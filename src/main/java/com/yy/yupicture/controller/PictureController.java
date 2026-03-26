package com.yy.yupicture.controller;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yy.yupicture.annotation.AuthCheck;
import com.yy.yupicture.common.BaseResponse;
import com.yy.yupicture.common.DeleteRequest;
import com.yy.yupicture.common.ResultUtil;
import com.yy.yupicture.constant.UserConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.exception.ThrowUtil;
import com.yy.yupicture.model.dto.picture.*;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.enums.PictureReviewStatusEnum;
import com.yy.yupicture.model.vo.PictureVO;
import com.yy.yupicture.service.PictureService;
import com.yy.yupicture.service.UserService;
import com.yy.yupicture.model.entity.Picture;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Date;

@RestController
@RequestMapping("/picture")
public class PictureController {
    @Resource
    private PictureService pictureService;
    @Resource
    private UserService userService;

    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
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
    @AuthCheck
    @PostMapping("/upload")
    public BaseResponse<PictureVO> uploadPicture(@RequestPart("file") MultipartFile multipartFile, PictureUploadRequest pictureUploadRequest, HttpServletRequest request) {
        return ResultUtil.success(pictureService.uploadPicture(multipartFile, pictureUploadRequest, userService.getLoginUser(request)));
    }

    @PostMapping("/upload/url")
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
    public BaseResponse<Boolean> deletePicture(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0)
            throw new MyException(ErrorCode.PARAMS_ERROR);
        long id = deleteRequest.getId();
        User loginUser = userService.getLoginUser(request);
        Picture picture = pictureService.getById(id);
        ThrowUtil.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        ThrowUtil.throwIf(!picture.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser), ErrorCode.NO_AUTH_ERROR);
        boolean b = pictureService.removeById(id);
        ThrowUtil.throwIf(!b, ErrorCode.OPERATION_ERROR);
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
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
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
        return ResultUtil.success(pictureService.getPictureVO(picture));
    }

    /**
     * 分页获取图片列表
     *
     * @param pictureQueryRequest
     * @return
     */
    @PostMapping("/list/page")
    public BaseResponse<Page<PictureVO>> listPictureVOByPage(@RequestBody PictureQueryRequest pictureQueryRequest, HttpServletRequest request) {
        long current = pictureQueryRequest.getPageNum();
        long size = pictureQueryRequest.getPageSize();

        //限制爬虫
        ThrowUtil.throwIf(size > 20, ErrorCode.PARAMS_ERROR);

        pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.REVIEWING.getValue());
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
    @AuthCheck
    @PostMapping("/edit")
    public BaseResponse<Boolean> editPicture(@RequestBody PictureEditRequest pictureEditRequest, HttpServletRequest request) {
        if (pictureEditRequest == null || pictureEditRequest.getId() <= 0)
            throw new MyException(ErrorCode.PARAMS_ERROR);
        Picture picture = new Picture();
        //转换到 Picture
        BeanUtils.copyProperties(pictureEditRequest,picture);

        picture.setTags(JSONUtil.toJsonStr(pictureEditRequest.getTags()));
        //更新时间
        picture.setEditTime(new Date());

        pictureService.validPicture( picture);
        //判断是否存在
        Picture oldPicture = pictureService.getById(pictureEditRequest.getId());
        ThrowUtil.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
        //判断权限--仅管理员或本人可修改
        User loginUser = userService.getLoginUser(request);
        if (!oldPicture.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser))
            throw new MyException(ErrorCode.NO_AUTH_ERROR);
        pictureService.fillReviewParamS(picture, loginUser);
        //修改
        boolean b = pictureService.updateById(picture);
        ThrowUtil.throwIf(!b, ErrorCode.OPERATION_ERROR);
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

