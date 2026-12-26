package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.DisputeRequest;
import com.example.campuserrand.dto.OrderActionRequest;
import com.example.campuserrand.dto.OrderCreateRequest;
import com.example.campuserrand.dto.RatingRequest;
import com.example.campuserrand.dto.RewardSuggestionRequest;
import com.example.campuserrand.entity.CampusLocation;
import com.example.campuserrand.entity.Dispute;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderCancelRecord;
import com.example.campuserrand.entity.OrderStatusLog;
import com.example.campuserrand.entity.PaymentRecord;
import com.example.campuserrand.entity.Rating;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.entity.WalletTransaction;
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
import com.example.campuserrand.service.OrderService;
import com.example.campuserrand.service.RunnerEligibilityService;
import com.example.campuserrand.vo.RewardSuggestionVO;
import com.example.campuserrand.vo.RunnerEligibilityVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 订单核心业务服务。
 *
 * 这是系统最重要的服务类，负责订单全生命周期：
 * 发布任务、跑腿员接单、取件/送达/完成、取消规则、钱包冻结结算、评价投诉、
 * 超时处理、轻量沟通和费用建议。
 *
 * 设计原则：
 * 1. 关键操作必须在后端校验角色和订单关系，不能信任前端传入的用户 id。
 * 2. 状态变化、钱包流水、通知、操作日志要尽量在同一事务内完成。
 * 3. 钱包金额只通过流水配套更新，避免出现“余额变了但查不到原因”的情况。
 */
@Service
public class OrderServiceImpl implements OrderService {
    private static final int STACKING_PICKUP_DISTANCE_LIMIT_METERS = 1000;
    private static final BigDecimal EXPRESS_BASE_REWARD = BigDecimal.valueOf(5);
    private static final List<String> RUNNER_STACKING_STATUSES = List.of("ACCEPTED", "PICKED_UP");

    private final ErrandOrderMapper orderMapper;
    private final OrderStatusLogMapper statusLogMapper;
    private final CampusLocationMapper campusLocationMapper;
    private final OrderCancelRecordMapper orderCancelRecordMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final RatingMapper ratingMapper;
    private final DisputeMapper disputeMapper;
    private final SysUserMapper userMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final CreditScoreService creditScoreService;
    private final NotificationService notificationService;
    private final RunnerEligibilityService runnerEligibilityService;
    private final OperationLogService operationLogService;

    @Value("${campus-errand.order.accepted-timeout-credit-deduct:2}")
    private Integer acceptedTimeoutCreditDeduct;
    @Value("${campus-errand.order.picked-up-timeout-credit-deduct:3}")
    private Integer pickedUpTimeoutCreditDeduct;

    public OrderServiceImpl(ErrandOrderMapper orderMapper,
                            OrderStatusLogMapper statusLogMapper,
                            CampusLocationMapper campusLocationMapper,
                            OrderCancelRecordMapper orderCancelRecordMapper,
                            PaymentRecordMapper paymentRecordMapper,
                            RatingMapper ratingMapper,
                            DisputeMapper disputeMapper,
                            SysUserMapper userMapper,
                            WalletTransactionMapper walletTransactionMapper,
                            CreditScoreService creditScoreService,
                            NotificationService notificationService,
                            RunnerEligibilityService runnerEligibilityService,
                            OperationLogService operationLogService) {
        this.orderMapper = orderMapper;
        this.statusLogMapper = statusLogMapper;
        this.campusLocationMapper = campusLocationMapper;
        this.orderCancelRecordMapper = orderCancelRecordMapper;
        this.paymentRecordMapper = paymentRecordMapper;
        this.ratingMapper = ratingMapper;
        this.disputeMapper = disputeMapper;
        this.userMapper = userMapper;
        this.walletTransactionMapper = walletTransactionMapper;
        this.creditScoreService = creditScoreService;
        this.notificationService = notificationService;
        this.runnerEligibilityService = runnerEligibilityService;
        this.operationLogService = operationLogService;
    }

    /**
     * 分页查询订单。
     *
     * 用于任务大厅、我的任务和管理员筛选。支持状态、发布者、跑腿员、超时、
     * 加急、标签、取送地点、区域和地点类型等条件。
     */
    @Override
    public IPage<ErrandOrder> pageOrders(Integer page, Integer size, String status, Long requesterId, Long runnerId, Integer isTimeout,
                                         Integer urgent, String tag, Long pickupLocationId, Long deliveryLocationId, String area, String locationType, String keyword) {
        String safeTag = StringUtils.hasText(tag) ? tag.trim() : null;
        String safeArea = StringUtils.hasText(area) ? area.trim() : null;
        String safeLocationType = StringUtils.hasText(locationType) ? locationType.trim() : null;
        LambdaQueryWrapper<ErrandOrder> wrapper = new LambdaQueryWrapper<ErrandOrder>()
                .and(StringUtils.hasText(status), w -> { java.util.List<String> statusList = java.util.Arrays.asList(status.split(",")); w.in(ErrandOrder::getStatus, statusList); })
                .eq(requesterId != null, ErrandOrder::getRequesterId, requesterId)
                .eq(runnerId != null, ErrandOrder::getRunnerId, runnerId)
                .eq(isTimeout != null, ErrandOrder::getIsTimeout, isTimeout)
                .eq(urgent != null, ErrandOrder::getIsUrgent, urgent)
                .eq(pickupLocationId != null, ErrandOrder::getPickupLocationId, pickupLocationId)
                .eq(deliveryLocationId != null, ErrandOrder::getDeliveryLocationId, deliveryLocationId)
                .like(StringUtils.hasText(safeTag), ErrandOrder::getTags, safeTag)
                .and(StringUtils.hasText(keyword), w -> w.like(ErrandOrder::getTitle, keyword).or().like(ErrandOrder::getPickupAddress, keyword).or().like(ErrandOrder::getDeliveryAddress, keyword).or().like(ErrandOrder::getItemDesc, keyword))
                .orderByDesc(ErrandOrder::getCreateTime);

        if (StringUtils.hasText(safeArea) || StringUtils.hasText(safeLocationType)) {
            List<Long> ids = campusLocationMapper.selectList(new LambdaQueryWrapper<CampusLocation>()
                            .eq(StringUtils.hasText(safeArea), CampusLocation::getArea, safeArea)
                            .eq(StringUtils.hasText(safeLocationType), CampusLocation::getType, safeLocationType))
                    .stream().map(CampusLocation::getId).toList();
            if (ids.isEmpty()) {
                wrapper.eq(ErrandOrder::getId, -1L);
            } else {
                wrapper.and(w -> w.in(ErrandOrder::getPickupLocationId, ids).or().in(ErrandOrder::getDeliveryLocationId, ids));
            }
        }
        return orderMapper.selectPage(new Page<>(page == null ? 1 : page, size == null ? 10 : size), wrapper);
    }

