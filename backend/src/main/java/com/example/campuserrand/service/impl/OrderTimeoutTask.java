package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 订单超时扫描任务。
 */
@Component
public class OrderTimeoutTask {
    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutTask.class);

    private final ErrandOrderMapper orderMapper;
    private final OrderService orderService;

    public OrderTimeoutTask(ErrandOrderMapper orderMapper, OrderService orderService) {
        this.orderMapper = orderMapper;
        this.orderService = orderService;
    }

    @Scheduled(cron = "${campus-errand.order.timeout-scan-cron:0 */5 * * * ?}")
    public void scanTimeoutOrders() {
        List<ErrandOrder> candidates = orderMapper.selectList(
                new LambdaQueryWrapper<ErrandOrder>()
                        .in(ErrandOrder::getStatus, "ACCEPTED", "PICKED_UP")
                        .and(w -> w.isNull(ErrandOrder::getIsTimeout).or().eq(ErrandOrder::getIsTimeout, 0))
        );
        for (ErrandOrder order : candidates) {
            try {
                orderService.handleTimeoutOrder(order.getId());
            } catch (Exception ex) {
                log.warn("订单超时扫描处理失败，orderId={}", order.getId(), ex);
            }
        }
    }
}
