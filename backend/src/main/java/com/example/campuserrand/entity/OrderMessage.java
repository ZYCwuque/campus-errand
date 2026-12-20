package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单内临时消息。
 *
 * 聊天只在订单双方之间开放，系统消息用于记录加带协商等关键动作。
 */
@Data
@TableName("order_message")
public class OrderMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long senderId;
    private Long receiverId;
    private String content;
    private String messageType;
    @TableField("is_read")
    private Integer isRead;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
