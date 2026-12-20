package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 校园地点字典实体。
 *
 * 统一维护快递点、食堂、宿舍区、教学楼等规范地点，减少地址随意填写。
 */
@Data
@TableName("campus_location")
public class CampusLocation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String alias;
    private String type;
    private String area;
    private String description;
    private Integer enabled;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
