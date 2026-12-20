package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.CreditScoreService;
import com.example.campuserrand.service.OperationLogService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 信用分自动恢复定时任务。
 *
 * 每天按配置时间扫描信用分低于 100 的非管理员用户，逐步恢复信用分并记录日志。
 */
@Component
public class CreditScoreRecoveryTask {
    private final SysUserMapper userMapper;
    private final CreditScoreService creditScoreService;
    private final OperationLogService operationLogService;

    public CreditScoreRecoveryTask(SysUserMapper userMapper,
                                   CreditScoreService creditScoreService,
                                   OperationLogService operationLogService) {
        this.userMapper = userMapper;
        this.creditScoreService = creditScoreService;
        this.operationLogService = operationLogService;
    }

    @Scheduled(cron = "${campus-errand.credit.recovery-cron:0 0 3 * * ?}")
    public void recoverCreditScore() {
        List<SysUser> users = userMapper.selectList(
                new LambdaQueryWrapper<SysUser>()
                        .lt(SysUser::getCreditScore, 100)
                        .eq(SysUser::getStatus, "ACTIVE")
                        .ne(SysUser::getRole, "ADMIN")
        );
        for (SysUser user : users) {
            creditScoreService.changeScore(user.getId(), null, 1, "信用分定时恢复");
            operationLogService.logSystem("SYSTEM_RECOVER_CREDIT_SCORE", "USER", user.getId(), "系统自动恢复信用分 +1");
        }
    }
}
