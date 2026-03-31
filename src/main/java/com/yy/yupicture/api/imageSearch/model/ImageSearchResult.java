package com.yy.yupicture.api.imageSearch.model;

import lombok.Data;

@Data
public class ImageSearchResult {
    /**
     * 缩略图
     */
    private String thumbUrl;

    /**
     * 来源地址
     */
    private String fromUrl;
}
