package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 站内消息实体。
 *
 * 订单状态、投诉、钱包、信用分等事件会生成通知，前端通过未读数和消息中心展示。
 */
@Data
@TableName("notification")
@EqualsAndHashCode(callSuper = true)
public class Notification extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String title;
    private String content;
    private String type;
    private String relatedType;
    private Long relatedId;
    @TableField("is_read")
    private Integer isRead;
    private LocalDateTime readAt;
}
