package com.yy.yupicture.model.dto.picture;

import lombok.Data;

import java.io.Serializable;

@Data
public class PictureUploadRequest implements Serializable {
    private static final long serialVersionUID = -635982525066251461L;
    /**
     * 用于图片修改
     */
    private Long id;

    private String fileUrl;

    private String picName;

    private Long spaceId;


}