    /**
     * 订单详情基础查询。
     *
     * 这里只取数据库原始订单，详情权限和敏感字段脱敏由控制器按当前用户身份处理。
     */
    @Override
    public ErrandOrder getOrder(Long id) {
        ErrandOrder order = orderMapper.selectById(id);
        if (order == null) throw new BusinessException("订单不存在");
        return order;
    }

    /**
     * 学生发布订单。
     *
     * 主要步骤：
     * 1. 校验当前用户必须是学生，且发布参数、截止时间、费用等合法。
     * 2. 生成订单号。
     * 3. 冻结学生钱包金额，并写入 FREEZE 流水。
     * 4. 写入订单轨迹、站内消息和操作日志。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ErrandOrder createOrder(OrderCreateRequest request) {
        if (request.getRequesterId() == null) throw new BusinessException("缺少当前用户");
        SysUser requester = getUserForUpdate(request.getRequesterId());
        validateCreateRequest(request);
        if (!"STUDENT".equals(requester.getRole())) throw new BusinessException("只有学生可以发布任务");
        BigDecimal systemFee = normalizeSubmittedSystemFee(request);
        if (requester.getWalletBalance().compareTo(systemFee) < 0) throw new BusinessException("钱包余额不足，请先充值");

        ErrandOrder order = new ErrandOrder();
        order.setOrderNo(buildOrderNo());
        order.setRequesterId(request.getRequesterId());
        order.setType(request.getType());
        order.setTitle(request.getTitle());
        order.setPickupLocationId(request.getPickupLocationId());
        order.setPickupAddress(request.getPickupAddress());
        order.setPickupLatitude(request.getPickupLatitude());
        order.setPickupLongitude(request.getPickupLongitude());
        order.setDeliveryLocationId(request.getDeliveryLocationId());
        order.setDeliveryAddress(request.getDeliveryAddress());
        order.setDeliveryLatitude(request.getDeliveryLatitude());
        order.setDeliveryLongitude(request.getDeliveryLongitude());
        order.setItemDesc(request.getItemDesc());
        order.setFee(systemFee);
        order.setSuggestedReward(systemFee);
        order.setEstimatedMinutes(request.getEstimatedMinutes());
        order.setDeadline(null);
        order.setStatus("PENDING");
        order.setRemark(request.getRemark());
        order.setIsUrgent(request.getIsUrgent() != null && request.getIsUrgent() == 1 ? 1 : 0);
        order.setTags(StringUtils.hasText(request.getTags()) ? request.getTags().trim() : "");
        order.setIsTimeout(0);
        order.setLastStatusTime(LocalDateTime.now());
        validateLocationSelectable(order.getPickupLocationId());
        validateLocationSelectable(order.getDeliveryLocationId());
        orderMapper.insert(order);

        requester.setWalletBalance(requester.getWalletBalance().subtract(order.getFee()));
        requester.setFrozenAmount(nullToZero(requester.getFrozenAmount()).add(order.getFee()));
        userMapper.updateById(requester);
        addWalletLog(requester.getId(), order.getId(), "FREEZE", order.getFee().negate(), requester.getWalletBalance(), "发布任务冻结费用");

        PaymentRecord payment = new PaymentRecord();
        payment.setOrderId(order.getId());
        payment.setAmount(order.getFee());
        payment.setPayStatus("PAID");
        payment.setPayTime(LocalDateTime.now());
        paymentRecordMapper.insert(payment);

        addLog(order.getId(), "", "PENDING", request.getRequesterId(), "发布任务");
        operationLogService.log(request.getRequesterId(), "STUDENT_CREATE_ORDER", "ORDER", order.getId(), "学生发布订单：" + order.getTitle());
        return order;
    }

    /**
     * 跑腿员接单。
     *
     * 同一跑腿员先锁用户行再查询接单资格，不同跑腿员通过订单条件更新竞争。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ErrandOrder acceptOrder(Long id, OrderActionRequest request) {
        if (request.getOperatorId() == null) throw new BusinessException("缺少当前用户");
        SysUser operator = getUserForUpdate(request.getOperatorId());
        ErrandOrder order = getOrder(id);
        if (!"PENDING".equals(order.getStatus())) throw new BusinessException("订单不是待接单状态，无法接单");
        if (!"RUNNER".equals(operator.getRole())) throw new BusinessException("只有跑腿员可以接单");
        RunnerEligibilityVO eligibility = runnerEligibilityService.checkEligibilityForOrder(
                request.getOperatorId(),
                order,
                request.getRunnerLatitude(),
                request.getRunnerLongitude()
        );
        if (!eligibility.isEligible()) throw new BusinessException(eligibility.getReason());
        validateRunnerStackingDistance(request.getOperatorId(), order);
        return updateStatus(order, "ACCEPTED", request);
    }

    /**
     * 通用订单状态流转入口。
     *
     * PICKED_UP、DELIVERED、COMPLETED、CANCELED 都会从这里进入。
     * 方法内部会校验状态是否允许、操作者是否有权限，以及是否需要触发退款或结算。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ErrandOrder changeStatus(Long id, String nextStatus, OrderActionRequest request) {
        if (request.getOperatorId() == null) throw new BusinessException("缺少当前用户");
        ErrandOrder order = getOrder(id);
        validateStatusOperator(order, nextStatus, request.getOperatorId());
        if ("CANCELED".equals(nextStatus)) return cancelOrderByRule(order, request);
        ensureTransition(order.getStatus(), nextStatus);
        return updateStatus(order, nextStatus, request);
    }

    /**
     * 轻量状态备注。
     *
     * 跑腿员可以发送“排队中”“快到楼下”等快捷备注，学生可在时间线中看到，
     * 同时会收到站内通知。这个设计替代复杂即时聊天，适合课设复杂度。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addStatusNote(Long id, OrderActionRequest request) {
        if (request.getOperatorId() == null) throw new BusinessException("缺少当前用户");
        if (!StringUtils.hasText(request.getRemark())) throw new BusinessException("备注不能为空");
        ErrandOrder order = getOrder(id);
        SysUser operator = getUser(request.getOperatorId());
        boolean isAssignedRunner = order.getRunnerId() != null && order.getRunnerId().equals(operator.getId());
        if (!isAssignedRunner || !"RUNNER".equals(operator.getRole())) {
            throw new BusinessException("仅接单跑腿员可发送状态备注");
        }
        if (!"ACCEPTED".equals(order.getStatus()) && !"PICKED_UP".equals(order.getStatus()) && !"DELIVERED".equals(order.getStatus())) {
            throw new BusinessException("当前订单状态不支持发送状态备注");
        }
        addLog(order.getId(), order.getStatus(), order.getStatus(), operator.getId(), request.getRemark().trim());
        notificationService.notifyUser(
                order.getRequesterId(),
                "跑腿员状态更新",
                "订单《" + order.getTitle() + "》有新进展：" + request.getRemark().trim(),
                "ORDER",
                "ORDER",
                order.getId()
        );
        operationLogService.log(operator.getId(), "RUNNER_STATUS_NOTE", "ORDER", order.getId(), "跑腿员发送状态备注");
    }

    /**
     * 订单评价。
     *
     * 只允许订单双方互评，并自动推导被评价人，避免前端伪造 toUserId。
     * 高分评价会给被评价方恢复少量信用分。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rateOrder(Long id, RatingRequest request) {
        if (request.getFromUserId() == null) throw new BusinessException("缺少当前用户");
        ErrandOrder order = getOrder(id);
        if (!"COMPLETED".equals(order.getStatus())) throw new BusinessException("订单完成后才能评价");
        if (order.getRunnerId() == null) throw new BusinessException("订单没有跑腿员");
        boolean requesterRatesRunner = request.getFromUserId().equals(order.getRequesterId());
        boolean runnerRatesRequester = request.getFromUserId().equals(order.getRunnerId());
        if (!requesterRatesRunner && !runnerRatesRequester) throw new BusinessException("只有订单相关双方可以评价");
        Long targetUserId = requesterRatesRunner ? order.getRunnerId() : order.getRequesterId();

        Long count = ratingMapper.selectCount(new LambdaQueryWrapper<Rating>()
                .eq(Rating::getOrderId, id).eq(Rating::getFromUserId, request.getFromUserId()));
        if (count > 0) throw new BusinessException("你已经评价过该订单");

        Rating rating = new Rating();
        rating.setOrderId(id);
        rating.setFromUserId(request.getFromUserId());
        rating.setToUserId(targetUserId);
        rating.setScore(request.getScore());
        rating.setContent(request.getContent());
        ratingMapper.insert(rating);
        int recoveryScore = goodRatingRecoveryScore(request.getScore());
        if (recoveryScore > 0) {
            creditScoreService.changeScore(targetUserId, order.getId(), recoveryScore, request.getScore() + "星好评恢复信用分");
        }
    }

    /**
     * 发起投诉。
     *
     * 只允许订单发布者或接单跑腿员投诉；未接单订单不能投诉。
     * 投诉后订单进入 DISPUTED，并通知管理员介入。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disputeOrder(Long id, DisputeRequest request) {
        if (request.getInitiatorId() == null) throw new BusinessException("缺少当前用户");
        ErrandOrder order = getOrder(id);
        if ("PENDING".equals(order.getStatus())) throw new BusinessException("订单未接单，不能投诉");
        if (order.getRunnerId() == null) throw new BusinessException("订单暂无跑腿员，不能投诉");
        if ("COMPLETED".equals(order.getStatus()) || "CANCELED".equals(order.getStatus()) || "DISPUTE_RESOLVED".equals(order.getStatus())) {
            throw new BusinessException("当前订单状态不允许投诉");
        }
        boolean isRequester = request.getInitiatorId().equals(order.getRequesterId());
        boolean isRunner = order.getRunnerId() != null && request.getInitiatorId().equals(order.getRunnerId());
        if (!isRequester && !isRunner) throw new BusinessException("只有订单相关双方可以投诉");

        Dispute dispute = new Dispute();
        dispute.setOrderId(id);
        dispute.setInitiatorId(request.getInitiatorId());
        dispute.setReason(request.getReason());
        dispute.setStatus("PENDING");
        disputeMapper.insert(dispute);

        OrderActionRequest action = new OrderActionRequest();
        action.setOperatorId(request.getInitiatorId());
        action.setRemark("发起投诉：" + request.getReason());
        updateStatus(order, "DISPUTED", action);
        operationLogService.log(request.getInitiatorId(), "USER_CREATE_DISPUTE", "ORDER", order.getId(), "用户发起投诉");
    }

    /**
     * 系统超时处理。
     *
     * 定时任务扫描到超时订单后调用该方法。
     * 待接单由发布者自行取消。已接单/已取件超时只标记异常并扣减跑腿员信用分，
     * 避免系统在未核实真实履约情况前直接退款或完成订单。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleTimeoutOrder(Long orderId) {
        ErrandOrder order = getOrder(orderId);
        LocalDateTime deadline = effectiveTimeoutDeadline(order);
        if (deadline == null || LocalDateTime.now().isBefore(deadline)) return;
        if (!"ACCEPTED".equals(order.getStatus()) && !"PICKED_UP".equals(order.getStatus())) return;
        if (order.getIsTimeout() != null && order.getIsTimeout() == 1) return;

        String reason = "ACCEPTED".equals(order.getStatus()) ? "超过截止时间仍未取件，系统标记超时" : "超过截止时间仍未送达，系统标记超时";
        order.setIsTimeout(1);
        order.setTimeoutAt(LocalDateTime.now());
        order.setTimeoutReason(reason);
        if (orderMapper.markTimeout(order) != 1) return;
        addLog(order.getId(), order.getStatus(), order.getStatus(), 0L, "系统超时标记：" + reason);
        operationLogService.logSystem("SYSTEM_TIMEOUT_MARK_ORDER", "ORDER", order.getId(), "系统标记订单超时");
        if (order.getRunnerId() != null) {
            int deduct = "ACCEPTED".equals(order.getStatus()) ? acceptedTimeoutCreditDeduct : pickedUpTimeoutCreditDeduct;
            creditScoreService.changeScore(order.getRunnerId(), order.getId(), -Math.abs(deduct), reason);
        }
        notificationService.notifyUser(order.getRequesterId(), "订单超时提醒", "订单《" + order.getTitle() + "》已超时，系统已标记异常。", "RISK", "ORDER", order.getId());
        if (order.getRunnerId() != null) {
            notificationService.notifyUser(order.getRunnerId(), "订单超时提醒", "你负责的订单《" + order.getTitle() + "》已超时，系统已记录异常。", "RISK", "ORDER", order.getId());
        }
        notificationService.notifyAdmins("超时订单待关注", "订单《" + order.getTitle() + "》已超时并被系统标记异常。", "RISK", "ORDER", order.getId());
    }

    /**
     * 任务费用建议。
     *
     * 根据基础价格、预计耗时、加急、标签和校园地点区域计算建议报酬，
     * 仅作为学生填写报酬时的参考，不强制覆盖最终费用。
     */
    @Override
    public RewardSuggestionVO suggestReward(RewardSuggestionRequest request) {
        validateRewardSuggestionRequest(request);
        return calculateRewardSuggestion(request, false);
    }

