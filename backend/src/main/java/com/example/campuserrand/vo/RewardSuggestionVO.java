package com.example.campuserrand.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 费用建议返回对象。
 *
 * suggestedReward 是最终建议金额，detailItems 用于前端展示每一项加价原因。
 */
@Data
@AllArgsConstructor
public class RewardSuggestionVO {
    private BigDecimal suggestedReward;
    private BigDecimal baseReward;
    private List<String> detailItems;
    private String message;
}
