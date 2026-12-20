package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用实体基类。
 *
 * 集中保存创建/更新时间、逻辑删除、租户等公共字段，减少各业务表重复定义。
 */
@Data
public class BaseEntity {
    private String creator;
    private LocalDateTime createTime;
    private String updater;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
    private Long tenantId;
}
