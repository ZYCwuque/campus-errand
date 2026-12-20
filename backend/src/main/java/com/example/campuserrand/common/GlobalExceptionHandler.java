package com.example.campuserrand.common;

import org.springframework.dao.DataAccessException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> handleBusiness(BusinessException ex) {
        return ApiResponse.fail(ex.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ApiResponse<Void> handleValidation(Exception ex) {
        return ApiResponse.fail("参数校验失败，请检查必填项和格式");
    }

    @ExceptionHandler(DataAccessException.class)
    public ApiResponse<Void> handleDataAccess(DataAccessException ex) {
        String message = rootMessage(ex);
        if (message.contains("Unknown column") || message.contains("doesn't exist")) {
            return ApiResponse.fail("数据库结构未升级，请先执行 database 目录下的升级脚本");
        }
        return ApiResponse.fail("数据库访问异常，请稍后重试");
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleException(Exception ex) {
        String message = rootMessage(ex);
        if (message.contains("Unknown column") || message.contains("doesn't exist")) {
            return ApiResponse.fail("数据库结构未升级，请先执行 database 目录下的升级脚本");
        }
        if (message.isBlank()) {
            message = "请稍后重试";
        }
        return ApiResponse.fail("系统异常：" + message);
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null ? "" : message;
    }
}
