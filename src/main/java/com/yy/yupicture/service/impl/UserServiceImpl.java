package com.yy.yupicture.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.ObjectUtils;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yy.yupicture.constant.OrderConstant;
import com.yy.yupicture.constant.UserConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.manager.auth.StpKit;
import com.yy.yupicture.model.dto.user.UseLoginRequest;
import com.yy.yupicture.model.dto.user.UserQueryRequest;
import com.yy.yupicture.model.dto.user.UserRegisterRequest;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.enums.UserRoleEnum;
import com.yy.yupicture.model.vo.UserLoginVO;
import com.yy.yupicture.model.vo.UserVO;
import com.yy.yupicture.service.UserService;
import com.yy.yupicture.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
* @author 86177
* @description 针对表【user(用户)】的数据库操作Service实现
* @createDate 2026-03-19 09:18:09
*/
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User>
        implements UserService {


    @Autowired
     private HttpServletRequest request;


    @Override
    public long userRegister(UserRegisterRequest userRegisterRequest) {

        String userAccount = userRegisterRequest.getUserAccount();
        String userPassword = userRegisterRequest.getUserPassword();
        String checkPassword = userRegisterRequest.getCheckPassword();
        // 1. 校验参数

        if (!StringUtils.hasText(userAccount) || !StringUtils.hasText(userPassword) || !StringUtils.hasText(checkPassword)) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }


        if (userAccount.length() < 4) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "用户账号过短");
        }
        if (userPassword.length() < 6 || checkPassword.length() < 6) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "用户密码过短");
        }
        if (!userPassword.equals(checkPassword)) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "两次输入的密码不一致");
        }
        // 2. 检查账户是否重复
        Long count = query().eq("userAccount", userAccount).count();
        if (count > 0) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "账号重复");
        }

        // 3. 密码加密，管理员也不知道
        String encryptPassword = getEncryptPassword(userPassword);
        // 4. 插入数据
        User user = new User();
        user.setUserAccount(userAccount);
        user.setUserPassword(encryptPassword);
        user.setUserName("YU");
        user.setUserRole(UserRoleEnum.USER.getValue());
        boolean saveResult = save(user);
        if (!saveResult) {
            throw new MyException(ErrorCode.SYSTEM_ERROR, "注册失败，数据库错误");
        }
        return user.getId();//框架已经实现了主键回填
    }

    @Override
    public boolean userLogout(HttpServletRequest request) {
        //1.判断是否登录
        Object  user = request.getSession().getAttribute(UserConstant.USER_LOGIN_STATE);
        if (user == null) {
            throw new MyException(ErrorCode.OPERATION_ERROR, "未登录");
        }
        //2.移除登录态
        request.getSession().removeAttribute(UserConstant.USER_LOGIN_STATE);
        return true;
    }

    @Override
    public UserLoginVO userLogin(UseLoginRequest useLoginRequest) {
        //1. 校验参数
        String userAccount = useLoginRequest.getUserAccount();
        String userPassword = useLoginRequest.getUserPassword();
        if (!StringUtils.hasText(userAccount) || !StringUtils.hasText(userPassword)) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "账号或密码不能为空");
        }
        if (userAccount.length() < 4) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "用户账号过短");
        }
        if (userPassword.length() < 6) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "用户密码过短");
        }
        //2. 校验账户
        User user = query().eq("userAccount", userAccount).eq("userPassword", getEncryptPassword(userPassword)).one();
        if (user == null) {
            log.info("用户不存在");
            throw new MyException(ErrorCode.PARAMS_ERROR, "用户不存在或密码错误");
        }
        //3. 保存用户登录状态
        request.getSession().setAttribute(UserConstant.USER_LOGIN_STATE, user);

        //4. 记录用户登录态到Sa_Token，要保证该信息过期和SpringSession一致
        StpKit.SPACE.login(user.getId());
        StpKit.SPACE.getSession().set(UserConstant.USER_LOGIN_STATE, user);

        return getUserLoginVO(user);
    }





    @Override
    public String getEncryptPassword(String userPassword) {
        //加盐，混淆密码
        String salt = "yuyu";
        return DigestUtils.md5DigestAsHex((salt + userPassword).getBytes());
    }

    @Override
    public UserLoginVO getUserLoginVO(User user) {
        if (user == null)
            return null;
        UserLoginVO userLoginVO = new UserLoginVO() ;
        BeanUtils.copyProperties(user, userLoginVO);
      return userLoginVO;
    }

    @Override
    public UserVO getUserVO(User user) {
        if (user == null)return null;
        UserVO userVO = new UserVO();
        BeanUtils.copyProperties(user, userVO);
        return userVO;
    }

    @Override
    public List<UserVO> getUserVO(List<User> userList) {
       if(CollectionUtils.isEmpty(userList))
           return new ArrayList<>();
        return userList.stream().map(this::getUserVO).collect(Collectors.toList());
    }


    @Override
    public User getLoginUser(HttpServletRequest  request) {
        Object userObj = request.getSession().getAttribute(UserConstant.USER_LOGIN_STATE);
        User user = (User) userObj;
        if (user == null) {
            throw new MyException(ErrorCode.NOT_LOGIN_ERROR);
        }
        //以下操作：查询数据库，获取最新用户数据（追求性能可以注释下面操作
        long userId = user.getId();
        user = this.getById(userId);
        if (user == null) {
            throw new MyException(ErrorCode.NOT_LOGIN_ERROR);
        }
         return user;
    }

    @Override
    public QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest) {
        if (userQueryRequest == null)
            throw new MyException(ErrorCode.PARAMS_ERROR, "查询条件不能为空");
        //1. 获取查询参数
        Long id = userQueryRequest.getId();
        String userAccount = userQueryRequest.getUserAccount();
        String userName = userQueryRequest.getUserName();
        String userProfile = userQueryRequest.getUserProfile();
        String userRole = userQueryRequest.getUserRole();
        String sortField = userQueryRequest.getSortField();
        String sortOrder = userQueryRequest.getSortOrder();


        //eq：精确匹配||like：模糊匹配
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(ObjectUtils.isNotEmpty(id), "id", id);
        queryWrapper.eq(ObjectUtils.isNotEmpty(userAccount), "userAccount", userAccount);
        queryWrapper.eq(ObjectUtils.isNotEmpty(userRole), "userRole", userRole);
        queryWrapper.like(ObjectUtils.isNotEmpty(userName), "userName", userName);
        queryWrapper.like(ObjectUtils.isNotEmpty(userProfile), "userProfile", userProfile);
        queryWrapper.orderBy(StringUtils.hasText(sortField),sortOrder.equals(OrderConstant.ORDER_ASC), sortField);
        return queryWrapper;

    }

    @Override
    public boolean isAdmin(User user){
        if (user == null)
            return false;
        return user.getUserRole().equals(UserRoleEnum.ADMIN.getValue());
    }



}




