package com.example.campuserrand.common;

/**
 * 业务异常。
 *
 * 用于表达“用户操作不满足业务规则”的情况，例如余额不足、无权操作订单、
 * 信用分过低不能接单等。它会被全局异常处理器转换成明确的中文错误提示。
 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
