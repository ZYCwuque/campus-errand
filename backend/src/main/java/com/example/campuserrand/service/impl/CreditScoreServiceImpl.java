package com.example.campuserrand.service.impl;

import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.entity.CreditScoreLog;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.CreditScoreLogMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.CreditScoreService;
import com.example.campuserrand.service.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 信用分服务。
 *
 * 投诉判责、跑腿员取消、超时、好评恢复等场景都会通过这里变更信用分，
 * 保证用户表分数和 credit_score_log 记录同步。
 */
@Service
public class CreditScoreServiceImpl implements CreditScoreService {
    private final SysUserMapper userMapper;
    private final CreditScoreLogMapper creditScoreLogMapper;
    private final NotificationService notificationService;

    public CreditScoreServiceImpl(SysUserMapper userMapper,
                                  CreditScoreLogMapper creditScoreLogMapper,
                                  NotificationService notificationService) {
        this.userMapper = userMapper;
        this.creditScoreLogMapper = creditScoreLogMapper;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeScore(Long userId, Long orderId, Integer changeValue, String reason) {
        SysUser user = userMapper.selectForUpdate(userId);
        if (user == null) {
            throw new BusinessException("信用分用户不存在");
        }
        if ("ADMIN".equals(user.getRole())) {
            return;
        }
        int current = user.getCreditScore() == null ? 100 : user.getCreditScore();
        int next = Math.max(0, Math.min(100, current + changeValue));
        user.setCreditScore(next);
        userMapper.updateById(user);

        CreditScoreLog log = new CreditScoreLog();
        log.setUserId(userId);
        log.setOrderId(orderId);
        log.setChangeValue(next - current);
        log.setScoreAfter(next);
        log.setReason(reason);
        creditScoreLogMapper.insert(log);

        notificationService.notifyUser(
                userId,
                "信用分变动通知",
                "信用分变化 " + (next - current > 0 ? "+" : "") + (next - current) + "，当前为 " + next + " 分。原因：" + reason,
                "CREDIT",
                orderId == null ? "SYSTEM" : "ORDER",
                orderId
        );
    }
}
