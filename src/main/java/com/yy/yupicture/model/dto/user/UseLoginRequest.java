package com.yy.yupicture.model.dto.user;

import lombok.Data;

import java.io.Serializable;

@Data
public class UseLoginRequest implements Serializable {


    private static final long serialVersionUID = -876783647511032098L;

    private String userAccount;

    private String userPassword;


}
