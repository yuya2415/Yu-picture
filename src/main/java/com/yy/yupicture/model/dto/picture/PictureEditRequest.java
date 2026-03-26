package com.yy.yupicture.model.dto.picture;

import lombok.Data;

import java.util.List;

/**
 * 编辑请求
 *
 */
@Data
public class PictureEditRequest {
    private Long id;
    private String name;
    private String introduction;
    private String category;
    private List<String> tags;
}
