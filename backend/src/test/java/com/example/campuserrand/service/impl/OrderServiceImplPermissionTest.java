package com.example.campuserrand.service.impl;

import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.DisputeRequest;
import com.example.campuserrand.dto.OrderActionRequest;
import com.example.campuserrand.dto.OrderCreateRequest;
import com.example.campuserrand.dto.RatingRequest;
import com.example.campuserrand.dto.RewardSuggestionRequest;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.Rating;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.CampusLocationMapper;
import com.example.campuserrand.mapper.DisputeMapper;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderCancelRecordMapper;
import com.example.campuserrand.mapper.OrderStatusLogMapper;
import com.example.campuserrand.mapper.PaymentRecordMapper;
import com.example.campuserrand.mapper.RatingMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.mapper.WalletTransactionMapper;
import com.example.campuserrand.service.CreditScoreService;
import com.example.campuserrand.service.NotificationService;
import com.example.campuserrand.service.OperationLogService;
import com.example.campuserrand.service.RunnerEligibilityService;
import com.example.campuserrand.vo.RewardSuggestionVO;
import com.example.campuserrand.vo.RunnerEligibilityVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplPermissionTest {

    @Mock
    private ErrandOrderMapper orderMapper;
    @Mock
    private OrderStatusLogMapper statusLogMapper;
    @Mock
    private CampusLocationMapper campusLocationMapper;
    @Mock
    private OrderCancelRecordMapper orderCancelRecordMapper;
    @Mock
    private PaymentRecordMapper paymentRecordMapper;
    @Mock
    private RatingMapper ratingMapper;
    @Mock
    private DisputeMapper disputeMapper;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private WalletTransactionMapper walletTransactionMapper;
    @Mock
    private CreditScoreService creditScoreService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private RunnerEligibilityService runnerEligibilityService;
    @Mock
    private OperationLogService operationLogService;

    private OrderServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrderServiceImpl(
                orderMapper,
                statusLogMapper,
                campusLocationMapper,
                orderCancelRecordMapper,
                paymentRecordMapper,
                ratingMapper,
                disputeMapper,
                userMapper,
                walletTransactionMapper,
                creditScoreService,
                notificationService,
                runnerEligibilityService,
                operationLogService
        );
    }

    @Test
    void createOrder_shouldRejectNonStudent() {
        OrderCreateRequest request = new OrderCreateRequest();
        request.setRequesterId(2L);
        request.setFee(BigDecimal.valueOf(3));
        request.setType("EXPRESS");
        request.setTitle("t");
        request.setPickupAddress("a");
        request.setDeliveryAddress("b");
        request.setEstimatedMinutes(20);

        when(userMapper.selectForUpdate(2L)).thenReturn(user(2L, "RUNNER"));

        assertThrows(BusinessException.class, () -> service.createOrder(request));
    }

    @Test
    void createOrder_shouldAcceptSubmittedSystemPriceBelowOldMinimumFee() {
        OrderCreateRequest request = new OrderCreateRequest();
        request.setRequesterId(1L);
        request.setType("SEND");
        request.setTitle("送文件");
        request.setPickupAddress("图书馆");
        request.setDeliveryAddress("第四食堂");
        request.setPickupLatitude(new BigDecimal("28.746500"));
        request.setPickupLongitude(new BigDecimal("115.860200"));
        request.setDeliveryLatitude(new BigDecimal("28.738856"));
        request.setDeliveryLongitude(new BigDecimal("115.873258"));
        request.setEstimatedMinutes(12);
        request.setFee(new BigDecimal("4.0"));
        request.setSuggestedReward(new BigDecimal("4.0"));

        when(userMapper.selectForUpdate(1L)).thenReturn(user(1L, "STUDENT"));

        service.createOrder(request);

        ArgumentCaptor<ErrandOrder> captor = ArgumentCaptor.forClass(ErrandOrder.class);
        verify(orderMapper).insert(captor.capture());
        assertEquals(0, new BigDecimal("4.0").compareTo(captor.getValue().getFee()));
        assertEquals(0, new BigDecimal("4.0").compareTo(captor.getValue().getSuggestedReward()));
    }

    @Test
    void createOrder_shouldNotSetDeadlineBeforeAccepted() {
        OrderCreateRequest request = new OrderCreateRequest();
        request.setRequesterId(1L);
        request.setType("SEND");
        request.setTitle("test");
        request.setPickupAddress("pickup");
        request.setDeliveryAddress("delivery");
        request.setEstimatedMinutes(30);
        request.setFee(BigDecimal.valueOf(20));

        when(userMapper.selectForUpdate(1L)).thenReturn(user(1L, "STUDENT"));

        service.createOrder(request);

        ArgumentCaptor<ErrandOrder> captor = ArgumentCaptor.forClass(ErrandOrder.class);
        verify(orderMapper).insert(captor.capture());
        assertNull(captor.getValue().getDeadline());
    }

    @Test
    void createOrder_shouldUseSubmittedSystemPriceInsteadOfBackendRecalculation() {
        OrderCreateRequest request = new OrderCreateRequest();
        request.setRequesterId(1L);
        request.setType("SEND");
        request.setTitle("test");
        request.setPickupAddress("pickup");
        request.setDeliveryAddress("delivery");
        request.setEstimatedMinutes(30);
        request.setFee(new BigDecimal("3.5"));
        request.setSuggestedReward(new BigDecimal("3.5"));

        when(userMapper.selectForUpdate(1L)).thenReturn(user(1L, "STUDENT"));

        service.createOrder(request);

        ArgumentCaptor<ErrandOrder> captor = ArgumentCaptor.forClass(ErrandOrder.class);
        verify(orderMapper).insert(captor.capture());
        assertEquals(0, new BigDecimal("3.5").compareTo(captor.getValue().getFee()));
        assertEquals(0, new BigDecimal("3.5").compareTo(captor.getValue().getSuggestedReward()));
    }

    @Test
    void createOrder_shouldRejectInvalidSubmittedSystemPrice() {
        OrderCreateRequest request = new OrderCreateRequest();
        request.setRequesterId(1L);
        request.setType("SEND");
        request.setTitle("test");
        request.setPickupAddress("pickup");
        request.setDeliveryAddress("delivery");
        request.setEstimatedMinutes(30);
        request.setFee(BigDecimal.ZERO);

        assertThrows(BusinessException.class, () -> service.createOrder(request));
        verify(orderMapper, never()).insert(any());
    }

    @Test
    void suggestReward_shouldUseRouteDistanceAndDuration() {
        RewardSuggestionRequest request = new RewardSuggestionRequest();
        request.setTaskType("SEND");
        request.setDistanceMeters(2600);
        request.setDurationSeconds(630);

        RewardSuggestionVO suggestion = service.suggestReward(request);

        assertEquals(0, BigDecimal.valueOf(3).compareTo(suggestion.getSuggestedReward()));
        org.junit.jupiter.api.Assertions.assertTrue(suggestion.getDetailItems().stream().anyMatch(item -> item.contains("2.6公里")));
    }

    @Test
    void suggestReward_shouldOnlyApplyExpressBaseReward() {
        RewardSuggestionRequest fetch = new RewardSuggestionRequest();
        fetch.setTaskType("FETCH");
        RewardSuggestionRequest send = new RewardSuggestionRequest();
        send.setTaskType("SEND");
        RewardSuggestionRequest express = new RewardSuggestionRequest();
        express.setTaskType("EXPRESS");

        RewardSuggestionVO fetchSuggestion = service.suggestReward(fetch);
        RewardSuggestionVO sendSuggestion = service.suggestReward(send);
        RewardSuggestionVO expressSuggestion = service.suggestReward(express);

        assertEquals(0, BigDecimal.ZERO.compareTo(fetchSuggestion.getBaseReward()));
        assertEquals(0, new BigDecimal("0.5").compareTo(fetchSuggestion.getSuggestedReward()));
        assertEquals(0, BigDecimal.ZERO.compareTo(sendSuggestion.getBaseReward()));
        assertEquals(0, new BigDecimal("0.5").compareTo(sendSuggestion.getSuggestedReward()));
        assertEquals(0, BigDecimal.valueOf(5).compareTo(expressSuggestion.getBaseReward()));
        assertEquals(0, BigDecimal.valueOf(5).compareTo(expressSuggestion.getSuggestedReward()));
    }

    @Test
    void acceptOrder_shouldRejectNonRunner() {
        when(orderMapper.selectById(10L)).thenReturn(order(10L, "PENDING", 1L, null));
        when(userMapper.selectForUpdate(3L)).thenReturn(user(3L, "STUDENT"));

        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(3L);

        assertThrows(BusinessException.class, () -> service.acceptOrder(10L, request));
        verify(runnerEligibilityService, never()).checkEligibilityForOrder(anyLong(), any(), any(), any());
    }

    @Test
    void acceptOrder_shouldNotifyRequesterButNotRunnerSelf() {
        when(orderMapper.selectById(10L)).thenReturn(order(10L, "PENDING", 1L, null));
        when(userMapper.selectForUpdate(2L)).thenReturn(user(2L, "RUNNER"));
        when(runnerEligibilityService.checkEligibilityForOrder(eq(2L), any(), any(), any()))
                .thenReturn(new RunnerEligibilityVO(true, "可接单", 0, 100, "AVAILABLE"));

        when(orderMapper.transition(any(), eq("PENDING"), eq(null))).thenReturn(1);
        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(2L);
        request.setRunnerLatitude(new BigDecimal("28.746000"));
        request.setRunnerLongitude(new BigDecimal("115.860000"));

        service.acceptOrder(10L, request);

        verify(notificationService).notifyUser(eq(1L), any(), any(), eq("ORDER"), eq("ORDER"), eq(10L));
        verify(notificationService, never()).notifyUser(eq(2L), any(), any(), any(), any(), any());
    }

    @Test
    void acceptOrder_shouldSetDeadlineFromAcceptTimePlusEstimatedMinutes() {
        ErrandOrder order = order(10L, "PENDING", 1L, null);
        order.setEstimatedMinutes(25);
        when(orderMapper.selectById(10L)).thenReturn(order);
        when(userMapper.selectForUpdate(2L)).thenReturn(user(2L, "RUNNER"));
        when(runnerEligibilityService.checkEligibilityForOrder(eq(2L), any(), eq(new BigDecimal("28.746000")), eq(new BigDecimal("115.860000"))))
                .thenReturn(new RunnerEligibilityVO(true, "", 0, 100, "AVAILABLE"));
        when(orderMapper.selectList(any())).thenReturn(List.of());

        when(orderMapper.transition(any(), eq("PENDING"), eq(null))).thenReturn(1);
        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(2L);
        request.setRunnerLatitude(new BigDecimal("28.746000"));
        request.setRunnerLongitude(new BigDecimal("115.860000"));

        LocalDateTime before = LocalDateTime.now();
        service.acceptOrder(10L, request);
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<ErrandOrder> captor = ArgumentCaptor.forClass(ErrandOrder.class);
        verify(orderMapper).transition(captor.capture(), eq("PENDING"), eq(null));
        LocalDateTime deadline = captor.getValue().getDeadline();
        assertNotNull(deadline);
        assertTrue(!deadline.isBefore(before.plusMinutes(25)));
        assertTrue(!deadline.isAfter(after.plusMinutes(25)));
    }

    @Test
    void handleTimeoutOrder_shouldIgnorePendingOrdersUntilRequesterCancels() {
        ErrandOrder order = order(15L, "PENDING", 1L, null);
        order.setEstimatedMinutes(5);
        order.setLastStatusTime(LocalDateTime.now().minusHours(2));
        order.setCreateTime(LocalDateTime.now().minusHours(2));
        order.setIsTimeout(0);
        when(orderMapper.selectById(15L)).thenReturn(order);

        service.handleTimeoutOrder(15L);

        verify(orderMapper, never()).updateById(any());
        verify(orderMapper, never()).transition(any(), any(), any());
        verify(orderMapper, never()).markTimeout(any());
        verify(operationLogService, never()).logSystem(eq("SYSTEM_TIMEOUT_CANCEL_ORDER"), any(), any(), any());
        assertEquals("PENDING", order.getStatus());
        assertEquals(0, order.getIsTimeout());
    }

    @Test
    void acceptOrder_shouldRejectSecondOrderWhenPickupIsFarAway() {
        ErrandOrder candidate = order(10L, "PENDING", 1L, null);
        candidate.setPickupLatitude(new BigDecimal("39.904200"));
        candidate.setPickupLongitude(new BigDecimal("116.407400"));
        ErrandOrder ongoing = order(9L, "ACCEPTED", 4L, 2L);
        ongoing.setPickupLatitude(new BigDecimal("28.682000"));
        ongoing.setPickupLongitude(new BigDecimal("115.858000"));

        when(orderMapper.selectById(10L)).thenReturn(candidate);
        when(userMapper.selectForUpdate(2L)).thenReturn(user(2L, "RUNNER"));
        when(runnerEligibilityService.checkEligibilityForOrder(eq(2L), any(), any(), any()))
                .thenReturn(new RunnerEligibilityVO(true, "", 1, 100, "AVAILABLE"));
        when(orderMapper.selectList(any())).thenReturn(List.of(ongoing));

        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(2L);
        request.setRunnerLatitude(new BigDecimal("28.746000"));
        request.setRunnerLongitude(new BigDecimal("115.860000"));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.acceptOrder(10L, request));
        org.junit.jupiter.api.Assertions.assertTrue(ex.getMessage().contains("1 公里内"));
        verify(orderMapper, never()).updateById(any());
        verify(orderMapper, never()).transition(any(), any(), any());
        verify(orderMapper, never()).markTimeout(any());
    }

    @Test
    void pickup_shouldRejectRunnerNotAssignedToOrder() {
        when(orderMapper.selectById(11L)).thenReturn(order(11L, "ACCEPTED", 1L, 2L));
        when(userMapper.selectById(3L)).thenReturn(user(3L, "RUNNER"));

        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(3L);

        assertThrows(BusinessException.class, () -> service.changeStatus(11L, "PICKED_UP", request));
    }

    @Test
    void complete_shouldRejectNonRequester() {
        when(orderMapper.selectById(12L)).thenReturn(order(12L, "DELIVERED", 1L, 2L));
        when(userMapper.selectById(2L)).thenReturn(user(2L, "RUNNER"));

        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(2L);

        assertThrows(BusinessException.class, () -> service.changeStatus(12L, "COMPLETED", request));
    }

    @Test
    void complete_shouldNotifyRunnerButNotRequesterSelf() {
        when(orderMapper.selectById(12L)).thenReturn(order(12L, "DELIVERED", 1L, 2L));
        when(userMapper.selectById(1L)).thenReturn(user(1L, "STUDENT"));
        SysUser requester = user(1L, "STUDENT");
        requester.setFrozenAmount(BigDecimal.valueOf(3));
        when(userMapper.selectForUpdate(1L)).thenReturn(requester);
        when(userMapper.selectForUpdate(2L)).thenReturn(user(2L, "RUNNER"));
        when(orderMapper.transition(any(), eq("DELIVERED"), eq(2L))).thenReturn(1);

        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(1L);

        service.changeStatus(12L, "COMPLETED", request);

        verify(notificationService, never()).notifyUser(eq(1L), any(), any(), any(), any(), any());
        verify(notificationService).notifyUser(eq(2L), eq("收益到账通知"), any(), eq("WALLET"), eq("ORDER"), eq(12L));
    }

    @Test
    void rateOrder_shouldIgnoreSpoofedToUserId() {
        when(orderMapper.selectById(13L)).thenReturn(order(13L, "COMPLETED", 1L, 2L));
        when(ratingMapper.selectCount(any())).thenReturn(0L);
        doNothing().when(creditScoreService).changeScore(anyLong(), anyLong(), any(Integer.class), any(String.class));

        RatingRequest request = new RatingRequest();
        request.setFromUserId(1L);
        request.setToUserId(999L);
        request.setScore(5);
        request.setContent("good");

        service.rateOrder(13L, request);

        ArgumentCaptor<Rating> captor = ArgumentCaptor.forClass(Rating.class);
        verify(ratingMapper).insert(captor.capture());
        assertEquals(2L, captor.getValue().getToUserId());
        verify(creditScoreService).changeScore(eq(2L), eq(13L), eq(2), any(String.class));
    }

    @Test
    void dispute_shouldRejectNonRelatedUser() {
        when(orderMapper.selectById(14L)).thenReturn(order(14L, "ACCEPTED", 1L, 2L));

        DisputeRequest request = new DisputeRequest();
        request.setInitiatorId(9L);
        request.setReason("x");

        assertThrows(BusinessException.class, () -> service.disputeOrder(14L, request));
    }

    private SysUser user(Long id, String role) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setRole(role);
        user.setWalletBalance(BigDecimal.valueOf(100));
        user.setFrozenAmount(BigDecimal.ZERO);
        return user;
    }

    private ErrandOrder order(Long id, String status, Long requesterId, Long runnerId) {
        ErrandOrder order = new ErrandOrder();
        order.setId(id);
        order.setStatus(status);
        order.setRequesterId(requesterId);
        order.setRunnerId(runnerId);
        order.setTitle("test");
        order.setFee(BigDecimal.valueOf(3));
        return order;
    }
}
