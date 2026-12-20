package com.example.campuserrand.service;

/**
 * 信用分服务。
 *
 * 统一处理扣分、恢复和信用分流水写入，避免业务代码直接修改用户分数。
 */
public interface CreditScoreService {
    void changeScore(Long userId, Long orderId, Integer changeValue, String reason);
}
