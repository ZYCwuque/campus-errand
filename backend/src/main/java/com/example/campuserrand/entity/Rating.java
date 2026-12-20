package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 订单评价实体。
 *
 * 保存订单相关方之间的评分和评价内容，并可触发好评信用分恢复规则。
 */
@Data
@TableName("rating")
@EqualsAndHashCode(callSuper = true)
public class Rating extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long fromUserId;
    private Long toUserId;
    private Integer score;
    private String content;
}
