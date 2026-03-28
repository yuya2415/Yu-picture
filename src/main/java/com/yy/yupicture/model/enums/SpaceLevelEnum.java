package com.yy.yupicture.model.enums;

import cn.hutool.core.util.ObjUtil;
import lombok.Getter;

@Getter
public enum SpaceLevelEnum {
    COMMON(0, "普通版",100,100L*1024*1024),
    PROFESSIONAL(1, "专业版",1000,1000L*1024*1024),
    FLAGSHIP(2, "旗舰版",10000,10000L*1024*1024);;


    private final int code;
    private final String text;
    private final long maxSize;
    private final long maxCount;
    /**
     * 获取枚举值
     *
     * @param code 枚举值
     * @param text  枚举描述
     * @param maxSize  最大空间大小
     * @param maxCount  最大空间数量
     * @return
     */
    SpaceLevelEnum(int code, String text, long maxSize, long maxCount) {
        this.code = code;
        this.text = text;
        this.maxSize = maxSize;
        this.maxCount = maxCount;
    }

    public static SpaceLevelEnum getEnumByCode(int code) {
        if(ObjUtil.isEmpty( code))
            return null;
        for (SpaceLevelEnum value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        return null;
    }
}