    private RewardSuggestionVO calculateRewardSuggestion(RewardSuggestionRequest request, boolean useCoordinateFallback) {
        BigDecimal base = BigDecimal.ZERO;
        BigDecimal reward = BigDecimal.ZERO;
        List<String> details = new ArrayList<>();

        String taskType = request.getTaskType() == null ? "" : request.getTaskType().trim().toUpperCase();
        if ("FOOD".equals(taskType)) {
            reward = reward.add(BigDecimal.valueOf(1));
            details.add("餐食易洒/保温 +1");
        } else if ("SHOPPING".equals(taskType)) {
            reward = reward.add(BigDecimal.valueOf(2));
            details.add("代买采购 +2");
        } else if ("QUEUE".equals(taskType)) {
            reward = reward.add(BigDecimal.valueOf(1));
            details.add("排队代办 +1");
        } else if ("EXPRESS".equals(taskType)) {
            base = EXPRESS_BASE_REWARD;
            reward = reward.add(EXPRESS_BASE_REWARD);
            details.add("1对1急送基础价 +5");
        }

        int distanceMeters = safeDistanceMeters(request, useCoordinateFallback);
        if (distanceMeters > 0) {
            BigDecimal distanceFee = distanceFee(distanceMeters);
            if (distanceFee.compareTo(BigDecimal.ZERO) > 0) {
                reward = reward.add(distanceFee);
                details.add("路线距离约" + formatDistance(distanceMeters) + " +" + moneyText(distanceFee));
            } else {
                details.add("路线距离约" + formatDistance(distanceMeters) + "，800米内不加价");
            }
        }

        int minutes = effectiveMinutes(request, distanceMeters);
        BigDecimal timeFee = timeFee(minutes);
        if (timeFee.compareTo(BigDecimal.ZERO) > 0) {
            reward = reward.add(timeFee);
            details.add("预计耗时约" + minutes + "分钟 +" + moneyText(timeFee));
        }

        if (request.getIsUrgent() != null && request.getIsUrgent() == 1 && !"EXPRESS".equals(taskType)) {
            reward = reward.add(BigDecimal.valueOf(2));
            details.add("加急任务 +2");
        } else if ("EXPRESS".equals(taskType)) {
            details.add("1对1急送接单后不可叠单");
        }

        String tags = request.getTags() == null ? "" : request.getTags();
        if (tags.contains("??") || tags.toLowerCase().contains("heavy")) {
            reward = reward.add(BigDecimal.valueOf(2));
            details.add("??/?? +2");
        }
        if (tags.contains("??")) {
            reward = reward.add(BigDecimal.valueOf(1));
            details.add("需要排队 +1");
        }
        if (tags.contains("??")) {
            reward = reward.add(BigDecimal.valueOf(1));
            details.add("需要垫付 +1");
        }

        if (request.getPickupLocationId() != null && request.getDeliveryLocationId() != null) {
            CampusLocation pickup = campusLocationMapper.selectById(request.getPickupLocationId());
            CampusLocation delivery = campusLocationMapper.selectById(request.getDeliveryLocationId());
            if (pickup != null && delivery != null && StringUtils.hasText(pickup.getArea()) && StringUtils.hasText(delivery.getArea())) {
                if (!pickup.getArea().equals(delivery.getArea())) {
                    reward = reward.add(BigDecimal.valueOf(2));
                    details.add("跨校区/跨区域 +2");
                }
            }
        }

        reward = roundUpToHalf(reward);
        reward = reward.max(BigDecimal.valueOf(0.5));
        return new RewardSuggestionVO(reward, base, details, "系统定价为 ¥" + reward + "，发布时将自动采用该金额");
    }

