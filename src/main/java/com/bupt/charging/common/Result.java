package com.bupt.charging.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 统一 API 响应封装
 * @param <T> 数据类型
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Result<T> {

    private int code;
    private String message;
    private T data;

    private Result() {}

    // ── 工厂方法 ──

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 200;
        r.message = "success";
        r.data = data;
        return r;
    }

    public static <T> Result<T> ok(String message, T data) {
        Result<T> r = new Result<>();
        r.code = 200;
        r.message = message;
        r.data = data;
        return r;
    }

    public static <T> Result<T> fail(String message) {
        return fail(400, message);
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        return r;
    }

    public static <T> Result<T> fail(int code, String message, T data) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        r.data = data;
        return r;
    }

    // ── 常用快捷方法 ──

    public static <T> Result<T> error(String message) {
        return fail(500, message);
    }

    public static <T> Result<T> unauthorized(String message) {
        return fail(401, message != null ? message : "未登录");
    }

    public static <T> Result<T> forbidden(String message) {
        return fail(403, message != null ? message : "无权限");
    }

    public static <T> Result<T> notFound(String message) {
        return fail(404, message != null ? message : "资源不存在");
    }

    // ── 判断 ──

    public boolean isOk() {
        return this.code == 200;
    }

    // ── Getters ──

    public int getCode() { return code; }
    public String getMessage() { return message; }
    public T getData() { return data; }
}
