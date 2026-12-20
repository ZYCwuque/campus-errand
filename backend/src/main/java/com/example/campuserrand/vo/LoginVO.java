package com.example.campuserrand.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 登录返回对象。
 *
 * 包含简单 token 和当前用户信息，前端后续请求会自动携带 token。
 */
@Data
@AllArgsConstructor
public class LoginVO {
    private Long id;
    private String username;
    private String nickname;
    private String role;
    private String phone;
    private BigDecimal walletBalance;
    private BigDecimal frozenAmount;
    private Integer creditScore;
    private String token;
}
