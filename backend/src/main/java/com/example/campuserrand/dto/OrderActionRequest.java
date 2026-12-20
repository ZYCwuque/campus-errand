package com.example.campuserrand.dto;

import lombok.Data;

import java.math.BigDecimal;


/**
 * 订单动作请求。
 *
 * 用于接单、取件、送达、完成、取消、状态备注等操作；
 * operatorId 仅为兼容旧前端字段，真实操作者必须以 token 中的当前用户为准。
 */
@Data
public class OrderActionRequest {
    private Long operatorId;
    private String remark;
    private BigDecimal runnerLatitude;
    private BigDecimal runnerLongitude;
}
