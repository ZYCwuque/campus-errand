package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.campuserrand.entity.OperationLog;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.OperationLogMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.OperationLogService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * 操作日志服务。
 *
 * 记录登录、发布订单、接单、取消、投诉处理、地点维护、系统自动任务等关键动作。
 * 写日志失败不应该影响主业务，因此这里会捕获异常并写普通日志。
 */
@Service
public class OperationLogServiceImpl implements OperationLogService {
    private static final Logger log = LoggerFactory.getLogger(OperationLogServiceImpl.class);
    private final OperationLogMapper operationLogMapper;
    private final SysUserMapper userMapper;

    public OperationLogServiceImpl(OperationLogMapper operationLogMapper, SysUserMapper userMapper) {
        this.operationLogMapper = operationLogMapper;
        this.userMapper = userMapper;
    }

    @Override
    public void log(Long operatorId, String action, String targetType, Long targetId, String detail) {
        write(operatorId, action, targetType, targetId, detail, false);
    }

    @Override
    public void logSystem(String action, String targetType, Long targetId, String detail) {
        write(0L, action, targetType, targetId, detail, true);
    }

    @Override
    public IPage<OperationLog> pageLogs(
            Integer page,
            Integer size,
            String action,
            String operatorRole,
            String keyword,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<OperationLog>()
                .eq(StringUtils.hasText(action), OperationLog::getAction, action)
                .eq(StringUtils.hasText(operatorRole), OperationLog::getOperatorRole, operatorRole)
                .ge(startTime != null, OperationLog::getCreatedAt, startTime)
                .le(endTime != null, OperationLog::getCreatedAt, endTime)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(OperationLog::getOperatorUsername, keyword.trim())
                        .or()
                        .like(OperationLog::getDetail, keyword.trim())
                        .or()
                        .like(OperationLog::getTargetType, keyword.trim()))
                .orderByDesc(OperationLog::getCreatedAt);
        return operationLogMapper.selectPage(new Page<>(page == null ? 1 : page, size == null ? 10 : size), wrapper);
    }

    private void write(Long operatorId, String action, String targetType, Long targetId, String detail, boolean system) {
        try {
            OperationLog item = new OperationLog();
            item.setOperatorId(operatorId);
            item.setAction(action);
            item.setTargetType(targetType);
            item.setTargetId(targetId);
            item.setDetail(detail);
            item.setIpAddress(resolveIp(system));
            item.setCreatedAt(LocalDateTime.now());
            if (system || operatorId == null || operatorId <= 0) {
                item.setOperatorUsername("SYSTEM");
                item.setOperatorRole("SYSTEM");
            } else {
                SysUser user = userMapper.selectById(operatorId);
                item.setOperatorUsername(user == null ? "UNKNOWN" : user.getUsername());
                item.setOperatorRole(user == null ? "UNKNOWN" : user.getRole());
            }
            operationLogMapper.insert(item);
        } catch (Exception ex) {
            log.warn("operation log write failed: action={}, targetType={}, targetId={}", action, targetType, targetId, ex);
        }
    }

    private String resolveIp(boolean system) {
        if (system) {
            return "SYSTEM";
        }
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "N/A";
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
