package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 顺路加带请求。
 *
 * 学生发起后由当前订单跑腿员处理；接受时追加冻结费用并计入订单结算。
 */
@Data
@TableName("order_add_on_request")
public class OrderAddOnRequest {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long requesterId;
    private Long runnerId;
    private String title;
    private String content;
    private String pickupAddress;
    private BigDecimal pickupLatitude;
    private BigDecimal pickupLongitude;
    private String deliveryAddress;
    private BigDecimal deliveryLatitude;
    private BigDecimal deliveryLongitude;
    private BigDecimal extraFee;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
