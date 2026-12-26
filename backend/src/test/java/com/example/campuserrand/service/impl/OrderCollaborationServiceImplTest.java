package com.example.campuserrand.service.impl;

import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.OrderAddOnCreateRequest;
import com.example.campuserrand.dto.OrderAddOnHandleRequest;
import com.example.campuserrand.dto.OrderMessageRequest;
import com.example.campuserrand.dto.RunnerLocationRequest;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderAddOnRequest;
import com.example.campuserrand.entity.OrderMessage;
import com.example.campuserrand.entity.RunnerLocation;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderAddOnRequestMapper;
import com.example.campuserrand.mapper.OrderMessageMapper;
import com.example.campuserrand.mapper.PaymentRecordMapper;
import com.example.campuserrand.mapper.RunnerLocationMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.mapper.WalletTransactionMapper;
import com.example.campuserrand.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderCollaborationServiceImplTest {
    @Mock
    private ErrandOrderMapper orderMapper;
    @Mock
    private RunnerLocationMapper runnerLocationMapper;
    @Mock
    private OrderMessageMapper orderMessageMapper;
    @Mock
    private OrderAddOnRequestMapper addOnRequestMapper;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private WalletTransactionMapper walletTransactionMapper;
    @Mock
    private PaymentRecordMapper paymentRecordMapper;
    @Mock
    private NotificationService notificationService;

    private OrderCollaborationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrderCollaborationServiceImpl(
                orderMapper,
                runnerLocationMapper,
                orderMessageMapper,
                addOnRequestMapper,
                userMapper,
                walletTransactionMapper,
                paymentRecordMapper,
                notificationService
        );
    }

    @Test
    void reportRunnerLocation_shouldRejectRunnerNotAssignedToOrder() {
        when(orderMapper.selectById(10L)).thenReturn(order(10L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6)));
        when(userMapper.selectById(3L)).thenReturn(user(3L, "RUNNER", BigDecimal.valueOf(50)));

        RunnerLocationRequest request = new RunnerLocationRequest();
        request.setLatitude(new BigDecimal("31.230416"));
        request.setLongitude(new BigDecimal("121.473701"));

        assertThrows(BusinessException.class, () -> service.reportRunnerLocation(10L, 3L, request));
        verify(runnerLocationMapper, never()).insert(any(RunnerLocation.class));
    }

    @Test
    void sendMessage_shouldUseCurrentUserAndComputedReceiver() {
        when(orderMapper.selectById(11L)).thenReturn(order(11L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6)));
        when(userMapper.selectById(1L)).thenReturn(user(1L, "STUDENT", BigDecimal.valueOf(50)));

        OrderMessageRequest request = new OrderMessageRequest();
        request.setReceiverId(999L);
        request.setContent("我在楼下等你");
        request.setMessageType("TEXT");

        service.sendMessage(11L, 1L, request);

        ArgumentCaptor<OrderMessage> captor = ArgumentCaptor.forClass(OrderMessage.class);
        verify(orderMessageMapper).insert(captor.capture());
        assertEquals(1L, captor.getValue().getSenderId());
        assertEquals(2L, captor.getValue().getReceiverId());
        assertEquals("TEXT", captor.getValue().getMessageType());
        verify(notificationService).notifyUser(eq(2L), eq("订单新消息"), any(), eq("ORDER"), eq("ORDER"), eq(11L));
    }

    @Test
    void handleAddOn_shouldRejectAcceptWhenRequesterBalanceIsInsufficient() {
        when(orderMapper.selectForUpdate(12L)).thenReturn(order(12L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6)));
        when(userMapper.selectById(2L)).thenReturn(user(2L, "RUNNER", BigDecimal.valueOf(20)));
        when(userMapper.selectForUpdate(1L)).thenReturn(user(1L, "STUDENT", BigDecimal.valueOf(1)));
        when(addOnRequestMapper.selectById(30L)).thenReturn(addOn(30L, 12L, 1L, 2L, BigDecimal.valueOf(3), "PENDING"));

        OrderAddOnHandleRequest request = new OrderAddOnHandleRequest();
        request.setAction("ACCEPTED");

        assertThrows(BusinessException.class, () -> service.handleAddOn(12L, 30L, 2L, request));
        verify(orderMapper, never()).updateById(any(ErrandOrder.class));
        verify(walletTransactionMapper, never()).insert(any());
    }

    @Test
    void handleAddOn_shouldFreezeExtraFeeAndIncreaseOrderFeeWhenAccepted() {
        ErrandOrder order = order(13L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6));
        SysUser requester = user(1L, "STUDENT", BigDecimal.valueOf(20));
        requester.setFrozenAmount(BigDecimal.valueOf(6));
        when(orderMapper.selectForUpdate(13L)).thenReturn(order);
        when(userMapper.selectById(2L)).thenReturn(user(2L, "RUNNER", BigDecimal.valueOf(20)));
        when(userMapper.selectForUpdate(1L)).thenReturn(requester);
        when(addOnRequestMapper.selectById(31L)).thenReturn(addOn(31L, 13L, 1L, 2L, BigDecimal.valueOf(3), "PENDING"));

        OrderAddOnHandleRequest request = new OrderAddOnHandleRequest();
        request.setAction("ACCEPTED");

        service.handleAddOn(13L, 31L, 2L, request);

        assertEquals(new BigDecimal("17"), requester.getWalletBalance());
        assertEquals(new BigDecimal("9"), requester.getFrozenAmount());
        assertEquals(new BigDecimal("9"), order.getFee());
        verify(orderMapper).updateById(order);
        verify(walletTransactionMapper).insert(any());
        verify(paymentRecordMapper).insert(any());
    }

    @Test
    void createAddOn_shouldRejectSpecifiedRouteWithoutSharedEndpoint() {
        when(orderMapper.selectForUpdate(14L)).thenReturn(order(14L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6)));
        when(userMapper.selectById(1L)).thenReturn(user(1L, "STUDENT", BigDecimal.valueOf(20)));
        when(addOnRequestMapper.selectCount(any())).thenReturn(0L);

        OrderAddOnCreateRequest request = new OrderAddOnCreateRequest();
        request.setTitle("add drink");
        request.setContent("bring one milk tea");
        request.setPickupAddress("New pickup");
        request.setDeliveryAddress("New delivery");
        request.setExtraFee(BigDecimal.valueOf(99));

        assertThrows(BusinessException.class, () -> service.createAddOn(14L, 1L, request));
        verify(addOnRequestMapper, never()).insert(any(OrderAddOnRequest.class));
    }

    @Test
    void createAddOn_shouldIgnoreClientFeeAndUseSystemFee() {
        when(orderMapper.selectForUpdate(15L)).thenReturn(order(15L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6)));
        when(userMapper.selectById(1L)).thenReturn(user(1L, "STUDENT", BigDecimal.valueOf(20)));
        when(addOnRequestMapper.selectCount(any())).thenReturn(0L);

        OrderAddOnCreateRequest request = new OrderAddOnCreateRequest();
        request.setTitle("add drink");
        request.setContent("one milk tea");
        request.setPickupAddress("Main canteen");
        request.setPickupLatitude(new BigDecimal("28.7451"));
        request.setPickupLongitude(new BigDecimal("115.8612"));
        request.setDeliveryAddress("Building 8");
        request.setDeliveryLatitude(new BigDecimal("28.7437"));
        request.setDeliveryLongitude(new BigDecimal("115.8621"));
        request.setExtraFee(BigDecimal.valueOf(99));

        service.createAddOn(15L, 1L, request);

        ArgumentCaptor<OrderAddOnRequest> captor = ArgumentCaptor.forClass(OrderAddOnRequest.class);
        verify(addOnRequestMapper).insert(captor.capture());
        assertEquals(new BigDecimal("3.0"), captor.getValue().getExtraFee());
    }

    @Test
    void createAddOn_shouldRejectSpecifiedRouteWithoutCoordinates() {
        when(orderMapper.selectForUpdate(17L)).thenReturn(order(17L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6)));
        when(userMapper.selectById(1L)).thenReturn(user(1L, "STUDENT", BigDecimal.valueOf(20)));
        when(addOnRequestMapper.selectCount(any())).thenReturn(0L);

        OrderAddOnCreateRequest request = new OrderAddOnCreateRequest();
        request.setTitle("add drink");
        request.setContent("one milk tea");
        request.setPickupAddress("Main canteen");
        request.setDeliveryAddress("Building 8");

        assertThrows(BusinessException.class, () -> service.createAddOn(17L, 1L, request));
        verify(addOnRequestMapper, never()).insert(any(OrderAddOnRequest.class));
    }

    @Test
    void createAddOn_shouldAllowFlexibleRouteWithoutSpecifiedEndpoint() {
        when(orderMapper.selectForUpdate(16L)).thenReturn(order(16L, "ACCEPTED", 1L, 2L, BigDecimal.valueOf(6)));
        when(userMapper.selectById(1L)).thenReturn(user(1L, "STUDENT", BigDecimal.valueOf(20)));
        when(addOnRequestMapper.selectCount(any())).thenReturn(0L);

        OrderAddOnCreateRequest request = new OrderAddOnCreateRequest();
        request.setTitle("anything nearby");
        request.setContent("buy a bottle of water if convenient");
        request.setFlexibleRoute(true);
        request.setExtraFee(BigDecimal.ZERO);

        service.createAddOn(16L, 1L, request);

        ArgumentCaptor<OrderAddOnRequest> captor = ArgumentCaptor.forClass(OrderAddOnRequest.class);
        verify(addOnRequestMapper).insert(captor.capture());
        assertEquals("Runner can arrange along the way", captor.getValue().getPickupAddress());
        assertEquals(new BigDecimal("1.0"), captor.getValue().getExtraFee());
    }

    private ErrandOrder order(Long id, String status, Long requesterId, Long runnerId, BigDecimal fee) {
        ErrandOrder order = new ErrandOrder();
        order.setId(id);
        order.setStatus(status);
        order.setRequesterId(requesterId);
        order.setRunnerId(runnerId);
        order.setTitle("test order");
        order.setPickupAddress("Main canteen");
        order.setPickupLatitude(new BigDecimal("28.7451"));
        order.setPickupLongitude(new BigDecimal("115.8612"));
        order.setDeliveryAddress("Building 1");
        order.setDeliveryLatitude(new BigDecimal("28.7446"));
        order.setDeliveryLongitude(new BigDecimal("115.8622"));
        order.setFee(fee);
        order.setTags("");
        return order;
    }

    private SysUser user(Long id, String role, BigDecimal balance) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setRole(role);
        user.setWalletBalance(balance);
        user.setFrozenAmount(BigDecimal.ZERO);
        return user;
    }

    private OrderAddOnRequest addOn(Long id, Long orderId, Long requesterId, Long runnerId, BigDecimal extraFee, String status) {
        OrderAddOnRequest request = new OrderAddOnRequest();
        request.setId(id);
        request.setOrderId(orderId);
        request.setRequesterId(requesterId);
        request.setRunnerId(runnerId);
        request.setTitle("加带一杯奶茶");
        request.setContent("同一食堂窗口");
        request.setPickupAddress("第一食堂");
        request.setDeliveryAddress("东区宿舍");
        request.setExtraFee(extraFee);
        request.setStatus(status);
        return request;
    }
}
