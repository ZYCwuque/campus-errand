package com.example.campuserrand.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campuserrand.entity.OperationLog;

import java.time.LocalDateTime;

/**
 * 操作日志服务。
 *
 * 记录登录、订单、钱包、投诉、地点管理等关键操作，写入失败不应影响主业务流程。
 */
public interface OperationLogService {
    void log(Long operatorId, String action, String targetType, Long targetId, String detail);

    void logSystem(String action, String targetType, Long targetId, String detail);

    IPage<OperationLog> pageLogs(
            Integer page,
            Integer size,
            String action,
            String operatorRole,
            String keyword,
            LocalDateTime startTime,
            LocalDateTime endTime
    );
}
