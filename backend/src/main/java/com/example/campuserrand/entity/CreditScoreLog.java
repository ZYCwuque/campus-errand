package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 信用分变动记录实体。
 *
 * 投诉判责、跑腿员违约、超时和好评恢复都会记录变动原因与变动后分数。
 */
@Data
@TableName("credit_score_log")
@EqualsAndHashCode(callSuper = true)
public class CreditScoreLog extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long orderId;
    private Integer changeValue;
    private Integer scoreAfter;
    private String reason;
}