    /**
     * 取消规则集中处理。
     *
     * 学生和跑腿员在不同状态下取消的后果不同：待接单全额退款，已接单未取件可取消，
     * 跑腿员取消会扣信用分，已取件后不能直接取消而应走投诉。
     */
    private ErrandOrder cancelOrderByRule(ErrandOrder order, OrderActionRequest request) {
        if (!StringUtils.hasText(request.getRemark())) throw new BusinessException("取消订单必须填写原因");
        String fromStatus = order.getStatus();
        if ("COMPLETED".equals(fromStatus) || "CANCELED".equals(fromStatus)) throw new BusinessException("当前状态不支持取消");
        if ("PICKED_UP".equals(fromStatus) || "DELIVERED".equals(fromStatus)) {
            throw new BusinessException(isHelpOrder(order) ? "任务已开始处理，请通过投诉处理" : "跑腿员已取件，请通过投诉处理");
        }

        if (request.getOperatorId() != null && request.getOperatorId() == 0L) {
            if (!"PENDING".equals(fromStatus)) throw new BusinessException("系统仅可自动取消待接单超时订单");
            order.setCancelReason(request.getRemark().trim());
            order.setCancelBy(0L);
            order.setCancelRole("SYSTEM");
            order.setCancelAt(LocalDateTime.now());
            ErrandOrder canceled = updateStatus(order, "CANCELED", request);
            insertCancelRecord(order.getId(), 0L, "SYSTEM", fromStatus, "CANCELED", request.getRemark());
            return canceled;
        }

        SysUser operator = getUser(request.getOperatorId());
        boolean isRequester = operator.getId().equals(order.getRequesterId());
        boolean isRunner = order.getRunnerId() != null && operator.getId().equals(order.getRunnerId());
        if (!isRequester && !isRunner && !"ADMIN".equals(operator.getRole())) throw new BusinessException("仅订单相关方可取消");

        if (isRunner) {
            if (!"ACCEPTED".equals(fromStatus)) throw new BusinessException("跑腿员仅可取消已接单未取件订单");
            persistTransition(order, "PENDING", operator.getId());
            addLog(order.getId(), fromStatus, "PENDING", operator.getId(), "跑腿员取消接单，原因：" + request.getRemark());
            creditScoreService.changeScore(operator.getId(), order.getId(), -3, "接单后取消订单，原因：" + request.getRemark());
            notificationService.notifyUser(order.getRequesterId(), "跑腿员取消接单", "订单《" + order.getTitle() + "》已回到待接单状态。", "ORDER", "ORDER", order.getId());
            operationLogService.log(operator.getId(), "RUNNER_CANCEL_ACCEPTED_ORDER", "ORDER", order.getId(), "跑腿员取消接单");
            insertCancelRecord(order.getId(), operator.getId(), operator.getRole(), fromStatus, "RETURNED_PENDING", request.getRemark());
            return order;
        }

        if (isRequester) {
            if (!"PENDING".equals(fromStatus) && !"ACCEPTED".equals(fromStatus)) throw new BusinessException("当前状态下学生不能直接取消");
            order.setCancelReason(request.getRemark().trim());
            order.setCancelBy(operator.getId());
            order.setCancelRole(operator.getRole());
            order.setCancelAt(LocalDateTime.now());
            ErrandOrder canceled = updateStatus(order, "CANCELED", request);
            if ("ACCEPTED".equals(fromStatus) && canceled.getRunnerId() != null) {
                notificationService.notifyUser(canceled.getRunnerId(), "学生取消订单通知", "订单《" + canceled.getTitle() + "》已被学生取消。", "ORDER", "ORDER", canceled.getId());
            }
            insertCancelRecord(order.getId(), operator.getId(), operator.getRole(), fromStatus, "CANCELED", request.getRemark());
            remindFrequentStudentCancel(operator.getId());
            return canceled;
        }

        order.setCancelReason(request.getRemark().trim());
        order.setCancelBy(operator.getId());
        order.setCancelRole(operator.getRole());
        order.setCancelAt(LocalDateTime.now());
        ErrandOrder canceled = updateStatus(order, "CANCELED", request);
        insertCancelRecord(order.getId(), operator.getId(), operator.getRole(), fromStatus, "CANCELED", request.getRemark());
        return canceled;
    }

