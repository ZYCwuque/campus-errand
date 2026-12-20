package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 系统用户实体。
 *
 * role 区分学生、跑腿员、管理员；钱包余额、冻结金额和信用分共同支撑订单资金与资格限制。
 */
@Data
@TableName("sys_user")
@EqualsAndHashCode(callSuper = true)
public class SysUser extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String nickname;
    private String role;
    private String studentNo;
    private String phone;
    private String status;
    private BigDecimal walletBalance;
    private BigDecimal frozenAmount;
    private Integer creditScore;
}
