package com.yy.yupicture.exception;

import com.yy.yupicture.common.BaseResponse;
import com.yy.yupicture.common.ResultUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 自定义异常处理，按自己的方式处理异常，覆盖掉SpringBoot默认的异常处理，更加适合自己的业务逻辑
 */
@RestControllerAdvice // 表示这个类是SpringMVC的异常处理器
@Slf4j // 日志
public class GlobalExceptionHandler
{

    /**
     * 拦截自定义异常
     * @param e
     */
    @ExceptionHandler(MyException.class)
    public BaseResponse<?> myExceptionHandler(MyException e)
    {
        log.error("MyException:", e);
        return new BaseResponse<>(e.getCode(), e.getMessage());
    }

    /**
     * 拦截所有异常
     * @param e
     */
    @ExceptionHandler(RuntimeException.class)
    public BaseResponse<?> exceptionHandler(RuntimeException e)
        {
            log.error("Exception:", e);
            return ResultUtil.error(ErrorCode.SYSTEM_ERROR, "系统错误");
        }
}
