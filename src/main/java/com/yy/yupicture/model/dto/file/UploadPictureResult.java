package com.yy.yupicture.model.dto.file;

import lombok.Data;

@Data
public class UploadPictureResult {

    private String url;

    private String name;
    /**
     * 图片体积
     */
    private Long picSize;

    /**
     * 图片宽度
     */
    private Integer picWidth;

    /**
     * 图片高度
     */
    private Integer picHeight;

    /**
     * 图片宽高比例
     */
    private Double picScale;

    private String picFormat;

    private String thumbnailUrl;

    private String picColor;
}
