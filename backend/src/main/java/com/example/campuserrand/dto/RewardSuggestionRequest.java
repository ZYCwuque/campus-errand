package com.example.campuserrand.dto;

import lombok.Data;

/**
 * 费用建议请求。
 *
 * 系统根据任务类型、耗时、加急、标签和地点区域估算建议报酬，
 * 该结果只作建议，不强制覆盖学生最终填写的费用。
 */
@Data
public class RewardSuggestionRequest {
    private String taskType;
    private Integer estimatedMinutes;
    private Integer distanceMeters;
    private Integer durationSeconds;
    private Integer isUrgent;
    private String tags;
    private Long pickupLocationId;
    private Long deliveryLocationId;
}
