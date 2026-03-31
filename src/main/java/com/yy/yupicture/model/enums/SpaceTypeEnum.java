package com.yy.yupicture.model.enums;

import lombok.Getter;

import java.util.Objects;

@Getter
public enum SpaceTypeEnum {
    PRIVATE(0, "私有空间"),
    TEAM(1, "团队空间");

    private final int code;
    private final String text;
    SpaceTypeEnum(int code, String text) {
        this.code = code;
        this.text = text;
    }
    //获取枚举
    public static SpaceTypeEnum getEnumByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (SpaceTypeEnum value : SpaceTypeEnum.values()) {
            if (Objects.equals(value.code, code)) {
                return value;
            }
        }
        return null;
    }

}
