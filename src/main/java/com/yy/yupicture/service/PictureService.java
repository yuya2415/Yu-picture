package com.yy.yupicture.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yy.yupicture.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.yy.yupicture.model.dto.picture.*;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.vo.PictureVO;
import com.yy.yupicture.model.entity.Picture;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
* @author 86177
* @description 针对表【picture(图片)】的数据库操作Service
* @createDate 2026-03-23 11:10:57
*/
public interface PictureService extends IService<Picture> {


    CreateOutPaintingTaskResponse createPictureOutPaintingTask(CreatePictureOutPaintingTaskRequest createPictureOutPaintingTaskRequest, User loginUser);

    List<PictureVO> searchPictureByColor(Long spaceId, String picColor, User loginUser);

    @Async
    void clearPictureFile(Picture oldPicture);

    /**
     * 上传图片
     * @param inputSource
     * @param pictureUploadRequest
     * @param user
     * @return
     */
    PictureVO uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, User user);

    /**
     * 获取查询条件
     * @param pictureQueryRequest
     * @return
     */
    QueryWrapper<Picture> getQueryWrapper(PictureQueryRequest pictureQueryRequest);

    /**
     * 获取单条图片包装类
     * @param picture
     * @return
     */
    PictureVO getPictureVO(com.yy.yupicture.model.entity.Picture picture);
    /**
     * 获取多条图片包装类
     * @param picturePages
     * @param request
     * @return
     */
    Page<PictureVO> getPictureVOPage(Page<Picture> picturePages, HttpServletRequest request);
    /**
     * 校验图片
     * @param picture
     */
    void validPicture(Picture picture);
    /**
     * 图片审核
     * @param pictureReviewRequest
     * @param loginUser
     */
    void doPictureReview(PictureReviewRequest pictureReviewRequest, User loginUser);

    /**
     * 填充审核参数
     * @param picture
     * @param loginUser
     */
    void fillReviewParamS(Picture picture, User loginUser);

    /**
     * 批量上传图片-- 网页抓取
     * @param pictureUploadByBatchRequest
     * @param loginUser
     * @return 返回图片数量
     */

    int uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, User loginUser);

    void checkPictureAuth(Picture picture, User loginUser);

    void deletePicture(Long pictureId, User loginUser);

    void editPicture(PictureEditRequest pictureEditRequest, User loginUser);

    void editPictureByBatch(PictureEditByBatchRequest pictureEditByBatchRequest, User loginUser);
}
