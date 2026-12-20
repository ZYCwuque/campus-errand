package com.example.campuserrand.service.impl;

import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderAttachment;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderAttachmentMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.NotificationService;
import com.example.campuserrand.service.OperationLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.StringUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderAttachmentServiceImplTest {

    @Mock
    private OrderAttachmentMapper attachmentMapper;
    @Mock
    private ErrandOrderMapper orderMapper;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private OperationLogService operationLogService;
    @Mock
    private NotificationService notificationService;

    private OrderAttachmentServiceImpl service;

    @TempDir
    private Path uploadDir;

    @BeforeEach
    void setUp() {
        service = new OrderAttachmentServiceImpl(
                attachmentMapper,
                orderMapper,
                userMapper,
                operationLogService,
                notificationService
        );
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());
    }

    @Test
    void upload_shouldInsertAttachmentWithNonNullFileUrlBeforeFinalUrlUpdate() {
        when(orderMapper.selectById(10L)).thenReturn(order());
        when(userMapper.selectById(1L)).thenReturn(student());
        doAnswer(invocation -> {
            OrderAttachment attachment = invocation.getArgument(0);
            assertNotNull(attachment.getFileUrl(), "fileUrl must be set before insert because database column is NOT NULL");
            assertEquals(true, StringUtils.hasText(attachment.getFileUrl()),
                    "fileUrl placeholder must be non-blank, otherwise MyBatis-Plus may skip the column during insert");
            attachment.setId(99L);
            return 1;
        }).when(attachmentMapper).insert(any(OrderAttachment.class));

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "proof.jpg",
                "image/jpeg",
                new byte[]{1, 2, 3}
        );

        OrderAttachment result = service.upload(10L, 1L, "PUBLISH_PROOF", file);

        verify(attachmentMapper).insert(any(OrderAttachment.class));
        assertEquals("/api/orders/10/attachments/99/content", result.getFileUrl());
        verify(attachmentMapper).updateById(any(OrderAttachment.class));
    }

    @Test
    void listByOrder_shouldAllowRunnerToViewPendingOrderPublishProof() {
        when(orderMapper.selectById(10L)).thenReturn(order());
        when(userMapper.selectById(2L)).thenReturn(runner());
        when(attachmentMapper.selectList(any())).thenReturn(List.of(publishProof(), pickupProof()));

        List<OrderAttachment> result = service.listByOrder(10L, 2L);

        assertEquals(1, result.size());
        assertEquals("PUBLISH_PROOF", result.get(0).getType());
    }

    @Test
    void loadAttachmentContent_shouldAllowRunnerToReadPendingOrderPublishProof() throws Exception {
        when(orderMapper.selectById(10L)).thenReturn(order());
        when(userMapper.selectById(2L)).thenReturn(runner());
        when(attachmentMapper.selectById(99L)).thenReturn(publishProof());
        Path orderDir = uploadDir.resolve("10");
        Files.createDirectories(orderDir);
        Files.write(orderDir.resolve("99.jpg"), new byte[]{1, 2, 3});

        var resource = service.loadAttachmentContent(10L, 99L, 2L);

        assertEquals(true, resource.exists());
    }

    private ErrandOrder order() {
        ErrandOrder order = new ErrandOrder();
        order.setId(10L);
        order.setRequesterId(1L);
        order.setTitle("测试订单");
        order.setStatus("PENDING");
        order.setType("HELP");
        order.setFee(BigDecimal.valueOf(3));
        return order;
    }

    private SysUser student() {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setRole("STUDENT");
        return user;
    }

    private SysUser runner() {
        SysUser user = new SysUser();
        user.setId(2L);
        user.setRole("RUNNER");
        return user;
    }

    private OrderAttachment publishProof() {
        OrderAttachment attachment = new OrderAttachment();
        attachment.setId(99L);
        attachment.setOrderId(10L);
        attachment.setUserId(1L);
        attachment.setType("PUBLISH_PROOF");
        attachment.setFileName("proof.jpg");
        attachment.setFileUrl("/api/orders/10/attachments/99/content");
        attachment.setContentType("image/jpeg");
        return attachment;
    }

    private OrderAttachment pickupProof() {
        OrderAttachment attachment = new OrderAttachment();
        attachment.setId(100L);
        attachment.setOrderId(10L);
        attachment.setUserId(1L);
        attachment.setType("PICKUP_PROOF");
        attachment.setFileName("pickup.jpg");
        attachment.setFileUrl("/api/orders/10/attachments/100/content");
        attachment.setContentType("image/jpeg");
        return attachment;
    }
}
