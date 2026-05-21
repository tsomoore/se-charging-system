package com.bupt.charging.common;

/**
 * 业务异常 — 由 Service 层抛出，GlobalExceptionHandler 统一捕获
 * 包含业务错误码与用户可读消息
 */
public class BusinessException extends RuntimeException {

    private final int code;
    private final Object data;

    public BusinessException(String message) {
        super(message);
        this.code = 400;
        this.data = null;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
        this.data = null;
    }

    public BusinessException(int code, String message, Object data) {
        super(message);
        this.code = code;
        this.data = data;
    }

    public int getCode() { return code; }
    public Object getData() { return data; }
}
