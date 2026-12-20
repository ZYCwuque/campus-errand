package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 钱包流水实体。
 *
 * 充值、冻结、退款、结算等资金变化都需要写入流水，保证钱包金额可追溯。
 */
@Data
@TableName("wallet_transaction")
@EqualsAndHashCode(callSuper = true)
public class WalletTransaction extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long orderId;
    private String type;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String remark;
}
