package com.yy.yupicture.model.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户注册请求
 *
 */
@Data
public class UserRegisterRequest implements Serializable {
    private static final long serialVersionUID = 5314316423477593736L;//作用:避免序列化时出现版本不一致的问题
    private String userAccount;
    private String userPassword;
    private String checkPassword;


}
