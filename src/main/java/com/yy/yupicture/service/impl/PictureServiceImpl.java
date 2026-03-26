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
import com.yy.yupicture.constant.OrderConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.exception.ThrowUtil;
import com.yy.yupicture.manager.upload.FilePictureUpload;
import com.yy.yupicture.manager.upload.PictureUploadTemplate;
import com.yy.yupicture.manager.upload.UrlPictureUpload;
import com.yy.yupicture.model.dto.file.UploadPictureResult;
import com.yy.yupicture.model.dto.picture.PictureQueryRequest;
import com.yy.yupicture.model.dto.picture.PictureUploadByBatchRequest;
import com.yy.yupicture.model.dto.picture.PictureUploadRequest;
import com.yy.yupicture.model.dto.picture.PictureReviewRequest;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.enums.PictureReviewStatusEnum;
import com.yy.yupicture.model.vo.PictureVO;
import com.yy.yupicture.service.UserService;
import com.yy.yupicture.model.entity.Picture;
import com.yy.yupicture.service.PictureService;
import com.yy.yupicture.mapper.PictureMapper;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    @Override
    public PictureVO uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, User loginUser) {
        //1.判断用户是否登录
        ThrowUtil.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR);
        ThrowUtil.throwIf(inputSource == null, ErrorCode.PARAMS_ERROR, "图片源不能为空");
        //2.判断图片是新增还是更新
        Long picId = null;
        if (pictureUploadRequest != null) {
            picId = pictureUploadRequest.getId();
        }
        //更新就判断图片是否存在
        if (picId != null) {
            Picture picture = this.getById(picId);
            ThrowUtil.throwIf(picture == null, ErrorCode.PARAMS_ERROR, "图片不存在");
            //本人或者管理员
            if (!picture.getUserId().equals(loginUser.getId())&&!userService.isAdmin(loginUser)) {
                throw new MyException(ErrorCode.NO_AUTH_ERROR);
            }
        }
        //3.上传图片
        //前缀区分公共和私有, 用户id划分目录
        String uploadPathPrefix = String.format("pubilc/%s", loginUser.getId());
        PictureUploadTemplate pictureUploadTemplate = filePictureUpload;
        if(inputSource instanceof String)
            pictureUploadTemplate = urlPictureUpload;
        UploadPictureResult uploadPictureResult = pictureUploadTemplate.uploadPicture(inputSource, uploadPathPrefix);

        //保存图片信息
        Picture picture = new Picture();
        picture.setUserId(loginUser.getId());
        picture.setPicFormat(uploadPictureResult.getPicFormat());
        BeanUtils.copyProperties(uploadPictureResult, picture);//拷贝属性的前提是字段名称完全一致，不一致会导致SQL错误或者信息漏掉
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
        boolean result = this.saveOrUpdate(picture);
        ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR, "图片上传失败,数据库操作异常");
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


}



