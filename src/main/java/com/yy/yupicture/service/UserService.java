package com.yy.yupicture.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.yy.yupicture.model.dto.user.UseLoginRequest;
import com.yy.yupicture.model.dto.user.UserQueryRequest;
import com.yy.yupicture.model.dto.user.UserRegisterRequest;
import com.yy.yupicture.model.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;
import com.yy.yupicture.model.vo.UserLoginVO;
import com.yy.yupicture.model.vo.UserVO;

import javax.servlet.http.HttpServletRequest;
import java.util.Date;
import java.util.List;

/**
* @author 86177
* @description 针对表【user(用户)】的数据库操作Service
* @createDate 2026-03-19 09:18:09
*/
public interface UserService extends IService<User> {

    /**
     * 用户注册
     *
     * @param userRegisterRequest
     * @return
     */
    long userRegister(UserRegisterRequest userRegisterRequest);

    /**
     * 用户登录
     *
     * @param useLoginRequest
     * @return
     */
    UserLoginVO userLogin(UseLoginRequest useLoginRequest);

    /**
     * 用户注销
     * @param request
     * @return
     */
    boolean userLogout(HttpServletRequest request);





    /**
     * 获取加密密码
     *
     * @param userPassword
     * @return
     */
    String getEncryptPassword(String userPassword);

    /**
     * 获取脱敏用户信息
     *
     * @param user
     * @return
     */
    UserLoginVO getUserLoginVO(User user);

    /**
     * 获取脱敏用户信息
     *
     * @param user
     * @return
     */
    UserVO getUserVO(User user);

    /**
     * 获取脱敏用户信息列表
     *
     * @param userList
     * @return
     */
    List<UserVO> getUserVO(List<User> userList);

    /**
     * 获取当前登录用户
     *
     * @return
     */
    User getLoginUser(HttpServletRequest request);

    /**
     * 获取查询条件
     *
     * @param userQueryRequest
     * @return
     */
    QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest);

    /**
     * 是否为管理员
     *
     * @param user
     * @return
     */
    boolean isAdmin(User  user);

}
