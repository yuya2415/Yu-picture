package com.yy.yupicture.controller;

import com.yy.yupicture.annotation.AuthCheck;
import com.yy.yupicture.constant.UserConstant;
import com.yy.yupicture.model.enums.UserRoleEnum;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class mainController {
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @RequestMapping("/health")
    public String health() {
        return "ok";
    }
}
