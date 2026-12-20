package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体。
 *
 * 保存关键操作的操作者、角色、动作、目标对象和详情，供管理员审计。
 */
@Data
@TableName("operation_log")
public class OperationLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long operatorId;
    private String operatorUsername;
    private String operatorRole;
    private String action;
    private String targetType;
    private Long targetId;
    private String detail;
    private String ipAddress;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
