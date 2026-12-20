package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 订单状态轨迹实体。
 *
 * 每次状态变化或轻量备注都会形成一条记录，前端订单详情时间线直接读取这里。
 */
@Data
@TableName("order_status_log")
@EqualsAndHashCode(callSuper = true)
public class OrderStatusLog extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String fromStatus;
    private String toStatus;
    private Long operatorId;
    private String remark;
}
