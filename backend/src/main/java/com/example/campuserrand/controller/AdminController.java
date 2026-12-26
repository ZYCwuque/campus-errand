package com.example.campuserrand.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.entity.Announcement;
import com.example.campuserrand.entity.Dispute;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderAttachment;
import com.example.campuserrand.entity.OperationLog;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.AnnouncementMapper;
import com.example.campuserrand.mapper.DisputeMapper;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderAttachmentMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.AdminService;
import com.example.campuserrand.service.CreditScoreService;
import com.example.campuserrand.service.NotificationService;
import com.example.campuserrand.service.OperationLogService;
import com.example.campuserrand.vo.DisputeDetailVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理员后台控制器。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;
    private final SysUserMapper userMapper;
    private final DisputeMapper disputeMapper;
    private final ErrandOrderMapper orderMapper;
    private final AnnouncementMapper announcementMapper;
    private final CreditScoreService creditScoreService;
    private final NotificationService notificationService;
    private final OperationLogService operationLogService;
    private final OrderAttachmentMapper orderAttachmentMapper;

    public AdminController(AdminService adminService,
                           SysUserMapper userMapper,
                           DisputeMapper disputeMapper,
                           ErrandOrderMapper orderMapper,
                           AnnouncementMapper announcementMapper,
                           CreditScoreService creditScoreService,
                           NotificationService notificationService,
                           OperationLogService operationLogService,
                           OrderAttachmentMapper orderAttachmentMapper) {
        this.adminService = adminService;
        this.userMapper = userMapper;
        this.disputeMapper = disputeMapper;
        this.orderMapper = orderMapper;
        this.announcementMapper = announcementMapper;
        this.creditScoreService = creditScoreService;
        this.notificationService = notificationService;
        this.operationLogService = operationLogService;
        this.orderAttachmentMapper = orderAttachmentMapper;
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        return ApiResponse.ok(adminService.dashboard());
    }

    @GetMapping("/operation-logs")
    public ApiResponse<IPage<OperationLog>> operationLogs(
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String operatorRole,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime
    ) {
        requireAdmin(userId);
        return ApiResponse.ok(operationLogService.pageLogs(page, size, action, operatorRole, keyword, startTime, endTime));
    }

    @GetMapping("/statistics/order-trend")
    public ApiResponse<List<Map<String, Object>>> orderTrend(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                             @RequestParam(defaultValue = "7") Integer days) {
        requireAdmin(userId);
        return ApiResponse.ok(adminService.orderTrend(days));
    }

    @GetMapping("/statistics/task-type")
    public ApiResponse<List<Map<String, Object>>> taskTypeStats(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        return ApiResponse.ok(adminService.taskTypeStats());
    }

    @GetMapping("/statistics/order-status")
    public ApiResponse<List<Map<String, Object>>> orderStatusStats(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        return ApiResponse.ok(adminService.orderStatusStats());
    }

    @GetMapping("/statistics/dispute-status")
    public ApiResponse<List<Map<String, Object>>> disputeStatusStats(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        return ApiResponse.ok(adminService.disputeStatusStats());
    }

    @GetMapping("/statistics/runner-ranking")
    public ApiResponse<List<Map<String, Object>>> runnerRanking(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                                @RequestParam(defaultValue = "5") Integer limit) {
        requireAdmin(userId);
        return ApiResponse.ok(adminService.runnerRanking(limit));
    }

    @GetMapping("/statistics/wallet-flow")
    public ApiResponse<List<Map<String, Object>>> walletFlow(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                             @RequestParam(defaultValue = "7") Integer days) {
        requireAdmin(userId);
        return ApiResponse.ok(adminService.walletFlow(days));
    }

    @GetMapping("/users")
    public ApiResponse<List<SysUser>> users(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        List<SysUser> users = userMapper.selectList(null).stream()
                .map(this::toAdminUserView)
                .collect(Collectors.toList());
        return ApiResponse.ok(users);
    }

    @PutMapping("/users/{id}")
    @Transactional(rollbackFor = Exception.class)
    public ApiResponse<SysUser> updateUser(@RequestHeader(value = "X-User-Id", required = false) Long adminId,
                                           @PathVariable Long id,
                                           @RequestBody SysUser body) {
        requireAdmin(adminId);
        SysUser user = userMapper.selectForUpdate(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        validateUserUpdate(body);
        if (body.getNickname() != null) user.setNickname(body.getNickname());
        if (body.getPhone() != null) user.setPhone(body.getPhone());
        if (body.getStudentNo() != null) user.setStudentNo(body.getStudentNo());
        if (body.getRole() != null) user.setRole(body.getRole());
        if (body.getStatus() != null) user.setStatus(body.getStatus());
        if (body.getWalletBalance() != null) user.setWalletBalance(body.getWalletBalance());
        if (body.getFrozenAmount() != null) user.setFrozenAmount(body.getFrozenAmount());
        if (body.getCreditScore() != null) user.setCreditScore(body.getCreditScore());
        userMapper.updateById(user);
        operationLogService.log(adminId, "ADMIN_USER_UPDATE", "USER", id, "管理员修改用户信息：" + user.getUsername());
        return ApiResponse.ok(toAdminUserView(user));
    }

    @PostMapping("/users/{id}/status")
    @Transactional(rollbackFor = Exception.class)
    public ApiResponse<Void> updateUserStatus(@RequestHeader(value = "X-User-Id", required = false) Long adminId,
                                              @PathVariable Long id,
                                              @RequestBody SysUser body) {
        requireAdmin(adminId);
        SysUser user = userMapper.selectForUpdate(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setStatus(body.getStatus());
        userMapper.updateById(user);
        operationLogService.log(adminId, "ADMIN_USER_STATUS_CHANGE", "USER", id, "管理员修改用户状态为 " + body.getStatus());
        return ApiResponse.ok();
    }

    @GetMapping("/disputes")
    public ApiResponse<List<Dispute>> disputes(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        return ApiResponse.ok(disputeMapper.selectList(null));
    }

    @GetMapping("/disputes/{id}")
    public ApiResponse<DisputeDetailVO> disputeDetail(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                      @PathVariable Long id) {
        requireAdmin(userId);
        Dispute dispute = disputeMapper.selectById(id);
        if (dispute == null) {
            throw new BusinessException("投诉不存在");
        }
        ErrandOrder order = orderMapper.selectById(dispute.getOrderId());
        SysUser requester = order == null ? null : userMapper.selectById(order.getRequesterId());
        SysUser runner = order == null || order.getRunnerId() == null ? null : userMapper.selectById(order.getRunnerId());
        List<OrderAttachment> attachments = order == null ? List.of() : orderAttachmentMapper.selectList(
                new LambdaQueryWrapper<OrderAttachment>()
                        .eq(OrderAttachment::getOrderId, order.getId())
                        .orderByDesc(OrderAttachment::getCreatedAt)
        );
        return ApiResponse.ok(new DisputeDetailVO(dispute, order, requester, runner, buildSuggestion(order), attachments));
    }

    @PostMapping("/disputes/{id}/resolve")
    @Transactional(rollbackFor = Exception.class)
    public ApiResponse<Void> resolveDispute(@RequestHeader(value = "X-User-Id", required = false) Long adminId,
                                            @PathVariable Long id,
                                            @RequestBody Dispute body) {
        requireAdmin(adminId);
        Dispute dispute = disputeMapper.selectById(id);
        if (dispute == null) {
            return ApiResponse.fail("投诉不存在");
        }
        dispute.setStatus("RESOLVED");
        dispute.setAdminResult(body.getAdminResult());
        disputeMapper.updateById(dispute);

        ErrandOrder order = orderMapper.selectForUpdate(dispute.getOrderId());
        if (order != null && "DISPUTED".equals(order.getStatus())) {
            order.setStatus("DISPUTE_RESOLVED");
            orderMapper.updateById(order);
            applyCreditChange(body, dispute, order);
            notificationService.notifyUser(order.getRequesterId(), "投诉处理完成",
                    "订单《" + order.getTitle() + "》投诉已处理，结果：" + body.getAdminResult(),
                    "DISPUTE", "ORDER", order.getId());
            if (order.getRunnerId() != null) {
                notificationService.notifyUser(order.getRunnerId(), "投诉处理完成",
                        "订单《" + order.getTitle() + "》投诉已处理，结果：" + body.getAdminResult(),
                        "DISPUTE", "ORDER", order.getId());
            }
            operationLogService.log(adminId, "ADMIN_RESOLVE_DISPUTE", "DISPUTE", dispute.getId(), "管理员处理投诉，结果：" + body.getAdminResult());
        }
        return ApiResponse.ok();
    }

    @GetMapping("/announcements")
    public ApiResponse<List<Announcement>> announcements(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        return ApiResponse.ok(announcementMapper.selectList(null));
    }

    @PostMapping("/announcements")
    public ApiResponse<Announcement> createAnnouncement(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                        @RequestBody Announcement announcement) {
        requireAdmin(userId);
        announcementMapper.insert(announcement);
        List<SysUser> targetUsers = userMapper.selectList(
                new LambdaQueryWrapper<SysUser>()
                        .in(SysUser::getRole, List.of("STUDENT", "RUNNER"))
                        .eq(SysUser::getStatus, "ACTIVE")
        );
        for (SysUser user : targetUsers) {
            notificationService.notifyUser(user.getId(),
                    "系统公告：" + announcement.getTitle(),
                    announcement.getContent(),
                    "ANNOUNCEMENT", "ANNOUNCEMENT", announcement.getId());
        }
        return ApiResponse.ok(announcement);
    }

    private String buildSuggestion(ErrandOrder order) {
        if (order == null) return "订单不存在，建议先核对关联数据。";
        if ("DELIVERED".equals(order.getStatus())) return "订单已送达未确认，建议核实送达凭证与双方沟通记录。";
        if ("PICKED_UP".equals(order.getStatus())) return "订单已取件未送达，建议优先核实物品流转与时效。";
        if ("ACCEPTED".equals(order.getStatus())) return "订单已接单未取件，建议核实跑腿员履约进度。";
        if ("DISPUTED".equals(order.getStatus())) return "订单处于投诉中，建议结合投诉原因与轨迹日志综合判断。";
        return "建议结合订单状态与投诉原因进行处理说明。";
    }

    private void applyCreditChange(Dispute body, Dispute dispute, ErrandOrder order) {
        String result = body.getAdminResult() == null ? "" : body.getAdminResult();
        if (containsAny(result, "投诉成功", "投诉成立", "跑腿员责任", "跑腿员有责", "扣跑腿员", "扣信用分") && order.getRunnerId() != null) {
            creditScoreService.changeScore(order.getRunnerId(), order.getId(), -5, "投诉成立：跑腿员责任，" + result);
            return;
        }
        if (containsAny(result, "学生责任", "学生有责", "发布者责任", "扣学生")) {
            creditScoreService.changeScore(order.getRequesterId(), order.getId(), -3, "投诉处理：学生责任，" + result);
            return;
        }
        if (containsAny(result, "恶意投诉", "虚假投诉", "信息不实")) {
            creditScoreService.changeScore(dispute.getInitiatorId(), order.getId(), -8, "恶意投诉或信息不实，" + result);
        }
    }

    private boolean containsAny(String text, String... keywords) {
        if (text == null || text.isBlank()) return false;
        for (String keyword : keywords) {
            if (text.contains(keyword)) return true;
        }
        return false;
    }

    private SysUser toAdminUserView(SysUser item) {
        SysUser copy = new SysUser();
        copy.setId(item.getId());
        copy.setUsername(item.getUsername());
        copy.setNickname(item.getNickname());
        copy.setRole(item.getRole());
        copy.setStatus(item.getStatus());
        copy.setWalletBalance(item.getWalletBalance());
        copy.setFrozenAmount(item.getFrozenAmount());
        copy.setCreditScore(item.getCreditScore());
        copy.setPhone(item.getPhone());
        copy.setStudentNo(item.getStudentNo());
        return copy;
    }

    private void validateUserUpdate(SysUser body) {
        if (body.getRole() != null && !List.of("STUDENT", "RUNNER", "ADMIN").contains(body.getRole())) {
            throw new BusinessException("用户角色不合法");
        }
        if (body.getStatus() != null && !List.of("ACTIVE", "DISABLED").contains(body.getStatus())) {
            throw new BusinessException("用户状态不合法");
        }
        if (body.getWalletBalance() != null && body.getWalletBalance().signum() < 0) {
            throw new BusinessException("钱包余额不能为负数");
        }
        if (body.getFrozenAmount() != null && body.getFrozenAmount().signum() < 0) {
            throw new BusinessException("冻结金额不能为负数");
        }
        if (body.getCreditScore() != null && (body.getCreditScore() < 0 || body.getCreditScore() > 100)) {
            throw new BusinessException("信用分需要在 0 到 100 之间");
        }
    }

    private void requireAdmin(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("缺少当前登录用户标识");
        }
        SysUser current = userMapper.selectById(userId);
        if (current == null || !"ADMIN".equals(current.getRole())) {
            throw new BusinessException("无权限访问管理员接口");
        }
    }
}
