package com.example.campuserrand.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 发布订单请求。
 *
 * requesterId 仅为兼容旧结构，后端创建订单时会使用当前登录学生作为发布者，
 * 费用、预计耗时、截止时间、地点等字段会在服务层再次校验。
 */
@Data
public class OrderCreateRequest {
    private Long requesterId;
    @NotBlank
    @Size(max = 20)
    private String type;
    @NotBlank
    @Size(min = 2, max = 60)
    private String title;
    private Long pickupLocationId;
    @NotBlank
    @Size(min = 2, max = 120)
    private String pickupAddress;
    private BigDecimal pickupLatitude;
    private BigDecimal pickupLongitude;
    private Long deliveryLocationId;
    @NotBlank
    @Size(min = 2, max = 120)
    private String deliveryAddress;
    private BigDecimal deliveryLatitude;
    private BigDecimal deliveryLongitude;
    @Size(max = 200)
    private String itemDesc;
    /**
     * 兼容旧客户端字段。订单创建时服务端会重新计算系统定价并覆盖该值。
     */
    private BigDecimal fee;
    private BigDecimal suggestedReward;
    @NotNull
    @Min(5)
    @Max(240)
    private Integer estimatedMinutes;
    private LocalDateTime deadline;
    @Size(max = 200)
    private String remark;
    private Integer isUrgent;
    @Size(max = 100)
    private String tags;
}
