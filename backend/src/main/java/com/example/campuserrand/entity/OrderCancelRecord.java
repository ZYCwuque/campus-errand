package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单取消记录实体。
 *
 * 用于追踪学生或跑腿员取消原因，并支持最近 7 天频繁取消等接单资格判断。
 */
@Data
@TableName("order_cancel_record")
public class OrderCancelRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long operatorId;
    private String operatorRole;
    private String fromStatus;
    private String actionResult;
    private String reason;
    private LocalDateTime createdAt;
}
