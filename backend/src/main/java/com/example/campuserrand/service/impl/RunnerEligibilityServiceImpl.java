package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderCancelRecord;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderCancelRecordMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.RunnerEligibilityService;
import com.example.campuserrand.vo.RunnerEligibilityVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 跑腿员接单资格服务。
 */
@Service
public class RunnerEligibilityServiceImpl implements RunnerEligibilityService {
    private static final int MAX_ONGOING_ORDERS = 3;
    private static final int MIN_CREDIT_SCORE = 60;
    private static final int MAX_STACKING_PICKUP_DISTANCE_METERS = 1000;
    private static final int FIRST_NORMAL_PICKUP_DISTANCE_METERS = 2000;
    private static final int FIRST_EXPRESS_PICKUP_DISTANCE_METERS = 1000;
    private static final List<String> ONGOING_STATUSES = List.of("ACCEPTED", "PICKED_UP");

    private final SysUserMapper userMapper;
    private final ErrandOrderMapper orderMapper;
    private final OrderCancelRecordMapper orderCancelRecordMapper;

    public RunnerEligibilityServiceImpl(SysUserMapper userMapper, ErrandOrderMapper orderMapper, OrderCancelRecordMapper orderCancelRecordMapper) {
        this.userMapper = userMapper;
        this.orderMapper = orderMapper;
        this.orderCancelRecordMapper = orderCancelRecordMapper;
    }

    @Override
    public RunnerEligibilityVO checkEligibility(Long runnerId) {
        SysUser runner = userMapper.selectById(runnerId);
        if (runner == null) throw new BusinessException("跑腿员不存在");
        if (!"RUNNER".equals(runner.getRole())) throw new BusinessException("当前用户不是跑腿员，不能接单");

        long ongoingCount = ongoingCount(runnerId);
        long activeExpressCount = activeExpressCount(runnerId);
        long disputedCount = orderMapper.selectCount(new LambdaQueryWrapper<ErrandOrder>()
                .eq(ErrandOrder::getRunnerId, runnerId)
                .eq(ErrandOrder::getStatus, "DISPUTED"));
        long recentCancelCount = orderCancelRecordMapper.selectCount(new LambdaQueryWrapper<OrderCancelRecord>()
                .eq(OrderCancelRecord::getOperatorId, runnerId)
                .eq(OrderCancelRecord::getOperatorRole, "RUNNER")
                .eq(OrderCancelRecord::getActionResult, "RETURNED_PENDING")
                .ge(OrderCancelRecord::getCreatedAt, LocalDateTime.now().minusDays(7)));

        Integer creditScore = runner.getCreditScore() == null ? 0 : runner.getCreditScore();
        if ("DISABLED".equals(runner.getStatus())) return new RunnerEligibilityVO(false, "账号已被禁用，暂时无法接单", (int) ongoingCount, creditScore, runner.getStatus());
        if (creditScore < MIN_CREDIT_SCORE) return new RunnerEligibilityVO(false, "信用分低于 60，暂时无法接单", (int) ongoingCount, creditScore, runner.getStatus());
        if (activeExpressCount > 0) return new RunnerEligibilityVO(false, "当前还有一对一急送订单，暂时无法接单", (int) ongoingCount, creditScore, runner.getStatus());
        if (ongoingCount >= MAX_ONGOING_ORDERS) return new RunnerEligibilityVO(false, "当前已有 3 个未完成订单，无法继续接单", (int) ongoingCount, creditScore, runner.getStatus());
        if (recentCancelCount > 3) return new RunnerEligibilityVO(false, "最近 7 天接单后取消超过 3 次，暂时无法接单", (int) ongoingCount, creditScore, runner.getStatus());
        return new RunnerEligibilityVO(true, "", (int) ongoingCount, creditScore, runner.getStatus());
    }

    @Override
    public RunnerEligibilityVO checkEligibilityForOrder(Long runnerId, ErrandOrder order) {
        return checkEligibilityForOrder(runnerId, order, null, null);
    }