    /**
     * 学生频繁取消提醒。
     *
     * 目前只提醒不强制限制，避免课设演示时因为测试数据过多把学生端锁死。
     */
    private void remindFrequentStudentCancel(Long userId) {
        LocalDateTime threshold = LocalDateTime.now().minusDays(7);
        Long count = orderCancelRecordMapper.selectCount(new LambdaQueryWrapper<OrderCancelRecord>()
                .eq(OrderCancelRecord::getOperatorId, userId)
                .eq(OrderCancelRecord::getOperatorRole, "STUDENT")
                .eq(OrderCancelRecord::getActionResult, "CANCELED")
                .ge(OrderCancelRecord::getCreatedAt, threshold));
        if (count != null && count > 3) {
            notificationService.notifyUser(userId, "频繁取消提醒", "你最近 7 天已取消 " + count + " 次订单。", "RISK", "SYSTEM", null);
        }
    }

    /**
     * 写入取消记录，用于统计最近 7 天取消次数以及后续接单资格判断。
     */
    private void insertCancelRecord(Long orderId, Long operatorId, String operatorRole, String fromStatus, String actionResult, String reason) {
        OrderCancelRecord record = new OrderCancelRecord();
        record.setOrderId(orderId);
        record.setOperatorId(operatorId);
        record.setOperatorRole(operatorRole);
        record.setFromStatus(fromStatus);
        record.setActionResult(actionResult);
        record.setReason(reason);
        record.setCreatedAt(LocalDateTime.now());
        orderCancelRecordMapper.insert(record);
    }

    /**
     * 状态落库的通用方法，负责更新订单主表、状态时间、取消信息和状态轨迹。
     */
    private ErrandOrder updateStatus(ErrandOrder order, String nextStatus, OrderActionRequest request) {
        String from = order.getStatus();
        persistTransition(order, nextStatus, request.getOperatorId());
        if ("COMPLETED".equals(nextStatus)) settleOrder(order);
        if ("CANCELED".equals(nextStatus)) refundOrder(order);
        addLog(order.getId(), from, nextStatus, request.getOperatorId(), request.getRemark());
        writeOrderActionLog(order, from, nextStatus, request.getOperatorId());
        sendStatusNotification(order, from, nextStatus, request.getOperatorId());
        return order;
    }

    private void persistTransition(ErrandOrder order, String nextStatus, Long operatorId) {
        String from = order.getStatus();
        Long previousRunner = order.getRunnerId();
        LocalDateTime now = LocalDateTime.now();
        if ("ACCEPTED".equals(nextStatus)) {
            order.setRunnerId(operatorId);
            order.setDeadline(now.plusMinutes(defaultEstimatedMinutes(order.getEstimatedMinutes())));
        } else if ("PENDING".equals(nextStatus)) {
            order.setRunnerId(null);
            order.setDeadline(null);
        }
        order.setStatus(nextStatus);
        order.setLastStatusTime(now);
        if (orderMapper.transition(order, from, previousRunner) != 1) {
            throw new BusinessException("订单已变更，请刷新后重试");
        }
    }

