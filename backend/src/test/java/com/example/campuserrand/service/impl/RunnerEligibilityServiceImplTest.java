package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderCancelRecord;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderCancelRecordMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.vo.RunnerEligibilityVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerEligibilityServiceImplTest {
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private ErrandOrderMapper orderMapper;
    @Mock
    private OrderCancelRecordMapper orderCancelRecordMapper;

    private RunnerEligibilityServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RunnerEligibilityServiceImpl(userMapper, orderMapper, orderCancelRecordMapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void deliveredOrders_shouldNotOccupyRunnerCapacity() throws Exception {
        Field field = RunnerEligibilityServiceImpl.class.getDeclaredField("ONGOING_STATUSES");
        field.setAccessible(true);

        List<String> statuses = (List<String>) field.get(null);

        assertFalse(statuses.contains("DELIVERED"));
    }

    @Test
    void secondOrder_shouldBeAcceptedWhenPickupIsWithinOneKilometer() {
        mockEligibleRunnerWithOneOngoingOrder();
        when(orderMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(orderWithPickup(1L, "ACCEPTED", "SEND", "28.746000", "115.860000")));

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", "28.751000", "115.860000"),
                point("28.751000"),
                point("115.860000")
        );

        assertTrue(result.isEligible());
    }

    @Test
    void secondOrder_shouldBeRejectedWhenPickupIsFartherThanOneKilometer() {
        mockEligibleRunnerWithOneOngoingOrder();
        when(orderMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(orderWithPickup(1L, "ACCEPTED", "SEND", "28.746000", "115.860000")));

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", "28.760000", "115.880000"),
                point("28.760000"),
                point("115.880000")
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("1 公里"));
    }

    @Test
    void secondOrder_shouldBeRejectedWhenPickupIsFartherThanOneKilometerFromAnyOngoingOrder() {
        mockEligibleRunnerWithOneOngoingOrder();
        when(orderMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(
                        orderWithPickup(1L, "ACCEPTED", "SEND", "28.746000", "115.860000"),
                        orderWithPickup(3L, "ACCEPTED", "SEND", "28.760000", "115.880000")
                ));

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", "28.746100", "115.860100"),
                point("28.746100"),
                point("115.860100")
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("1 "));
    }

    @Test
    void secondOrder_shouldBeRejectedWhenCandidatePickupCoordinateIsMissing() {
        mockEligibleRunnerWithOneOngoingOrder();
        when(orderMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(orderWithPickup(1L, "ACCEPTED", "SEND", "28.746000", "115.860000")));

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", null, null),
                point("28.746000"),
                point("115.860000")
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("缺少取件坐标"));
    }

    @Test
    void expressOrder_shouldBeRejectedWhenRunnerAlreadyHasOngoingOrder() {
        mockEligibleRunnerWithOneOngoingOrder();
        when(orderMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(orderWithPickup(1L, "ACCEPTED", "SEND", "28.746000", "115.860000")));

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "EXPRESS", "28.746100", "115.860100"),
                point("28.746100"),
                point("115.860100")
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("一对一急送不能叠单"));
    }

    @Test
    void existingExpressOrder_shouldBlockAnyNewOrder() {
        when(userMapper.selectById(2L)).thenReturn(runner());
        when(orderMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 1L, 0L);
        when(orderCancelRecordMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", "28.746100", "115.860100"),
                point("28.746100"),
                point("115.860100")
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("一对一急送订单"));
    }

    @Test
    void firstNormalOrder_shouldBeRejectedWhenRunnerIsFartherThanTwoKilometersFromPickup() {
        mockEligibleRunnerWithoutOngoingOrder();

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", "28.746000", "115.860000"),
                point("28.776000"),
                point("115.860000")
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("2 公里"));
    }

    @Test
    void firstExpressOrder_shouldBeRejectedWhenRunnerIsFartherThanOneKilometerFromPickup() {
        mockEligibleRunnerWithoutOngoingOrder();

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "EXPRESS", "28.746000", "115.860000"),
                point("28.758000"),
                point("115.860000")
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("1 公里"));
    }

    @Test
    void firstNormalOrder_shouldBeAcceptedWhenRunnerIsWithinTwoKilometersFromPickup() {
        mockEligibleRunnerWithoutOngoingOrder();

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", "28.746000", "115.860000"),
                point("28.756000"),
                point("115.860000")
        );

        assertTrue(result.isEligible());
    }

    @Test
    void firstOrder_shouldBeRejectedWhenRunnerLocationIsMissing() {
        mockEligibleRunnerWithoutOngoingOrder();

        RunnerEligibilityVO result = service.checkEligibilityForOrder(
                2L,
                orderWithPickup(2L, "PENDING", "SEND", "28.746000", "115.860000"),
                null,
                null
        );

        assertFalse(result.isEligible());
        assertTrue(result.getReason().contains("当前定位"));
    }

    private void mockEligibleRunnerWithOneOngoingOrder() {
        when(userMapper.selectById(2L)).thenReturn(runner());
        when(orderMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 0L, 0L);
        when(orderCancelRecordMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
    }

    private void mockEligibleRunnerWithoutOngoingOrder() {
        when(userMapper.selectById(2L)).thenReturn(runner());
        when(orderMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L, 0L, 0L);
        when(orderCancelRecordMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(orderMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
    }

    private SysUser runner() {
        SysUser user = new SysUser();
        user.setId(2L);
        user.setRole("RUNNER");
        user.setStatus("AVAILABLE");
        user.setCreditScore(100);
        return user;
    }

    private ErrandOrder orderWithPickup(Long id, String status, String type, String latitude, String longitude) {
        ErrandOrder order = new ErrandOrder();
        order.setId(id);
        order.setRequesterId(1L);
        order.setRunnerId(2L);
        order.setStatus(status);
        order.setType(type);
        if (latitude != null) order.setPickupLatitude(new BigDecimal(latitude));
        if (longitude != null) order.setPickupLongitude(new BigDecimal(longitude));
        return order;
    }

    private BigDecimal point(String value) {
        return new BigDecimal(value);
    }
}