    @Override
    public RunnerEligibilityVO checkEligibilityForOrder(Long runnerId, ErrandOrder order, BigDecimal runnerLatitude, BigDecimal runnerLongitude) {
        RunnerEligibilityVO base = checkEligibility(runnerId);
        if (!base.isEligible()) return base;
        if (order.getRequesterId().equals(runnerId)) {
            return new RunnerEligibilityVO(false, "不能接自己发布的任务", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }
        if (!"PENDING".equals(order.getStatus())) {
            return new RunnerEligibilityVO(false, "订单不是待接单状态，无法接单", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }

        List<ErrandOrder> ongoingOrders = ongoingOrders(runnerId);
        if (isExpress(order) && !ongoingOrders.isEmpty()) {
            return new RunnerEligibilityVO(false, "当前还有进行中订单，一对一急送不能叠单", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }
        if (ongoingOrders.isEmpty()) {
            return checkFirstOrderPickupDistance(order, base, runnerLatitude, runnerLongitude);
        }
        return checkPickupDistanceForStacking(order, base, ongoingOrders);
    }

    private RunnerEligibilityVO checkFirstOrderPickupDistance(ErrandOrder candidate, RunnerEligibilityVO base, BigDecimal runnerLatitude, BigDecimal runnerLongitude) {
        if (!hasValidPickupPoint(candidate)) {
            return new RunnerEligibilityVO(false, "该订单缺少取件坐标，无法判断是否在可接单范围内", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }
        if (!validPoint(runnerLatitude, runnerLongitude)) {
            return new RunnerEligibilityVO(false, "缺少当前定位，无法判断你与取件点的距离，请开启定位后再接单", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }
        int distance = distanceMeters(runnerLatitude, runnerLongitude, candidate.getPickupLatitude(), candidate.getPickupLongitude());
        int limit = isExpress(candidate) ? FIRST_EXPRESS_PICKUP_DISTANCE_METERS : FIRST_NORMAL_PICKUP_DISTANCE_METERS;
        if (distance > limit) {
            String limitText = isExpress(candidate) ? "1 公里" : "2 公里";
            String orderTypeText = isExpress(candidate) ? "一对一急送" : "普通订单";
            return new RunnerEligibilityVO(false, "你距离取件点约 " + formatDistance(distance) + "，" + orderTypeText + "只允许 " + limitText + " 范围内的跑腿员接单", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }
        return base;
    }

    private RunnerEligibilityVO checkPickupDistanceForStacking(ErrandOrder candidate, RunnerEligibilityVO base, List<ErrandOrder> ongoingOrders) {
        if (!hasValidPickupPoint(candidate)) {
            return new RunnerEligibilityVO(false, "该订单缺少取件坐标，已有进行中订单时无法判断是否顺路，不能接单", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }

        int farthestMeters = 0;
        for (ErrandOrder ongoing : ongoingOrders) {
            if (!hasValidPickupPoint(ongoing)) {
                return new RunnerEligibilityVO(false, "已有进行中订单缺少取件坐标，无法判断新订单是否顺路，暂时不能继续接单", base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
            }
            int distance = distanceMeters(
                    candidate.getPickupLatitude(), candidate.getPickupLongitude(),
                    ongoing.getPickupLatitude(), ongoing.getPickupLongitude()
            );
            farthestMeters = Math.max(farthestMeters, distance);
        }
        if (farthestMeters > MAX_STACKING_PICKUP_DISTANCE_METERS) {
            int nearestMeters = farthestMeters;
            return new RunnerEligibilityVO(false, "已有进行中订单，新订单取件点需距离已有订单取件点 1 公里内，当前约 " + formatDistance(nearestMeters), base.getOngoingOrderCount(), base.getCreditScore(), base.getStatus());
        }
        return base;
    }

    private long ongoingCount(Long runnerId) {
        return orderMapper.selectCount(new LambdaQueryWrapper<ErrandOrder>()
                .eq(ErrandOrder::getRunnerId, runnerId)
                .in(ErrandOrder::getStatus, ONGOING_STATUSES));
    }

    private List<ErrandOrder> ongoingOrders(Long runnerId) {
        return orderMapper.selectList(new LambdaQueryWrapper<ErrandOrder>()
                .eq(ErrandOrder::getRunnerId, runnerId)
                .in(ErrandOrder::getStatus, ONGOING_STATUSES));
    }

    private long activeExpressCount(Long runnerId) {
        return orderMapper.selectCount(new LambdaQueryWrapper<ErrandOrder>()
                .eq(ErrandOrder::getRunnerId, runnerId)
                .in(ErrandOrder::getStatus, ONGOING_STATUSES)
                .and(w -> w.eq(ErrandOrder::getType, "EXPRESS").or().eq(ErrandOrder::getIsUrgent, 1)));
    }

    private boolean isExpress(ErrandOrder order) {
        return "EXPRESS".equals(order.getType()) || (order.getIsUrgent() != null && order.getIsUrgent() == 1);
    }

    private boolean hasValidPickupPoint(ErrandOrder order) {
        return order != null && validPoint(order.getPickupLatitude(), order.getPickupLongitude());
    }

    private boolean validPoint(BigDecimal latitude, BigDecimal longitude) {
        return latitude != null && longitude != null
                && latitude.compareTo(BigDecimal.valueOf(-90)) >= 0 && latitude.compareTo(BigDecimal.valueOf(90)) <= 0
                && longitude.compareTo(BigDecimal.valueOf(-180)) >= 0 && longitude.compareTo(BigDecimal.valueOf(180)) <= 0
                && latitude.compareTo(BigDecimal.ZERO) != 0 && longitude.compareTo(BigDecimal.ZERO) != 0;
    }

    private int distanceMeters(BigDecimal startLat, BigDecimal startLng, BigDecimal endLat, BigDecimal endLng) {
        double lat1 = Math.toRadians(startLat.doubleValue());
        double lat2 = Math.toRadians(endLat.doubleValue());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(endLng.doubleValue() - startLng.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return (int) Math.ceil(6371000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }

    private String formatDistance(int meters) {
        if (meters < 1000) {
            return meters + " 米";
        }
        return String.format(Locale.ROOT, "%.1f 公里", meters / 1000.0);
    }
}
