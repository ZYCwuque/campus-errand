package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.LoginRequest;
import com.example.campuserrand.dto.RegisterRequest;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.security.JwtTokenService;
import com.example.campuserrand.service.AuthService;
import com.example.campuserrand.service.OperationLogService;
import com.example.campuserrand.vo.LoginVO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 认证服务。
 *
 * 负责登录、注册、BCrypt 密码校验和 JWT 生成。
 * 演示账号仍然保留，但数据库中保存的是加密后的密码。
 */
@Service
public class AuthServiceImpl implements AuthService {
    private final SysUserMapper userMapper;
    private final OperationLogService operationLogService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AuthServiceImpl(SysUserMapper userMapper,
                           OperationLogService operationLogService,
                           PasswordEncoder passwordEncoder,
                           JwtTokenService jwtTokenService) {
        this.userMapper = userMapper;
        this.operationLogService = operationLogService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @Override
    public LoginVO login(LoginRequest request) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername())
                .eq(SysUser::getStatus, "ACTIVE"));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        operationLogService.log(user.getId(), "LOGIN_SUCCESS", "USER", user.getId(), "用户登录成功");
        return toLoginVO(user);
    }

    @Override
    public LoginVO register(RegisterRequest request) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername()));
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname());
        user.setRole(request.getRole());
        user.setStudentNo(request.getStudentNo());
        user.setPhone(request.getPhone());
        user.setStatus("ACTIVE");
        user.setWalletBalance("RUNNER".equals(request.getRole()) ? BigDecimal.ZERO : new BigDecimal("50.00"));
        user.setFrozenAmount(BigDecimal.ZERO);
        user.setCreditScore(100);
        userMapper.insert(user);
        return toLoginVO(user);
    }

    private LoginVO toLoginVO(SysUser user) {
        return new LoginVO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getRole(),
                user.getPhone(),
                user.getWalletBalance(),
                user.getFrozenAmount(),
                user.getCreditScore(),
                jwtTokenService.generateToken(user.getId())
        );
    }
}
