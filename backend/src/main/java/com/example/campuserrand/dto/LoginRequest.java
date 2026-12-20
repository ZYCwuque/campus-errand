package com.example.campuserrand.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求。
 *
 * 密码为用户输入的明文，只用于本次校验；数据库中保存的是 BCrypt 哈希。
 */
@Data
public class LoginRequest {
    @NotBlank
    private String username;
    @NotBlank
    private String password;
}
