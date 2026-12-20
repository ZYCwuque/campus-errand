package com.example.campuserrand.vo;

import com.example.campuserrand.entity.OrderMessage;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OrderMessageVO {
    private Long id;
    private Long orderId;
    private Long senderId;
    private Long receiverId;
    private String content;
    private String messageType;
    private Integer isRead;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;

    public static OrderMessageVO from(OrderMessage message) {
        OrderMessageVO vo = new OrderMessageVO();
        vo.setId(message.getId());
        vo.setOrderId(message.getOrderId());
        vo.setSenderId(message.getSenderId());
        vo.setReceiverId(message.getReceiverId());
        vo.setContent(message.getContent());
        vo.setMessageType(message.getMessageType());
        vo.setIsRead(message.getIsRead());
        vo.setReadAt(message.getReadAt());
        vo.setCreatedAt(message.getCreatedAt());
        return vo;
    }
}