    /**
     * 将关键状态动作写入操作日志，方便管理员后台审计。
     */
    private void writeOrderActionLog(ErrandOrder order, String from, String nextStatus, Long operatorId) {
        if ("ACCEPTED".equals(nextStatus)) {
            operationLogService.log(operatorId, "RUNNER_ACCEPT_ORDER", "ORDER", order.getId(), "跑腿员接单：" + order.getTitle());
        } else if ("PICKED_UP".equals(nextStatus)) {
            operationLogService.log(operatorId, "RUNNER_PICKUP_ORDER", "ORDER", order.getId(),
                    isHelpOrder(order) ? "跑腿员开始处理任务" : "跑腿员标记已取件");
        } else if ("DELIVERED".equals(nextStatus)) {
            operationLogService.log(operatorId, "RUNNER_DELIVER_ORDER", "ORDER", order.getId(),
                    isHelpOrder(order) ? "跑腿员标记任务完成" : "跑腿员标记已送达");
        } else if ("COMPLETED".equals(nextStatus)) {
            operationLogService.log(operatorId, "STUDENT_COMPLETE_ORDER", "ORDER", order.getId(), "学生确认完成订单");
        } else if ("CANCELED".equals(nextStatus)) {
            operationLogService.log(operatorId, "USER_CANCEL_ORDER", "ORDER", order.getId(), "用户取消订单，原状态：" + from);
        }
    }

    /**
     * 根据状态流转给学生、跑腿员或管理员发送站内消息。
     */
    private void sendStatusNotification(ErrandOrder order, String fromStatus, String nextStatus, Long operatorId) {
        if ("ACCEPTED".equals(nextStatus)) {
            notifyUserIfNotOperator(order.getRequesterId(), operatorId, "订单已被接单", "你的订单《" + order.getTitle() + "》已有跑腿员接单。", "ORDER", "ORDER", order.getId());
            return;
        }
        if ("PICKED_UP".equals(nextStatus)) {
            if (isHelpOrder(order)) {
                notifyUserIfNotOperator(order.getRequesterId(), operatorId, "任务已开始处理", "订单《" + order.getTitle() + "》跑腿员已开始处理。", "ORDER", "ORDER", order.getId());
            } else {
                notifyUserIfNotOperator(order.getRequesterId(), operatorId, "订单已取件", "订单《" + order.getTitle() + "》已被跑腿员标记为已取件。", "ORDER", "ORDER", order.getId());
            }
            return;
        }
        if ("DELIVERED".equals(nextStatus)) {
            if (isHelpOrder(order)) {
                notifyUserIfNotOperator(order.getRequesterId(), operatorId, "任务已完成待确认", "订单《" + order.getTitle() + "》跑腿员已标记完成，请尽快确认。", "ORDER", "ORDER", order.getId());
            } else {
                notifyUserIfNotOperator(order.getRequesterId(), operatorId, "订单已送达", "订单《" + order.getTitle() + "》已送达，请尽快确认完成。", "ORDER", "ORDER", order.getId());
            }
            return;
        }
        if ("COMPLETED".equals(nextStatus)) {
            notifyUserIfNotOperator(order.getRequesterId(), operatorId, "订单已完成", "订单《" + order.getTitle() + "》已完成，欢迎评价。", "ORDER", "ORDER", order.getId());
            notifyUserIfNotOperator(order.getRunnerId(), operatorId, "收益到账通知", "订单《" + order.getTitle() + "》已完成，跑腿费用已到账。", "WALLET", "ORDER", order.getId());
            return;
        }
        if ("CANCELED".equals(nextStatus)) {
            notifyUserIfNotOperator(order.getRequesterId(), operatorId, "订单已取消并退款", "订单《" + order.getTitle() + "》已取消，冻结金额已退回钱包。", "WALLET", "ORDER", order.getId());
            if ("ACCEPTED".equals(fromStatus) && order.getRunnerId() != null) {
                notifyUserIfNotOperator(order.getRunnerId(), operatorId, "订单已被取消", "你接取的订单《" + order.getTitle() + "》已被取消。", "ORDER", "ORDER", order.getId());
            }
            return;
        }
        if ("DISPUTED".equals(nextStatus)) {
            notificationService.notifyAdmins("有新投诉待处理", "订单《" + order.getTitle() + "》产生投诉，请尽快处理。", "DISPUTE", "ORDER", order.getId());
        }
    }

    private void notifyUserIfNotOperator(Long userId, Long operatorId, String title, String content, String type, String relatedType, Long relatedId) {
        if (userId == null) return;
        if (operatorId != null && operatorId > 0 && userId.equals(operatorId)) return;
        notificationService.notifyUser(userId, title, content, type, relatedType, relatedId);
    }

    private boolean isHelpOrder(ErrandOrder order) {
        return order != null && ("HELP".equals(order.getType())
                || "DOCUMENT".equals(order.getType())
                || "QUEUE".equals(order.getType())
                || "OTHER".equals(order.getType()));
    }

    /**
     * 订单完成结算：扣除学生冻结金额，将跑腿费入账给跑腿员，并写入钱包流水。
     */
    private void settleOrder(ErrandOrder order) {
        if (order.getRunnerId() == null) throw new BusinessException("订单未分配跑腿员，不能结算");
        SysUser requester = releaseFrozenFee(order);
        SysUser runner = getUserForUpdate(order.getRunnerId());
        runner.setWalletBalance(nullToZero(runner.getWalletBalance()).add(order.getFee()));
        userMapper.updateById(requester);
        userMapper.updateById(runner);
        addWalletLog(runner.getId(), order.getId(), "SETTLEMENT", order.getFee(), runner.getWalletBalance(), "订单完成，跑腿费用到账");
    }

    /**
     * 订单取消退款：释放学生冻结金额并返还到可用余额。
     */
    private void refundOrder(ErrandOrder order) {
        SysUser requester = releaseFrozenFee(order);
        requester.setWalletBalance(nullToZero(requester.getWalletBalance()).add(order.getFee()));
        userMapper.updateById(requester);
        addWalletLog(requester.getId(), order.getId(), "REFUND", order.getFee(), requester.getWalletBalance(), "订单取消，冻结金额退回");
    }

    private SysUser releaseFrozenFee(ErrandOrder order) {
        SysUser requester = getUserForUpdate(order.getRequesterId());
        BigDecimal remaining = nullToZero(requester.getFrozenAmount()).subtract(order.getFee());
        if (remaining.signum() < 0) throw new BusinessException("订单冻结金额不足");
        requester.setFrozenAmount(remaining);
        return requester;
    }

    private SysUser getUserForUpdate(Long userId) {
        SysUser user = userMapper.selectForUpdate(userId);
        if (user == null) throw new BusinessException("用户不存在");
        return user;
    }

