package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 投诉实体。
 *
 * 记录订单相关方发起的投诉原因、状态和管理员处理结果。
 */
@Data
@TableName("dispute")
@EqualsAndHashCode(callSuper = true)
public class Dispute extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long initiatorId;
    private String reason;
    private String status;
    private String adminResult;
}
