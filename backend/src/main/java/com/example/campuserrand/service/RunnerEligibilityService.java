package com.example.campuserrand.service;

import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.vo.RunnerEligibilityVO;

import java.math.BigDecimal;

/**
 * 跑腿员接单资格服务。
 *
 * 集中判断账号状态、信用分、投诉中订单、未完成订单数和频繁取消等限制条件。
 */
public interface RunnerEligibilityService {
    RunnerEligibilityVO checkEligibility(Long runnerId);

    RunnerEligibilityVO checkEligibilityForOrder(Long runnerId, ErrandOrder order);

    RunnerEligibilityVO checkEligibilityForOrder(Long runnerId, ErrandOrder order, BigDecimal runnerLatitude, BigDecimal runnerLongitude);
}