    /**
     * 钱包流水统一入口。任何余额变化都应配套一条流水，便于页面展示和答辩说明资金去向。
     */
    private void addWalletLog(Long userId, Long orderId, String type, BigDecimal amount, BigDecimal balanceAfter, String remark) {
        WalletTransaction transaction = new WalletTransaction();
        transaction.setUserId(userId);
        transaction.setOrderId(orderId);
        transaction.setType(type);
        transaction.setAmount(amount);
        transaction.setBalanceAfter(balanceAfter);
        transaction.setRemark(remark);
        walletTransactionMapper.insert(transaction);
    }

    /**
     * 订单状态轨迹统一入口。时间线、投诉处理和管理员审计都会依赖这些轨迹。
     */
    private void addLog(Long orderId, String fromStatus, String toStatus, Long operatorId, String remark) {
        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(orderId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorId(operatorId);
        log.setRemark(remark);
        statusLogMapper.insert(log);
    }

    /**
     * 状态机校验。
     *
     * 保证订单只能沿着预期路径流转，避免前端直接把 PENDING 改成 COMPLETED。
     */
    private void ensureTransition(String current, String next) {
        boolean ok = ("ACCEPTED".equals(current) && "PICKED_UP".equals(next))
                || ("PICKED_UP".equals(current) && "DELIVERED".equals(next))
                || ("DELIVERED".equals(current) && "COMPLETED".equals(next))
                || (("PENDING".equals(current) || "ACCEPTED".equals(current)) && "CANCELED".equals(next))
                || (!"COMPLETED".equals(current) && !"CANCELED".equals(current) && "DISPUTED".equals(next))
                || ("DISPUTED".equals(current) && ("PICKED_UP".equals(next) || "DELIVERED".equals(next) || "COMPLETED".equals(next)))
                || ("DISPUTE_RESOLVED".equals(current) && ("PICKED_UP".equals(next) || "DELIVERED".equals(next) || "COMPLETED".equals(next)));
        if (!ok) throw new BusinessException("非法订单状态流转：" + current + " -> " + next);
    }

    /**
     * 操作者权限校验。
     *
     * 根据目标状态判断当前用户是否为接单跑腿员、订单发布者或系统任务。
     */
    private void validateStatusOperator(ErrandOrder order, String nextStatus, Long operatorId) {
        // System scheduled tasks use operatorId=0 for automatic processing.
        if (operatorId != null && operatorId == 0L) {
            return;
        }
        SysUser operator = getUser(operatorId);
        if ("PICKED_UP".equals(nextStatus) || "DELIVERED".equals(nextStatus)) {
            if (!"RUNNER".equals(operator.getRole())) throw new BusinessException("只有跑腿员可以执行该操作");
            if (order.getRunnerId() == null || !order.getRunnerId().equals(operatorId)) {
                throw new BusinessException("仅已接单跑腿员可执行该操作");
            }
            return;
        }
        if ("COMPLETED".equals(nextStatus) && !operatorId.equals(order.getRequesterId())) {
            throw new BusinessException("仅发布者可确认完成");
        }
    }

    /**
     * 校验发布任务时选择的校园地点仍处于启用状态。
     */
    private void validateLocationSelectable(Long locationId) {
        if (locationId == null) return;
        CampusLocation location = campusLocationMapper.selectById(locationId);
        if (location == null) throw new BusinessException("所选地点不存在");
        if (location.getEnabled() == null || location.getEnabled() != 1) throw new BusinessException("所选地点已禁用，请重新选择");
    }

    /**
     * 查询用户并统一处理不存在场景。
     */
    private void validateRunnerStackingDistance(Long runnerId, ErrandOrder candidate) {
        List<ErrandOrder> activeOrders = orderMapper.selectList(new LambdaQueryWrapper<ErrandOrder>()
                .eq(ErrandOrder::getRunnerId, runnerId)
                .in(ErrandOrder::getStatus, RUNNER_STACKING_STATUSES));
        if (activeOrders == null || activeOrders.isEmpty()) return;
        if (!validPoint(candidate.getPickupLatitude(), candidate.getPickupLongitude())) {
            throw new BusinessException("接单失败：该订单缺少取件坐标，已有进行中订单时不能判断是否顺路");
        }

        int farthestMeters = 0;
        for (ErrandOrder activeOrder : activeOrders) {
            if (!validPoint(activeOrder.getPickupLatitude(), activeOrder.getPickupLongitude())) {
                throw new BusinessException("接单失败：已有进行中订单缺少取件坐标，暂时不能继续接单");
            }
            farthestMeters = Math.max(farthestMeters, straightDistanceMeters(
                    candidate.getPickupLatitude(),
                    candidate.getPickupLongitude(),
                    activeOrder.getPickupLatitude(),
                    activeOrder.getPickupLongitude()
            ));
        }
        if (farthestMeters > STACKING_PICKUP_DISTANCE_LIMIT_METERS) {
            int nearestMeters = farthestMeters;
            throw new BusinessException("接单失败：已有进行中订单，新订单取件点必须距离已有订单取件点 1 公里内，当前约 " + formatDistance(nearestMeters));
        }
    }

    private SysUser getUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException("用户不存在");
        return user;
    }

    /**
     * 金额字段在旧数据或测试数据中可能为 null，参与计算前统一转为 0。
     */
    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 好评信用分恢复规则：5 星恢复 2 分，4 星恢复 1 分。
     */
    private int goodRatingRecoveryScore(Integer score) {
        if (score == null) return 0;
        if (score >= 5) return 2;
        if (score >= 4) return 1;
        return 0;
    }

    /**
     * 发布订单参数校验。
     *
     * 前端会先做友好校验，但后端仍必须兜底校验，保证绕过前端也不能写入非法订单。
     */
    private void validateCreateRequest(OrderCreateRequest request) {
        if (request.getDeadline() != null && request.getDeadline().isBefore(LocalDateTime.now())) {
            throw new BusinessException("截止时间不能早于当前时间");
        }
        BigDecimal submittedFee = request.getFee();
        if (submittedFee == null
                || submittedFee.compareTo(BigDecimal.ZERO) <= 0
                || submittedFee.compareTo(new BigDecimal("200")) > 0) {
            throw new BusinessException("跑腿费用需在 0 ~ 200 元之间");
        }
        if (request.getEstimatedMinutes() != null
                && (request.getEstimatedMinutes() < 5 || request.getEstimatedMinutes() > 240)) {
            throw new BusinessException("预计耗时需在 5 ~ 240 分钟之间");
        }
    }

