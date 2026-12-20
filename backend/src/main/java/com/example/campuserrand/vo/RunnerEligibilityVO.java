package com.example.campuserrand.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 跑腿员接单资格返回对象。
 *
 * 前端任务大厅用它展示是否可接单、不可接单原因、未完成订单数和信用分。
 */
@Data
@AllArgsConstructor
public class RunnerEligibilityVO {
    private boolean eligible;
    private String reason;
    private Integer ongoingOrderCount;
    private Integer creditScore;
    private String status;
}
