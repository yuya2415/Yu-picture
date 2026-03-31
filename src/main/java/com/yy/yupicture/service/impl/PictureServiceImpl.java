package com.yy.yupicture.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.ObjectUtils;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.xiaoymin.knife4j.core.util.StrUtil;
import com.qcloud.cos.COSClient;
import com.yy.yupicture.api.aliyunai.AliYunAiApi;
import com.yy.yupicture.api.aliyunai.model.CreateOutPaintingTaskRequest;
import com.yy.yupicture.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.yy.yupicture.config.COSClientConfig;
import com.yy.yupicture.constant.OrderConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.exception.ThrowUtil;
import com.yy.yupicture.manager.upload.FilePictureUpload;
import com.yy.yupicture.manager.upload.PictureUploadTemplate;
import com.yy.yupicture.manager.upload.UrlPictureUpload;
import com.yy.yupicture.model.dto.file.UploadPictureResult;
import com.yy.yupicture.model.dto.picture.*;
import com.yy.yupicture.model.entity.Space;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.enums.PictureReviewStatusEnum;
import com.yy.yupicture.model.vo.PictureVO;
import com.yy.yupicture.service.SpaceService;
import com.yy.yupicture.service.UserService;
import com.yy.yupicture.model.entity.Picture;
import com.yy.yupicture.service.PictureService;
import com.yy.yupicture.mapper.PictureMapper;
import com.yy.yupicture.utils.ColorSimilarUtils;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.BeanUtils;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.awt.*;
import java.io.IOException;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
* @author 86177
* @description 针对表【picture(图片)】的数据库操作Service实现
* @createDate 2026-03-23 11:10:56
*/
@Service
@Slf4j
public class PictureServiceImpl extends ServiceImpl<PictureMapper, Picture>
    implements PictureService{
    @Resource
    private UserService userService;
    @Resource
    private UrlPictureUpload urlPictureUpload;
    @Resource
    private FilePictureUpload filePictureUpload;
    @Resource
    private COSClientConfig cosClientConfig;
    @Resource
    private COSClient cosClient;
    @Resource
    private SpaceService spaceService;
    @Resource
    private TransactionTemplate transactionTemplate;
    @Resource
    private AliYunAiApi aliYunAiApi;



    @Override
    public CreateOutPaintingTaskResponse createPictureOutPaintingTask(CreatePictureOutPaintingTaskRequest createPictureOutPaintingTaskRequest, User loginUser) {
        // 获取图片信息
        Long pictureId = createPictureOutPaintingTaskRequest.getPictureId();
        Picture picture = Optional.ofNullable(this.getById(pictureId))
                .orElseThrow(() -> new MyException(ErrorCode.NOT_FOUND_ERROR, "图片不存在"));
        // 校验权限，已经改为使用注解鉴权
//        checkPictureAuth(loginUser, picture);
        // 创建扩图任务
        CreateOutPaintingTaskRequest createOutPaintingTaskRequest = new CreateOutPaintingTaskRequest();
        CreateOutPaintingTaskRequest.Input input = new CreateOutPaintingTaskRequest.Input();
        input.setImageUrl(picture.getUrl());
        createOutPaintingTaskRequest.setInput(input);
        createOutPaintingTaskRequest.setParameters(createPictureOutPaintingTaskRequest.getParameters());
        // 创建任务
        return aliYunAiApi.createOutPaintingTask(createOutPaintingTaskRequest);
    }

    @Override
    public List<PictureVO> searchPictureByColor(Long spaceId, String picColor, User loginUser) {
        // 1. 校验参数
        ThrowUtil.throwIf(spaceId == null || StrUtil.isBlank(picColor), ErrorCode.PARAMS_ERROR);
//        ThrowUtil.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 2. 校验空间权限
        Space space = spaceService.getById(spaceId);
        ThrowUtil.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        if (!space.getUserId().equals(loginUser.getId())) {
            throw new MyException(ErrorCode.NO_AUTH_ERROR, "没有空间访问权限");
        }
        // 3. 查询该空间下的所有图片（必须要有主色调）
        List<Picture> pictureList = this.lambdaQuery()
                .eq(Picture::getSpaceId, spaceId)
                .isNotNull(Picture::getPicColor)
                .list();
        // 如果没有图片，直接返回空列表
        if (CollUtil.isEmpty(pictureList)) {
            return new ArrayList<>();
        }
        // 将颜色字符串转换为主色调
        Color targetColor = Color.decode(picColor);
        // 4. 计算相似度并排序
        List<Picture> sortedPictureList = pictureList.stream()
                .sorted(Comparator.comparingDouble(picture -> {
                    String hexColor = picture.getPicColor();
                    // 没有主色调的图片会默认排序到最后
                    if (StrUtil.isBlank(hexColor)) {
                        return Double.MAX_VALUE;
                    }
                    Color pictureColor = Color.decode(hexColor);
                    // 计算相似度
                    // 越大越相似
                    return -ColorSimilarUtils.calculateSimilarity(targetColor, pictureColor);
                }))
                .limit(12) // 取前 12 个
                .collect(Collectors.toList());
        // 5. 返回结果
        return sortedPictureList.stream()
                .map(PictureVO::objToVo)
                .collect(Collectors.toList());
    }

    @Async
    @Override
    public void clearPictureFile(Picture oldPicture) {
        ThrowUtil.throwIf(ObjUtil.isNull(oldPicture), ErrorCode.PARAMS_ERROR);
        String pictureUrl=oldPicture.getUrl();
        //查看图片是否被多条记录引用
        long count = this.lambdaQuery().eq(Picture::getUrl, pictureUrl).count();
        ThrowUtil.throwIf(count > 1, ErrorCode.OPERATION_ERROR, "图片被引用，请先删除引用");
        //获取上传到OSS的key，url去掉域名部分
        String key = pictureUrl.substring(cosClientConfig.getHost().length());
        if (StringUtils.isNotBlank(key)) {
            cosClient.deleteObject(cosClientConfig.getBucket(), key);
        }
        String thumbnailUrl = oldPicture.getThumbnailUrl();
        if (StringUtils.isNotBlank(thumbnailUrl)) {
            String thumbnailKey = thumbnailUrl.substring(cosClientConfig.getHost().length());
            cosClient.deleteObject(cosClientConfig.getBucket(), thumbnailKey);
        }

    }

    @Override
    public PictureVO uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, User loginUser) {
//        //1.判断用户是否登录
//        ThrowUtil.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR);
        ThrowUtil.throwIf(inputSource == null, ErrorCode.PARAMS_ERROR, "图片源不能为空");

        //2.判断图片是新增还是更新
        Long picId = null;
        if (pictureUploadRequest != null) {
            picId = pictureUploadRequest.getId();
        }
        //空间相关
        Long spaceId = pictureUploadRequest.getSpaceId();
        if(spaceId!=null){
            Space space = spaceService.getById(spaceId);
            ThrowUtil.throwIf(space == null, ErrorCode.PARAMS_ERROR, "空间不存在");
            ThrowUtil.throwIf(!space.getUserId().equals(loginUser.getId()), ErrorCode.NO_AUTH_ERROR, "无空间权限");
            ThrowUtil.throwIf(space.getTotalCount()>=space.getMaxCount(), ErrorCode.OPERATION_ERROR, "空间大小已满");
            ThrowUtil.throwIf(space.getTotalSize()>=space.getMaxSize(), ErrorCode.OPERATION_ERROR, "空间图片数已达上限");
        }

        //更新就判断图片是否存在
        if (picId != null) {
            Picture picture = this.getById(picId);
            ThrowUtil.throwIf(picture == null, ErrorCode.PARAMS_ERROR, "图片不存在");
//            //本人或者管理员
//            if (!picture.getUserId().equals(loginUser.getId())&&!userService.isAdmin(loginUser)) {
//                throw new MyException(ErrorCode.NO_AUTH_ERROR);
//            }
            //检验空间是否一致 ，没传spaceId，则使用图片空间id
            if (spaceId == null) {
                if(picture.getSpaceId()!=null)
                    spaceId = picture.getSpaceId();
            }
            else if (!picture.getSpaceId().equals(spaceId)) {
                throw new MyException(ErrorCode.NO_AUTH_ERROR, "空间id不一致");
            }

        }

        //3.上传图片
//        //前缀区分公共和私有, 用户id划分目录
//        String uploadPathPrefix = String.format("pubilc/%s", loginUser.getId());
//        PictureUploadTemplate pictureUploadTemplate = filePictureUpload;
//        if(inputSource instanceof String)
//            pictureUploadTemplate = urlPictureUpload;
//        UploadPictureResult uploadPictureResult = pictureUploadTemplate.uploadPicture(inputSource, uploadPathPrefix);

        //3.根据用户id划分目录=》空间id划分目录
        String uploadPathPrefix;
        if(spaceId==null)
            uploadPathPrefix = String.format("public/%s", loginUser.getId());
        else
            uploadPathPrefix = String.format("space/%s", spaceId);

        PictureUploadTemplate pictureUploadTemplate = filePictureUpload;
        if(inputSource instanceof String)
            pictureUploadTemplate = urlPictureUpload;
        UploadPictureResult uploadPictureResult = pictureUploadTemplate.uploadPicture(inputSource, uploadPathPrefix);

        //保存图片信息
        Picture picture = new Picture();
        picture.setUserId(loginUser.getId());
        picture.setSpaceId(spaceId);
        BeanUtils.copyProperties(uploadPictureResult, picture);//拷贝属性的前提是字段名称完全一致，不一致会导致SQL错误或者信息漏掉
        picture.setUrl(uploadPictureResult.getUrl());
        picture.setThumbnailUrl(uploadPictureResult.getThumbnailUrl());
        log.info("picture={}", uploadPictureResult);
        String picName=uploadPictureResult.getName();
        this.fillReviewParamS(picture, loginUser);
        //允许自己设置名字而不是完全依赖解析结果
        if(StrUtil.isNotBlank(pictureUploadRequest.getPicName()))
            picName=pictureUploadRequest.getPicName();
        picture.setName(picName);

        //4.操作数据库
        //如果是更新
        if (picId != null) {
            //更新时间
            picture.setId(picId);
            picture.setEditTime(new Date());
        }
        //插入数据库
        Long finalSpaceId = spaceId;
        transactionTemplate.execute(status ->  {
            boolean result = this.saveOrUpdate(picture);
            ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR, "上传图片失败");
            if (finalSpaceId!= null)
            {
                boolean update=spaceService.lambdaUpdate().eq(Space::getId, finalSpaceId).
                        setSql("total_count=total_count+1")
                        .setSql("total_size=total_size+" + uploadPictureResult.getPicSize())
                        .update();
                        ThrowUtil.throwIf(!update, ErrorCode.OPERATION_ERROR, "额度信息更新失败");
            }
            return picture;
        });
        return PictureVO.objToVo(picture);

    }

    @Override
    public QueryWrapper<Picture> getQueryWrapper(PictureQueryRequest pictureQueryRequest) {
        if (pictureQueryRequest == null) {
            return null;
        }
        List< String> tags= pictureQueryRequest.getTags();
        String sortField = pictureQueryRequest.getSortField();
        String searchText= pictureQueryRequest.getSearchText();
        Integer reviewStatus = pictureQueryRequest.getReviewStatus();
        String reviewMessage = pictureQueryRequest.getReviewMessage();
        Long reviewerId = pictureQueryRequest.getReviewerId();
        Long userId = pictureQueryRequest.getUserId();
        Long id = pictureQueryRequest.getId();
        String category = pictureQueryRequest.getCategory();
        String introduction = pictureQueryRequest.getIntroduction();
        String name = pictureQueryRequest.getName();
        Long spaceId = pictureQueryRequest.getSpaceId();
        Date startEditTime = pictureQueryRequest.getStartEditTime();
        Date endEditTime = pictureQueryRequest.getEndEditTime();
        boolean nullSpaceId = pictureQueryRequest.isNullSpaceId();//

        QueryWrapper<com.yy.yupicture.model.entity.Picture> queryWrapper = new QueryWrapper<>();

        //多字段搜索
        if(StrUtil.isNotBlank(searchText))
        {  //拼接搜索字段  and (name like "%xxx%" or name like "%xxx%")
            queryWrapper.and(qw -> qw.like("name", searchText).or().like("introduction", searchText));
        }

        queryWrapper.eq(ObjectUtils.isNotEmpty(id), "id", id);
        queryWrapper.eq(ObjectUtils.isNotEmpty(userId),"userId",userId);
        queryWrapper.like(ObjectUtils.isNotEmpty(name), "name", name);
        queryWrapper.like(ObjectUtils.isNotEmpty(introduction), "introduction", introduction);
        queryWrapper.eq(ObjectUtils.isNotEmpty(category), "category", category);
        queryWrapper.eq(ObjectUtils.isNotEmpty(pictureQueryRequest.getPicHeight()), "picHeight", pictureQueryRequest.getPicHeight());
        queryWrapper.eq(ObjectUtils.isNotEmpty(pictureQueryRequest.getPicWidth()), "picWidth", pictureQueryRequest.getPicWidth());
        queryWrapper.eq(ObjectUtils.isNotEmpty(pictureQueryRequest.getPicScale()), "picScale", pictureQueryRequest.getPicScale());
        queryWrapper.eq(ObjectUtils.isNotEmpty(pictureQueryRequest.getPicFormat()), "picFormat", pictureQueryRequest.getPicFormat());
        queryWrapper.eq(ObjectUtils.isNotEmpty(reviewStatus), "reviewStatus", reviewStatus);
        queryWrapper.like(StrUtil.isNotBlank(reviewMessage), "reviewMessage", reviewMessage);
        queryWrapper.eq(ObjectUtils.isNotEmpty(reviewerId), "reviewerId", reviewerId);
        queryWrapper.eq(ObjectUtils.isNotEmpty(spaceId), "spaceId", spaceId);
        queryWrapper.isNull(nullSpaceId,"spaceId");
        queryWrapper.gt(ObjectUtils.isNotEmpty(startEditTime), "editTime", startEditTime);
        queryWrapper.lt(ObjectUtils.isNotEmpty(endEditTime), "editTime", endEditTime);
        //Json 数组查询
        if(CollUtil.isNotEmpty(tags)){
            for(String tag:tags)
                queryWrapper.like("tags","\""+tag+"\""); // and like "%tag%"
        }
        //排序
        queryWrapper.orderBy(StringUtils.isNotEmpty(sortField), pictureQueryRequest.getSortOrder().equals(OrderConstant.ORDER_ASC), sortField);
        return queryWrapper;
    }

    @Override
    public PictureVO getPictureVO(Picture picture) {
        if (picture == null) {
            return null;
        }
        PictureVO pictureVO = PictureVO.objToVo(picture);
        Long userId = picture.getUserId();
        if (userId != null&& userId > 0)
            pictureVO.setUser(userService.getUserVO(userService.getById(picture.getUserId())));
        return pictureVO;
    }

    @Override
    public Page<PictureVO> getPictureVOPage(Page<Picture> picturePages, HttpServletRequest request) {
        //Page是Mp的分页插件的类
        List<com.yy.yupicture.model.entity.Picture> pictureList = picturePages.getRecords();
        Page<PictureVO> pictureVOPage = new Page<>(picturePages.getCurrent(), picturePages.getSize(), picturePages.getTotal());
        if(CollUtil.isEmpty(pictureList))
            return pictureVOPage;
        //列表转换
        List<PictureVO> pictureVOList = pictureList.stream().map(PictureVO::objToVo).collect(Collectors.toList());
        //关联用户查询信息
        Set<Long> userIdSet = pictureList.stream().map(com.yy.yupicture.model.entity.Picture::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(userIdSet).stream().collect(Collectors.groupingBy(User::getId));
        //填充用户信息
        pictureVOList.forEach(pictureVO -> {
            Long userId = pictureVO.getUserId();
            User user = null;
            if(userIdUserListMap.containsKey(userId))
                user = userIdUserListMap.get(userId).get(0);
            pictureVO.setUser(userService.getUserVO(user));
        });
        pictureVOPage.setRecords(pictureVOList);
        return pictureVOPage;
    }

    @Override
    public void validPicture(Picture picture) {
        ThrowUtil.throwIf(picture == null, ErrorCode.PARAMS_ERROR);
        ThrowUtil.throwIf(ObjectUtils.isNull(picture.getUserId()), ErrorCode.PARAMS_ERROR, "用户id不能为空");
        if(StrUtil.isNotBlank(picture.getIntroduction()))
            ThrowUtil.throwIf(picture.getIntroduction().length() > 400, ErrorCode.PARAMS_ERROR, "简介过长");
        if(StrUtil.isNotBlank(picture.getUrl()))
            ThrowUtil.throwIf(picture.getUrl().length() > 1024, ErrorCode.PARAMS_ERROR, "图片地址过长");

    }

    @Override
    public void doPictureReview(PictureReviewRequest pictureReviewRequest, User loginUser) {
        Long id = pictureReviewRequest.getId();
        Integer reviewStatus = pictureReviewRequest.getReviewStatus();
        PictureReviewStatusEnum pictureReviewStatusEnum = PictureReviewStatusEnum.getEnumByValue(reviewStatus);
        if(id==null||pictureReviewStatusEnum==null||PictureReviewStatusEnum.REVIEWING.equals(pictureReviewStatusEnum))
            throw new MyException(ErrorCode.PARAMS_ERROR);
        //1.判断是否存在
        Picture oldPicture = this.getById(id);//在本类内调用本类方法使用this关键字，不然在本类内注入本类的bean会导致循环依赖
        ThrowUtil.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
        //2.已在审核
        ThrowUtil.throwIf(oldPicture.getReviewStatus().equals(PictureReviewStatusEnum.REVIEWING.getValue()), ErrorCode.OPERATION_ERROR, "图片已处于审核中状态");
        //3.更新审核状态
        Picture updatePicture = new Picture();
        BeanUtils.copyProperties(pictureReviewRequest, updatePicture);
        updatePicture.setReviewerId(loginUser.getId());
        updatePicture.setReviewTime(new Date());
        boolean result = this.updateById(updatePicture);
        ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR, "更新图片审核状态失败");

    }

    @Override
    public void fillReviewParamS(Picture picture, User loginUser) {
        if(userService.isAdmin(loginUser)){
            picture.setReviewerId(loginUser.getId());
            picture.setReviewTime(new Date());
            picture.setReviewMessage("管理员自动过审");
            picture.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());
        }
        else{
            //非管理员需审核
            picture.setReviewStatus(PictureReviewStatusEnum.REVIEWING.getValue());
        }
    }

