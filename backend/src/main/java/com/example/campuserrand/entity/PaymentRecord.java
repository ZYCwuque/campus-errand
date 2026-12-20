package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付记录实体。
 *
 * 当前课设主要使用钱包流水表达资金变化，此表保留给后续扩展真实支付或支付状态追踪。
 */
@Data
@TableName("payment_record")
@EqualsAndHashCode(callSuper = true)
public class PaymentRecord extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private BigDecimal amount;
    private String payStatus;
    private LocalDateTime payTime;
}
