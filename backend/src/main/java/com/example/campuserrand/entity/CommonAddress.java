package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 用户常用地址实体。
 *
 * 学生可维护自己的常用取送地址，发布任务时快速填充。
 */
@Data
@TableName("common_address")
@EqualsAndHashCode(callSuper = true)
public class CommonAddress extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String name;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String contactName;
    private String contactPhone;
    private String remark;
    private Integer isDefault;
}