//    @Override
//    public int uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, User loginUser) {
//            String searchText = pictureUploadByBatchRequest.getSearchText();
//            String namePrefix = pictureUploadByBatchRequest.getNamePrefix();
//            if(StrUtil.isBlank(namePrefix))
//                namePrefix = searchText;
//            // 格式化数量
//            Integer count = pictureUploadByBatchRequest.getCount();
//            ThrowUtil.throwIf(count > 30, ErrorCode.PARAMS_ERROR, "最多 30 条");
//            // 要抓取的地址
//            String fetchUrl = String.format("https://cn.bing.com/images/async?q=%s&mmasync=1", searchText);
//            Document document;
//            try {
//                document = Jsoup.connect(fetchUrl).get();
//            } catch (IOException e) {
//                log.error("获取页面失败", e);
//                throw new MyException(ErrorCode.OPERATION_ERROR, "获取页面失败");
//            }
//            Element div = document.getElementsByClass("dgControl").first();
//            if (ObjUtil.isNull(div)) {
//                throw new MyException(ErrorCode.OPERATION_ERROR, "获取元素失败");
//            }
//            Elements imgElementList = div.select("img.mimg");
//            int uploadCount = 0;
//            for (Element imgElement : imgElementList) {
//                String fileUrl = imgElement.attr("src");
//                if (StrUtil.isBlank(fileUrl)) {
//                    log.info("当前链接为空，已跳过: {}", fileUrl);
//                    continue;
//                }
//                // 处理图片上传地址，防止出现转义问题
//                int questionMarkIndex = fileUrl.indexOf("?");
//                if (questionMarkIndex > -1) {
//                    fileUrl = fileUrl.substring(0, questionMarkIndex);
//                }
//
//                // 上传图片
//                PictureUploadRequest pictureUploadRequest = new PictureUploadRequest();
//                if(StrUtil.isNotBlank(namePrefix))
//                    pictureUploadRequest.setPicName(namePrefix + uploadCount);
//                try {
//                    PictureVO pictureVO = this.uploadPicture(fileUrl, pictureUploadRequest, loginUser);
//                    log.info("图片上传成功, id = {}", pictureVO.getId());
//                    uploadCount++;
//                } catch (Exception e) {
//                    log.error("图片上传失败", e);
//                    continue;
//                }
//                if (uploadCount >= count) {
//                    break;
//                }
//            }
//            return uploadCount;
//        }
    @Override
    public int uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, User loginUser) {
        String searchText = pictureUploadByBatchRequest.getSearchText();
        String namePrefix = pictureUploadByBatchRequest.getNamePrefix();
        if (StrUtil.isBlank(namePrefix)) {
            namePrefix = searchText;
        }
        // 格式化数量
        Integer count = pictureUploadByBatchRequest.getCount();
        ThrowUtil.throwIf(count > 30, ErrorCode.PARAMS_ERROR, "最多 30 条");
        // 要抓取的地址
        String fetchUrl = String.format("https://cn.bing.com/images/async?q=%s&mmasync=1", searchText);
        Document document;
        try {
            // 模拟浏览器请求，防止反爬
            document = Jsoup.connect(fetchUrl)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .referrer("https://cn.bing.com/")
                    .timeout(10000)
                    .get();
        } catch (IOException e) {
            log.error("获取页面失败", e);
            throw new MyException(ErrorCode.OPERATION_ERROR, "获取页面失败");
        }
        Element div = document.getElementsByClass("dgControl").first();
        if (ObjUtil.isNull(div)) {
            throw new MyException(ErrorCode.OPERATION_ERROR, "获取元素失败");
        }
        Elements imgElementList = div.select("img.mimg");
        int uploadCount = 0;
        for (Element imgElement : imgElementList) {
            // 从 img 的父级 a.iusc 中获取 m 属性（JSON 字符串）
            Element anchor = imgElement.parents().select("a.iusc").first();
            if (anchor == null) {
                log.info("未找到 a.iusc 父级，已跳过");
                continue;
            }
            String mAttr = anchor.attr("m");
            if (StrUtil.isBlank(mAttr)) {
                log.info("m 属性为空，已跳过");
                continue;
            }
            String fileUrl;
            try {
                // 解析 JSON 获取 murl 字段（原始图片地址）
                JSONObject mJson = JSONUtil.parseObj(mAttr);
                fileUrl = mJson.getStr("murl");
                if (StrUtil.isBlank(fileUrl)) {
                    log.info("murl 为空，已跳过");
                    continue;
                }
                // 如果 murl 以 // 开头，补全协议
                if (fileUrl.startsWith("//")) {
                    fileUrl = "https:" + fileUrl;
                }
            } catch (Exception e) {
                log.warn("解析 m 属性失败: {}", mAttr, e);
                continue;
            }

            // 上传图片
            PictureUploadRequest pictureUploadRequest = new PictureUploadRequest();
            if (StrUtil.isNotBlank(namePrefix)) {
                pictureUploadRequest.setPicName(namePrefix + uploadCount);
            }
            try {
                PictureVO pictureVO = this.uploadPicture(fileUrl, pictureUploadRequest, loginUser);
                log.info("图片上传成功, id = {}", pictureVO.getId());
                uploadCount++;
            } catch (Exception e) {
                log.error("图片上传失败, fileUrl = {}", fileUrl, e);
                continue;
            }
            if (uploadCount >= count) {
                break;
            }
        }
        return uploadCount;
    }
    @Override
    @Deprecated
    public void checkPictureAuth(Picture picture, User loginUser)
    {
        Long spaceID= picture.getSpaceId();
        if(spaceID==null){
            //公共图库，本人和管理员可访问
            if(!userService.isAdmin(loginUser)||!picture.getUserId().equals(loginUser.getId())){
                throw new MyException(ErrorCode.NO_AUTH_ERROR);
            }
        }
        else {
            //私有空间，本人可访问
            if(!picture.getUserId().equals(loginUser.getId())){
                throw new MyException(ErrorCode.NO_AUTH_ERROR);
            }
        }

    }
    @Override
    public void deletePicture(Long pictureId, User loginUser) {
        ThrowUtil.throwIf(pictureId <= 0, ErrorCode.PARAMS_ERROR);
//        ThrowUtil.throwIf(loginUser==null, ErrorCode.NOT_LOGIN_ERROR);
        Picture picture = this.getById(pictureId);
        ThrowUtil.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        this.checkPictureAuth(picture, loginUser);
        //开启事务，删除后恢复额度
        transactionTemplate.execute(status -> {
            boolean result = this.removeById(pictureId);
            ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR);
            //恢复额度
            Long spaceId = picture.getSpaceId();
            if(spaceId!=null){
                boolean update=spaceService.lambdaUpdate()
                        .eq(Space::getId, spaceId)
                        .setSql("totalSize = totalSize - " +picture.getPicSize())
                        .setSql("usedSize = usedSize - " +picture.getPicSize())
                        .update();
                        ThrowUtil.throwIf(!update, ErrorCode.OPERATION_ERROR,"恢复额度失败");
            }
            return true;
        });
        //异步删除文件
        this.clearPictureFile(picture);
    }
    @Override
    public void editPicture(PictureEditRequest pictureEditRequest, User loginUser){
        //dto to  entity
        Picture picture = new Picture();
        BeanUtils.copyProperties(pictureEditRequest,picture);
        //list to string
        picture.setTags(JSONUtil.toJsonStr(pictureEditRequest.getTags()));
        //add editTime
        picture.setEditTime(new Date());
        //check data
        this.validPicture(picture);
        //check existence
        Picture oldPicture = this.getById(picture.getId());
        ThrowUtil.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
//        //check auth
//        this.checkPictureAuth(oldPicture, loginUser);
        //full edit param
        this.fillReviewParamS(picture, loginUser);
        // update db
        boolean result = this.updateById(picture);
        ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR);
    }

    @Override
    public void editPictureByBatch(PictureEditByBatchRequest pictureEditByBatchRequest, User loginUser) {
        // 1. 获取和校验参数
        List<Long> pictureIdList = pictureEditByBatchRequest.getPictureIdList();
        Long spaceId = pictureEditByBatchRequest.getSpaceId();
        String category = pictureEditByBatchRequest.getCategory();
        List<String> tags = pictureEditByBatchRequest.getTags();
        ThrowUtil.throwIf(CollUtil.isEmpty(pictureIdList), ErrorCode.PARAMS_ERROR);
        ThrowUtil.throwIf(spaceId == null, ErrorCode.PARAMS_ERROR);
        ThrowUtil.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 2. 校验空间权限
        Space space = spaceService.getById(spaceId);
        ThrowUtil.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        if (!space.getUserId().equals(loginUser.getId())) {
            throw new MyException(ErrorCode.NO_AUTH_ERROR, "没有空间访问权限");
        }
        // 3. 查询指定图片（仅选择需要的字段）
        List<Picture> pictureList = this.lambdaQuery()
                .select(Picture::getId, Picture::getSpaceId)
                .eq(Picture::getSpaceId, spaceId)
                .in(Picture::getId, pictureIdList)
                .list();
        if (pictureList.isEmpty()) {
            return;
        }
        // 4. 更新分类和标签
        pictureList.forEach(picture -> {
            if (StrUtil.isNotBlank(category)) {
                picture.setCategory(category);
            }
            if (CollUtil.isNotEmpty(tags)) {
                picture.setTags(JSONUtil.toJsonStr(tags));
            }
        });
        // 批量重命名
        String nameRule = pictureEditByBatchRequest.getNameRule();
        fillPictureWithNameRule(pictureList, nameRule);
        // 5. 操作数据库进行批量更新
        boolean result = this.updateBatchById(pictureList);
        ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR, "批量编辑失败");
    }


    /**
     * nameRule 格式：图片{序号}
     *
     * @param pictureList
     * @param nameRule
     */
    private void fillPictureWithNameRule(List<Picture> pictureList, String nameRule) {
        if (StrUtil.isBlank(nameRule) || CollUtil.isEmpty(pictureList)) {
            return;
        }
        long count = 1;
        try {
            for (Picture picture : pictureList) {
                String pictureName = nameRule.replaceAll("\\{序号}", String.valueOf(count++));
                picture.setName(pictureName);
            }
        } catch (Exception e) {
            log.error("名称解析错误", e);
            throw new MyException(ErrorCode.OPERATION_ERROR, "名称解析错误");
        }
    }

}




