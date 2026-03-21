package com.yy.yupicture.exception;


/**
 * 抛异常工具类 层层递进
 */
public class ThrowUtil {

    /**
     * 条件成立则抛异常
     *
     * @param condition
     * @param runtimeException
     */
    public static void throwIf(boolean condition, RuntimeException runtimeException) {
        if (condition) {
            throw runtimeException;
        }
    }


    /**
     * 条件成立则抛异常
     *
     * @param condition
     * @param errorcode
     */
    public static void throwIf(boolean condition, ErrorCode errorcode) {
        throwIf(condition, new MyException(errorcode));
    }


    /**
     * 条件成立则抛异常，且自定义错误信息
     *
     * @param condition
     * @param errorcode
     * @param message
     */
    public static void throwIf(boolean condition, ErrorCode errorcode, String message) {
        throwIf(condition, new MyException(errorcode, message));
    }
}
