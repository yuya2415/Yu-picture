package com.yy.yupicture.common;

import lombok.Data;
/**
 * 通用的分页请求
 */
@Data
public class PageRequest {

    /**
     * 当前页号
     */
    private Integer pageNum;

    /**
     * 页面大小
     */
    private Integer pageSize;

    /**
     * 排序字段
     */
    private String sortField;


    /**
     * 排序字段顺序（默认升序）
     */
    private String sortOrder = "asc";
}
