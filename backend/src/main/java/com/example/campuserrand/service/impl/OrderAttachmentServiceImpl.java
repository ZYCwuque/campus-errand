package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderAttachment;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderAttachmentMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.NotificationService;
import com.example.campuserrand.service.OperationLogService;
import com.example.campuserrand.service.OrderAttachmentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 订单附件服务。
 *
 * 用于发布凭证、取件照片、送达照片和投诉证据上传。
 * 这里同时负责文件类型/大小校验、订单关系权限校验、本地文件保存和受控读取。
 */
@Service
public class OrderAttachmentServiceImpl implements OrderAttachmentService {
    private static final String FILE_URL_PLACEHOLDER = "PENDING_UPLOAD";
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp"
    );
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final long MAX_SIZE = 5L * 1024 * 1024;

    @Value("${campus-errand.attachment.upload-dir:uploads/order-attachments}")
    private String uploadDir;

    private final OrderAttachmentMapper attachmentMapper;
    private final ErrandOrderMapper orderMapper;
    private final SysUserMapper userMapper;
    private final OperationLogService operationLogService;
    private final NotificationService notificationService;

    public OrderAttachmentServiceImpl(OrderAttachmentMapper attachmentMapper,
                                      ErrandOrderMapper orderMapper,
                                      SysUserMapper userMapper,
                                      OperationLogService operationLogService,
                                      NotificationService notificationService) {
        this.attachmentMapper = attachmentMapper;
        this.orderMapper = orderMapper;
        this.userMapper = userMapper;
        this.operationLogService = operationLogService;
        this.notificationService = notificationService;
    }

    @Override
    /**
     * 上传订单图片凭证。
     *
     * 最终访问地址依赖数据库生成的附件 id，因此先插入一条带非空占位 fileUrl 的记录，
     * 拿到 id 后保存文件，再把 fileUrl 更新成受控读取接口地址。
     */
    public OrderAttachment upload(Long orderId, Long currentUserId, String type, MultipartFile file) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        ensureOrderRelatedOrAdmin(order, user);
        validateType(type);
        validateFile(file);
        try {
            String extension = safeExtension(file.getOriginalFilename());
            OrderAttachment attachment = new OrderAttachment();
            attachment.setOrderId(orderId);
            attachment.setUserId(currentUserId);
            attachment.setType(type);
            attachment.setFileName(file.getOriginalFilename());
            attachment.setFileSize(file.getSize());
            attachment.setContentType(file.getContentType());
            attachment.setCreatedAt(LocalDateTime.now());
            // The final URL depends on the generated attachment id, but the DB column is NOT NULL.
            // Use a non-blank placeholder so MyBatis-Plus does not skip the column during insert.
            attachment.setFileUrl(FILE_URL_PLACEHOLDER);
            attachmentMapper.insert(attachment);

            Path orderDir = Paths.get(uploadDir, String.valueOf(orderId)).toAbsolutePath().normalize();
            Files.createDirectories(orderDir);
            String storedName = attachment.getId() + extension;
            Path target = orderDir.resolve(storedName);
            file.transferTo(target);

            attachment.setFileUrl("/api/orders/" + orderId + "/attachments/" + attachment.getId() + "/content");
            attachmentMapper.updateById(attachment);

            operationLogService.log(currentUserId, "UPLOAD_ORDER_ATTACHMENT", "ORDER", orderId, "上传图片凭证：" + type);
            if ("DISPUTE_PROOF".equals(type)) {
                notificationService.notifyAdmins(
                        "新投诉凭证上传",
                        "订单《" + order.getTitle() + "》上传了新的投诉凭证，请及时查看。",
                        "DISPUTE",
                        "ORDER",
                        orderId
                );
            }
            return attachment;
        } catch (IOException ex) {
            throw new BusinessException("图片上传失败，请稍后重试");
        }
    }

    @Override
    /**
     * 查询订单附件列表。只有订单相关方或管理员可以查看。
     */
    public List<OrderAttachment> listByOrder(Long orderId, Long currentUserId) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        List<OrderAttachment> attachments = attachmentMapper.selectList(new LambdaQueryWrapper<OrderAttachment>()
                .eq(OrderAttachment::getOrderId, orderId)
                .orderByDesc(OrderAttachment::getCreatedAt));
        if (isOrderRelatedOrAdmin(order, user)) {
            return attachments;
        }
        if (canRunnerViewPendingPublishProof(order, user)) {
            return attachments.stream()
                    .filter(attachment -> "PUBLISH_PROOF".equals(attachment.getType()))
                    .toList();
        }
        throw new BusinessException("无权访问该订单附件");
    }

    @Override
    /**
     * 读取附件文件内容。通过后端接口返回文件，避免直接暴露本地上传目录。
     */
    public Resource loadAttachmentContent(Long orderId, Long attachmentId, Long currentUserId) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        OrderAttachment attachment = attachmentMapper.selectById(attachmentId);
        if (attachment == null || !orderId.equals(attachment.getOrderId())) {
            throw new BusinessException("附件不存在");
        }
        ensureCanViewAttachment(order, user, attachment);
        String extension = safeExtension(attachment.getFileName());
        Path orderDir = Paths.get(uploadDir, String.valueOf(orderId)).toAbsolutePath().normalize();
        File target = orderDir.resolve(attachment.getId() + extension).toFile();
        if (!target.exists() || !target.isFile()) throw new BusinessException("附件文件不存在");
        return new FileSystemResource(target);
    }

    private void validateType(String type) {
        Set<String> allowed = Set.of("PUBLISH_PROOF", "PICKUP_PROOF", "DELIVERY_PROOF", "DISPUTE_PROOF");
        if (!allowed.contains(type)) {
            throw new BusinessException("附件类型不支持");
        }
    }

    /**
     * 文件安全校验：限制图片 MIME、扩展名和大小，阻止上传脚本或可执行文件。
     */
    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传图片文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("图片大小不能超过 5MB");
        }
        String contentType = file.getContentType();
        if (!StringUtils.hasText(contentType) || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new BusinessException("仅支持 jpg/jpeg/png/webp 图片");
        }
        String extension = safeExtension(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension.toLowerCase())) {
            throw new BusinessException("文件后缀不支持");
        }
    }

    private String safeExtension(String fileName) {
        if (!StringUtils.hasText(fileName) || !fileName.contains(".")) return ".bin";
        return fileName.substring(fileName.lastIndexOf(".")).toLowerCase();
    }

    private ErrandOrder requireOrder(Long orderId) {
        ErrandOrder order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException("订单不存在");
        return order;
    }

    private SysUser requireUser(Long userId) {
        if (userId == null) throw new BusinessException("缺少当前用户");
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException("用户不存在");
        return user;
    }

    private void ensureOrderRelatedOrAdmin(ErrandOrder order, SysUser user) {
        if (!isOrderRelatedOrAdmin(order, user)) {
            throw new BusinessException("无权访问该订单附件");
        }
    }

    private void ensureCanViewAttachment(ErrandOrder order, SysUser user, OrderAttachment attachment) {
        if (isOrderRelatedOrAdmin(order, user)) {
            return;
        }
        if (canRunnerViewPendingPublishProof(order, user) && "PUBLISH_PROOF".equals(attachment.getType())) {
            return;
        }
        throw new BusinessException("无权访问该订单附件");
    }

    private boolean isOrderRelatedOrAdmin(ErrandOrder order, SysUser user) {
        boolean isAdmin = "ADMIN".equals(user.getRole());
        boolean isRequester = user.getId().equals(order.getRequesterId());
        boolean isRunner = order.getRunnerId() != null && user.getId().equals(order.getRunnerId());
        return isAdmin || isRequester || isRunner;
    }

    private boolean canRunnerViewPendingPublishProof(ErrandOrder order, SysUser user) {
        return "RUNNER".equals(user.getRole()) && "PENDING".equals(order.getStatus());
    }
}
