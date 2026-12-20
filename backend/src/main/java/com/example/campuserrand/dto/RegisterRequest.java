package com.example.campuserrand.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 注册请求。
 *
 * 后端会对密码做 BCrypt 加密后入库，并初始化钱包、信用分等演示数据。
 */
@Data
public class RegisterRequest {
    @NotBlank
    @Size(min = 4, max = 32)
    private String username;
    @NotBlank
    @Size(min = 6, max = 64)
    private String password;
    @NotBlank
    @Size(min = 2, max = 20)
    private String nickname;
    @NotBlank
    private String role;
    @Size(max = 20)
    private String studentNo;
    @Pattern(regexp = "^$|^1\\d{10}$", message = "手机号格式不正确，请填写 11 位手机号")
    private String phone;
}
