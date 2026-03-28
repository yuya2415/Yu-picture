package com.yy.yupicture.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

//向前端展示所有的空间级别信息的封装类
@Data
@AllArgsConstructor
public class SpaceLevelVO {
    private int code;
    private String text;
    private long maxCount;
    private long maxSize;
}
