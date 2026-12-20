package com.example.campuserrand.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一接口返回结构。
 *
 * 前端所有 axios 请求都会按照 code/message/data 解析，所以后端控制器不要直接返回裸对象。
 * 这样可以让成功、业务失败、系统异常在前端呈现为一致的处理逻辑。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    private Integer code;
    private String message;
    private T data;

    /**
     * 成功响应，data 中放实际业务数据。
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(200, "success", data);
    }

    /**
     * 无返回体的成功响应，常用于删除、标记已读等操作。
     */
    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(200, "success", null);
    }

    /**
     * 失败响应，message 面向前端用户提示。
     */
    public static ApiResponse<Void> fail(String message) {
        return new ApiResponse<>(500, message, null);
    }
}
