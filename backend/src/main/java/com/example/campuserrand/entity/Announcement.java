package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 平台公告实体。
 *
 * 管理员发布后展示在首页工作台，适合用于校园通知、系统维护提醒等轻量内容。
 */
@Data
@TableName("announcement")
@EqualsAndHashCode(callSuper = true)
public class Announcement extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String content;
    private Integer visible;
    private LocalDateTime publishTime;
}
