package com.microgrid.common;

import lombok.Getter;

/**
 * 业务异常类
 * 支持错误码枚举和自定义消息
 */
@Getter
public class BusinessException extends RuntimeException {
    private final int code;
    private final ErrorCode errorCode;

    public BusinessException(String message) {
        super(message);
        this.code = ErrorCode.BUSINESS_ERROR.getCode();
        this.errorCode = ErrorCode.BUSINESS_ERROR;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
        this.errorCode = ErrorCode.fromCode(code);
    }

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.code = errorCode.getCode();
        this.errorCode = errorCode;
    }

    /**
     * 判断是否为认证相关错误
     */
    public boolean isAuthError() {
        return errorCode != null && errorCode.isAuthError();
    }

    /**
     * 判断是否为系统内部错误
     */
    public boolean isSystemError() {
        return errorCode != null && errorCode.isSystemError();
    }
}
