package com.example.campuserrand.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 发起投诉请求。
 *
 * 投诉人必须是订单相关方，后端会从登录用户上下文获取真实发起人。
 */
@Data
public class DisputeRequest {
    private Long initiatorId;
    @NotBlank
    private String reason;
}
