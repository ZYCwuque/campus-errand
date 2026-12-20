package com.example.campuserrand.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 钱包充值请求。
 *
 * 演示环境不接入真实支付渠道，只用于生成充值流水并增加当前用户余额。
 */
@Data
public class RechargeRequest {
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal amount;
}
