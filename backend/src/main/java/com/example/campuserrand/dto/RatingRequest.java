package com.example.campuserrand.dto;

import lombok.Data;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
/**
 * 订单评价请求。
 *
 * 评价人必须是订单发布者或接单跑腿员，后端会根据当前用户身份确定 fromUserId。
 */
@Data
public class RatingRequest {
    private Long fromUserId;
    private Long toUserId;
    @NotNull
    @Min(1)
    @Max(5)
    private Integer score;
    private String content;
}
