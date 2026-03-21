package com.yy.yupicture.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yy.yupicture.annotation.AuthCheck;
import com.yy.yupicture.common.BaseResponse;
import com.yy.yupicture.common.ResultUtil;
import com.yy.yupicture.constant.UserConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.ThrowUtil;
import com.yy.yupicture.model.dto.user.*;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.vo.UserLoginVO;
import com.yy.yupicture.model.vo.UserVO;
import com.yy.yupicture.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;

@RestController("/user")
public class UserController {
    @Resource
    private UserService userService;

    /**
     * 用户注册
     * @param userRegisterRequest
     * @return
     */
    @PostMapping("/register")
    public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest) {
        ThrowUtil.throwIf(userRegisterRequest == null, ErrorCode.PARAMS_ERROR, "注册请求为空");
        long result = userService.userRegister(userRegisterRequest);
        return ResultUtil.success(result);
    }

    @PostMapping("/login")
    public BaseResponse<UserLoginVO> userLogin(@RequestBody UseLoginRequest useLoginRequest) {
        ThrowUtil.throwIf(useLoginRequest == null, ErrorCode.PARAMS_ERROR, "登录请求为空");
        UserLoginVO userLoginVO = userService.userLogin(useLoginRequest);
        return ResultUtil.success(userLoginVO);
    }

    @PostMapping("/logout")
    public BaseResponse<Boolean> userLogout(HttpServletRequest request) {
        boolean result = userService.userLogout(request);
        return ResultUtil.success(result);
    }


    /**
     * 管理员添加用户
     * @param userAddRequest
     * @return
     */
    @GetMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> addUser(UserAddRequest userAddRequest) {
        ThrowUtil.throwIf(userAddRequest == null, ErrorCode.PARAMS_ERROR, "用户请求为空");
        User user = new User();
        BeanUtils.copyProperties(userAddRequest, user);
        //默认密码
        final String DEFAULT_PASSWORD = "12345678";
        user.setUserPassword(userService.getEncryptPassword(DEFAULT_PASSWORD));
        //插入数据库
        boolean result = userService.save(user);
        ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtil.success(user.getId());
    }


    /**
     * 获取当前登录用户
     * @param request
     * @return
     */
    @GetMapping("/get/login")
    public BaseResponse<UserLoginVO> getLoginUser(HttpServletRequest request) {
        User LoginUser = userService.getLoginUser(request);
        return ResultUtil.success(userService.getUserLoginVO(LoginUser));
    }

    /**
     * 根据id获取用户--管理员
     * @param id
     * @return
     */
    @GetMapping("/get")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<User> getUserById(long id) {
        if (id <= 0) {
            return ResultUtil.error(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getById(id);
        ThrowUtil.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtil.success(user);
    }


    /**
     * 根据id获取用户--用户
     * @param id
     * @return
     */
    @GetMapping("/get/vo")
    public BaseResponse<UserVO> getUserVOById(long id) {
        ThrowUtil.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        User user = userService.getById(id);
        ThrowUtil.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtil.success(userService.getUserVO(user));
    }

    /**
     * 删除用户--管理员
     * @param userDeleteRequest
     * @return
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteUser(@RequestBody UserDeleteRequest userDeleteRequest) {
        ThrowUtil.throwIf(userDeleteRequest == null || userDeleteRequest.getId() <= 0, ErrorCode.PARAMS_ERROR);
        boolean result = userService.removeById(userDeleteRequest.getId());
        return ResultUtil.success(result);
    }

    /**
     * 更新用户--管理员
     * @param userUpdateRequest
     * @return
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateUser(@RequestBody UserUpdateRequest  userUpdateRequest) {
        ThrowUtil.throwIf(userUpdateRequest == null || userUpdateRequest.getId() <= 0, ErrorCode.PARAMS_ERROR);
        User user = new User();
        BeanUtils.copyProperties(userUpdateRequest, user);
        boolean result = userService.updateById(user);
        return ResultUtil.success(result);
    }

    /**
     *  分页获取用户封装列表--管理员
     * @param userQueryRequest
     * @return
     */
    @PostMapping("/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<UserVO>> listUserVOByPage(@RequestBody UserQueryRequest userQueryRequest) {
        ThrowUtil.throwIf(userQueryRequest == null, ErrorCode.PARAMS_ERROR);
        long pageNum = userQueryRequest.getPageNum();
        long size = userQueryRequest.getPageSize();
        Page<User> userPage = userService.page(new Page<>(pageNum, size),
                userService.getQueryWrapper(userQueryRequest));
        Page<UserVO> userVOPage = new Page<>(pageNum, size, userPage.getTotal());
        List<UserVO> userVOList = userService.getUserVO(userPage.getRecords());
        userVOPage.setRecords(userVOList);
        return ResultUtil.success(userVOPage);
    }

}
