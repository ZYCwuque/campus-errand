package com.example.campuserrand.service;

import com.example.campuserrand.entity.OrderAttachment;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 订单附件服务。
 *
 * 负责图片凭证上传、按订单查询和鉴权读取，避免直接暴露本地上传目录。
 */
public interface OrderAttachmentService {
    OrderAttachment upload(Long orderId, Long currentUserId, String type, MultipartFile file);

    List<OrderAttachment> listByOrder(Long orderId, Long currentUserId);

    Resource loadAttachmentContent(Long orderId, Long attachmentId, Long currentUserId);
}
