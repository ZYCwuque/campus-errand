package com.example.campuserrand.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.entity.Notification;
import com.example.campuserrand.security.CurrentUserContext;
import com.example.campuserrand.service.NotificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 站内消息控制器。
 *
 * 系统不做复杂即时聊天，而是通过 HTTP 分页查询、未读数、标记已读来完成轻量通知。
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<IPage<Notification>> page(@RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(notificationService.pageByUser(CurrentUserContext.requireCurrentUserId(), page, size));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount() {
        long count = notificationService.unreadCount(CurrentUserContext.requireCurrentUserId());
        return ApiResponse.ok(Map.of("count", count));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(CurrentUserContext.requireCurrentUserId(), id);
        return ApiResponse.ok();
    }

    @PostMapping("/read-all")
    public ApiResponse<Void> readAll() {
        notificationService.markAllRead(CurrentUserContext.requireCurrentUserId());
        return ApiResponse.ok();
    }

    /**
     * 用户发送联系客服消息，通知所有管理员。
     */
    @PostMapping("/contact")
    public ApiResponse<Void> contactAdmin(@RequestBody Map<String, String> body) {
        Long userId = CurrentUserContext.requireCurrentUserId();
        String msgType = body.getOrDefault("type", "其他");
        String content = body.getOrDefault("content", "");
        String title = "客服消息 - " + msgType;
        String fullContent = "用户ID:" + userId + " 发送了客服消息：" + content;
        notificationService.notifyAdmins(title, fullContent, "CONTACT", "USER", userId);
        return ApiResponse.ok();
    }
}
