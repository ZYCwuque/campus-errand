package com.example.campuserrand.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campuserrand.entity.Notification;

/**
 * 站内消息服务。
 *
 * 订单状态变化、投诉处理、钱包结算、信用分变化等业务事件都会通过这里生成用户通知。
 */
public interface NotificationService {
    IPage<Notification> pageByUser(Long userId, Integer page, Integer size);

    long unreadCount(Long userId);

    void markRead(Long userId, Long notificationId);

    void markAllRead(Long userId);

    void notifyUser(Long userId, String title, String content, String type, String relatedType, Long relatedId);

    void notifyAdmins(String title, String content, String type, String relatedType, Long relatedId);
}
