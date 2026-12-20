package com.example.campuserrand.service;

import com.example.campuserrand.dto.LoginRequest;
import com.example.campuserrand.dto.RegisterRequest;
import com.example.campuserrand.vo.LoginVO;

/**
 * 认证服务。
 *
 * 负责登录、注册、演示账号认证和 token 返回，不把密码校验逻辑暴露给控制器。
 */
public interface AuthService {
    LoginVO login(LoginRequest request);

    LoginVO register(RegisterRequest request);
}