    private BigDecimal normalizeSubmittedSystemFee(OrderCreateRequest request) {
        return request.getFee().setScale(1, RoundingMode.HALF_UP).max(new BigDecimal("0.5"));
    }

    private RewardSuggestionRequest toRewardSuggestionRequest(OrderCreateRequest request) {
        RewardSuggestionRequest suggestionRequest = new RewardSuggestionRequest();
        suggestionRequest.setTaskType(request.getType());
        suggestionRequest.setEstimatedMinutes(request.getEstimatedMinutes());
        suggestionRequest.setIsUrgent(request.getIsUrgent());
        suggestionRequest.setTags(request.getTags());
        suggestionRequest.setPickupLocationId(request.getPickupLocationId());
        suggestionRequest.setDeliveryLocationId(request.getDeliveryLocationId());
        if (validPoint(request.getPickupLatitude(), request.getPickupLongitude())
                && validPoint(request.getDeliveryLatitude(), request.getDeliveryLongitude())) {
            suggestionRequest.setDistanceMeters(estimatedRouteDistanceMeters(
                    request.getPickupLatitude(), request.getPickupLongitude(),
                    request.getDeliveryLatitude(), request.getDeliveryLongitude()));
        }
        return suggestionRequest;
    }

    private int safeDistanceMeters(RewardSuggestionRequest request, boolean useCoordinateFallback) {
        if (request.getDistanceMeters() != null && request.getDistanceMeters() > 0) {
            return Math.min(request.getDistanceMeters(), 50000);
        }
        return 0;
    }

    private int effectiveMinutes(RewardSuggestionRequest request, int distanceMeters) {
        int submitted = request.getEstimatedMinutes() == null ? 0 : request.getEstimatedMinutes();
        int fromDuration = request.getDurationSeconds() == null ? 0 : (int) Math.ceil(request.getDurationSeconds() / 60.0);
        int fromDistance = distanceMeters <= 0 ? 0 : Math.max(5, (int) Math.ceil(distanceMeters / 250.0) + 3);
        return Math.max(submitted, Math.max(fromDuration, fromDistance));
    }

    private BigDecimal distanceFee(int distanceMeters) {
        int extraMeters = Math.max(0, distanceMeters - 800);
        if (extraMeters == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf((long) Math.ceil(extraMeters / 700.0));
    }

    private BigDecimal timeFee(int minutes) {
        int extraMinutes = Math.max(0, minutes - 15);
        if (extraMinutes == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf((long) Math.ceil(extraMinutes / 10.0));
    }

    private BigDecimal roundUpToHalf(BigDecimal value) {
        return value.multiply(BigDecimal.valueOf(2)).setScale(0, RoundingMode.CEILING).divide(BigDecimal.valueOf(2), 1, RoundingMode.UNNECESSARY);
    }

    private String moneyText(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private String formatDistance(int meters) {
        if (meters < 1000) return meters + "米";
        return BigDecimal.valueOf(meters).divide(BigDecimal.valueOf(1000), 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "公里";
    }

    private boolean validPoint(BigDecimal latitude, BigDecimal longitude) {
        return latitude != null && longitude != null
                && latitude.compareTo(BigDecimal.valueOf(-90)) >= 0 && latitude.compareTo(BigDecimal.valueOf(90)) <= 0
                && longitude.compareTo(BigDecimal.valueOf(-180)) >= 0 && longitude.compareTo(BigDecimal.valueOf(180)) <= 0
                && latitude.compareTo(BigDecimal.ZERO) != 0 && longitude.compareTo(BigDecimal.ZERO) != 0;
    }

    private int straightDistanceMeters(BigDecimal startLat, BigDecimal startLng, BigDecimal endLat, BigDecimal endLng) {
        double lat1 = Math.toRadians(startLat.doubleValue());
        double lat2 = Math.toRadians(endLat.doubleValue());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(endLng.doubleValue() - startLng.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return (int) Math.ceil(6371000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }

    private int estimatedRouteDistanceMeters(BigDecimal startLat, BigDecimal startLng, BigDecimal endLat, BigDecimal endLng) {
        double lat1 = Math.toRadians(startLat.doubleValue());
        double lat2 = Math.toRadians(endLat.doubleValue());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(endLng.doubleValue() - startLng.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double straight = 6371000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return (int) Math.ceil(straight * 1.35);
    }

    private LocalDateTime effectiveTimeoutDeadline(ErrandOrder order) {
        int minutes = defaultEstimatedMinutes(order.getEstimatedMinutes());
        if ("PENDING".equals(order.getStatus())) {
            return null;
        }
        if ("ACCEPTED".equals(order.getStatus()) || "PICKED_UP".equals(order.getStatus())) {
            LocalDateTime base = order.getLastStatusTime();
            if (base == null) base = order.getCreateTime();
            return base == null ? order.getDeadline() : base.plusMinutes(minutes);
        }
        return order.getDeadline();
    }

    private int defaultEstimatedMinutes(Integer minutes) {
        if (minutes == null || minutes < 5) return 30;
        return Math.min(minutes, 240);
    }

    /**
     * 费用建议参数校验，避免异常耗时导致建议金额失真。
     */
    private void validateRewardSuggestionRequest(RewardSuggestionRequest request) {
        if (request.getEstimatedMinutes() != null
                && (request.getEstimatedMinutes() < 1 || request.getEstimatedMinutes() > 600)) {
            throw new BusinessException("预计耗时超出合理范围，请填写 1 ~ 600 分钟");
        }
        if (request.getDistanceMeters() != null
                && (request.getDistanceMeters() < 0 || request.getDistanceMeters() > 50000)) {
            throw new BusinessException("路线距离超出合理范围");
        }
        if (request.getDurationSeconds() != null
                && (request.getDurationSeconds() < 0 || request.getDurationSeconds() > 36000)) {
            throw new BusinessException("导航耗时超出合理范围");
        }
    }

    /**
     * 生成订单号。
     *
     * CE 前缀代表 Campus Errand，后接时间和随机片段，便于展示和排查。
     */
    private String buildOrderNo() {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "CE" + date + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

}
