package com.example.campuserrand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿员订单内最新位置。
 *
 * 每个进行中订单只保存一条最新位置，避免保留无意义历史轨迹。
 */
@Data
@TableName("runner_location")
public class RunnerLocation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long runnerId;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private BigDecimal accuracy;
    private String source;
    private LocalDateTime lastReportTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
