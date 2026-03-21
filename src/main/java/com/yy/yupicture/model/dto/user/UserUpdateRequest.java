package com.yy.yupicture.model.dto.user;

import lombok.Data;

import java.util.Date;

@Data
public class UserUpdateRequest  {
    private Long id;

    /**
     * 密码
     */
    private String userPassword;

    /**
     * 用户昵称
     */
    private String userName;

    /**
     * 用户头像
     */
    private String userAvatar;

    /**
     * 用户简介
     */
    private String userProfile;

    /**
     * 用户角色: user/admin
     */
    private String userRole;

    /**
     * 更新时间
     */
    private Date updateTime;
}
