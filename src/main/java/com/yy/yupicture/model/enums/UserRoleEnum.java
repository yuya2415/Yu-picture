package com.yy.yupicture.model.enums;

import lombok.Getter;
import org.springframework.util.ObjectUtils;
/**
 * 用户角色枚举
 */
@Getter
public enum UserRoleEnum {

    USER("普通用户", "user"),
    ADMIN("管理员", "admin");

    private final String text;
    private final String value;

    UserRoleEnum(String text, String value) {
        this.text = text;
        this.value = value;
    }

    /**
     * 根据 value 获取枚举
     *
     * @param value
     * @return
     */
    public static UserRoleEnum getEnumByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (UserRoleEnum anEnum : UserRoleEnum.values()) {
            if (anEnum.value.equals(value)) {
                return anEnum;
            }
        }//优化建议：使用 Map<String, UserRoleEnum> 存储，时间复杂度O(1)，效率更高
        return null;
    }

}
