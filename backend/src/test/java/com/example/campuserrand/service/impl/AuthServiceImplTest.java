package com.example.campuserrand.service.impl;

import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.LoginRequest;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.security.JwtTokenService;
import com.example.campuserrand.service.OperationLogService;
import com.example.campuserrand.vo.LoginVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {
    private SysUserMapper userMapper;
    private OperationLogService operationLogService;
    private PasswordEncoder passwordEncoder;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        userMapper = Mockito.mock(SysUserMapper.class);
        operationLogService = Mockito.mock(OperationLogService.class);
        passwordEncoder = new BCryptPasswordEncoder();
        JwtTokenService jwtTokenService = new JwtTokenService(
                "test-only-jwt-secret-key-for-unit-tests-32bytes", 86400
        );
        authService = new AuthServiceImpl(userMapper, operationLogService, passwordEncoder, jwtTokenService);
    }

    @Test
    void login_shouldReturnToken_whenPasswordMatches() {
        SysUser user = buildUser(passwordEncoder.encode("123456"));
        when(userMapper.selectOne(any())).thenReturn(user);

        LoginRequest request = new LoginRequest();
        request.setUsername("student");
        request.setPassword("123456");

        LoginVO vo = authService.login(request);
        assertNotNull(vo.getToken());
    }

    @Test
    void login_shouldThrow_whenPasswordNotMatch() {
        SysUser user = buildUser(passwordEncoder.encode("123456"));
        when(userMapper.selectOne(any())).thenReturn(user);

        LoginRequest request = new LoginRequest();
        request.setUsername("student");
        request.setPassword("wrong");

        assertThrows(BusinessException.class, () -> authService.login(request));
    }

    private SysUser buildUser(String password) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("student");
        user.setPassword(password);
        user.setNickname("测试学生");
        user.setRole("STUDENT");
        user.setPhone("13800000001");
        user.setWalletBalance(new BigDecimal("100"));
        user.setFrozenAmount(BigDecimal.ZERO);
        user.setCreditScore(100);
        user.setStatus("ACTIVE");
        return user;
    }
}

