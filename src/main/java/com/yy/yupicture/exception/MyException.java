package com.yy.yupicture.exception;

import lombok.Getter;

@Getter
public class MyException extends RuntimeException{

    /**
     * 错误码
     * @param code
     * @param message
     */
    private final int code;


    public MyException(int code, String message) {
        super(message);
        this.code = code;
    }
    public MyException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }
    public MyException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

}
