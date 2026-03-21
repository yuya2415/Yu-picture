package com.yy.yupicture.aop;

import com.yy.yupicture.annotation.AuthCheck;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.enums.UserRoleEnum;
import com.yy.yupicture.service.UserService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import com.yy.yupicture.exception.ErrorCode;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

@Aspect
@Component
public class AuthInterceptor {
    @Resource
    private UserService userService;
    @Resource
    private HttpServletRequest request;

    /**
     * 执行拦截
     * @param joinPoint
     * @param authCheck
     * @return
     */
    @Around("@annotation(authCheck)")
    public Object doInterceptor(ProceedingJoinPoint joinPoint , AuthCheck authCheck) throws Throwable {
        //1. 获取用户
        User user = userService.getLoginUser(request);
        //2. 通过注解获取当前方法的访问权限要求
        String mustRole = authCheck.mustRole();
        UserRoleEnum mustRoleEnum = UserRoleEnum.getEnumByValue(mustRole);

        //3.无权限要求，直接放行
        if (mustRoleEnum == null) {
            return joinPoint.proceed();
        }

        //4.有权限要求，判断用户权限
        if (user.getUserRole() == null)
            throw new MyException(ErrorCode.NO_AUTH_ERROR);
        //管理员
        if (UserRoleEnum.ADMIN.equals(mustRoleEnum) && !user.getUserRole().equals(UserRoleEnum.ADMIN.getValue())) {
            throw new MyException(ErrorCode.NO_AUTH_ERROR, "无管理员权限");
        }

        return   joinPoint.proceed();
        }



    }

