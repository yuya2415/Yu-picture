package com.yy.yupicture.model.vo;


import lombok.Data;

import java.io.Serializable;
import java.util.Date;


/**
 * 用户视图（脱敏）
 */

@Data
public class UserVO implements Serializable {


    private static final long serialVersionUID = -7378990129001465205L;

    private Long id;
    private String userName;
    private String userAvatar;
    private String userAccount;
    private String userProfile;
    private String userRole;
    private Date createTime;

}
