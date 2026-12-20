package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿订单主表实体。
 *
 * 承载订单状态、取送地点、报酬、标签、加急、超时和取消信息。
 */
@Data
@TableName("errand_order")
@EqualsAndHashCode(callSuper = true)
public class ErrandOrder extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long requesterId;
    private Long runnerId;
    private String type;
    private String title;
    private Long pickupLocationId;
    private String pickupAddress;
    private BigDecimal pickupLatitude;
    private BigDecimal pickupLongitude;
    private Long deliveryLocationId;
    private String deliveryAddress;
    private BigDecimal deliveryLatitude;
    private BigDecimal deliveryLongitude;
    private String itemDesc;
    private BigDecimal fee;
    private BigDecimal suggestedReward;
    private Integer estimatedMinutes;
    private LocalDateTime deadline;
    private String status;
    private String remark;
    private Integer isUrgent;
    private String tags;
    private Integer isTimeout;
    private LocalDateTime timeoutAt;
    private String timeoutReason;
    private String cancelReason;
    private Long cancelBy;
    private String cancelRole;
    private LocalDateTime cancelAt;
    private LocalDateTime lastStatusTime;

    @TableField(exist = false)
    private String pickupLocationName;
    @TableField(exist = false)
    private String pickupLocationType;
    @TableField(exist = false)
    private String pickupLocationArea;
    @TableField(exist = false)
    private String deliveryLocationName;
    @TableField(exist = false)
    private String deliveryLocationType;
    @TableField(exist = false)
    private String deliveryLocationArea;
}
