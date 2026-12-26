package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.OrderAddOnCreateRequest;
import com.example.campuserrand.dto.OrderAddOnHandleRequest;
import com.example.campuserrand.dto.OrderMessageRequest;
import com.example.campuserrand.dto.RunnerLocationRequest;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderAddOnRequest;
import com.example.campuserrand.entity.OrderMessage;
import com.example.campuserrand.entity.PaymentRecord;
import com.example.campuserrand.entity.RunnerLocation;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.entity.WalletTransaction;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.OrderAddOnRequestMapper;
import com.example.campuserrand.mapper.OrderMessageMapper;
import com.example.campuserrand.mapper.PaymentRecordMapper;
import com.example.campuserrand.mapper.RunnerLocationMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.mapper.WalletTransactionMapper;
import com.example.campuserrand.service.NotificationService;
import com.example.campuserrand.service.OrderCollaborationService;
import com.example.campuserrand.vo.OrderAddOnRequestVO;
import com.example.campuserrand.vo.OrderMessageVO;
import com.example.campuserrand.vo.RunnerLocationVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class OrderCollaborationServiceImpl implements OrderCollaborationService {
    private static final List<String> ACTIVE_LOCATION_STATUSES = List.of("ACCEPTED", "PICKED_UP", "DELIVERED", "DISPUTED", "DISPUTE_RESOLVED");
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final ErrandOrderMapper orderMapper;
    private final RunnerLocationMapper runnerLocationMapper;
    private final OrderMessageMapper orderMessageMapper;
    private final OrderAddOnRequestMapper addOnRequestMapper;
    private final SysUserMapper userMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final NotificationService notificationService;

    public OrderCollaborationServiceImpl(ErrandOrderMapper orderMapper,
                                         RunnerLocationMapper runnerLocationMapper,
                                         OrderMessageMapper orderMessageMapper,
                                         OrderAddOnRequestMapper addOnRequestMapper,
                                         SysUserMapper userMapper,
                                         WalletTransactionMapper walletTransactionMapper,
                                         PaymentRecordMapper paymentRecordMapper,
                                         NotificationService notificationService) {
        this.orderMapper = orderMapper;
        this.runnerLocationMapper = runnerLocationMapper;
        this.orderMessageMapper = orderMessageMapper;
        this.addOnRequestMapper = addOnRequestMapper;
        this.userMapper = userMapper;
        this.walletTransactionMapper = walletTransactionMapper;
        this.paymentRecordMapper = paymentRecordMapper;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerLocationVO reportRunnerLocation(Long orderId, Long currentUserId, RunnerLocationRequest request) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        if (!"RUNNER".equals(user.getRole()) || order.getRunnerId() == null || !order.getRunnerId().equals(currentUserId)) {
            throw new BusinessException("只有该订单的接单跑腿员可以上报位置");
        }
        ensureActiveOrder(order, "当前订单状态不允许上报位置");

        LocalDateTime now = LocalDateTime.now();
        RunnerLocation location = runnerLocationMapper.selectOne(new LambdaQueryWrapper<RunnerLocation>()
                .eq(RunnerLocation::getOrderId, orderId)
                .last("LIMIT 1"));
        if (location == null) {
            location = new RunnerLocation();
            location.setOrderId(orderId);
            location.setRunnerId(currentUserId);
            location.setCreatedAt(now);
        }
        location.setLatitude(request.getLatitude());
        location.setLongitude(request.getLongitude());
        location.setAccuracy(request.getAccuracy() == null ? ZERO : request.getAccuracy());
        location.setSource(StringUtils.hasText(request.getSource()) ? request.getSource().trim() : "BROWSER");
        location.setLastReportTime(now);
        location.setUpdatedAt(now);
        if (location.getId() == null) {
            runnerLocationMapper.insert(location);
        } else {
            runnerLocationMapper.updateById(location);
        }
        return RunnerLocationVO.from(location);
    }

    @Override
    public RunnerLocationVO getRunnerLocation(Long orderId, Long currentUserId) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        assertCanView(order, user);
        if (!ACTIVE_LOCATION_STATUSES.contains(order.getStatus())) {
            return null;
        }
        RunnerLocation location = runnerLocationMapper.selectOne(new LambdaQueryWrapper<RunnerLocation>()
                .eq(RunnerLocation::getOrderId, orderId)
                .last("LIMIT 1"));
        return RunnerLocationVO.from(location);
    }

    @Override
    public IPage<OrderMessageVO> pageMessages(Long orderId, Long currentUserId, Integer page, Integer size, Long afterId) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        assertCanView(order, user);
        ensureChatCreated(order);

        IPage<OrderMessage> result = orderMessageMapper.selectPage(
                new Page<>(page == null ? 1 : page, size == null ? 20 : Math.min(size, 100)),
                new LambdaQueryWrapper<OrderMessage>()
                        .eq(OrderMessage::getOrderId, orderId)
                        .gt(afterId != null, OrderMessage::getId, afterId)
                        .orderByAsc(OrderMessage::getId)
        );
        Page<OrderMessageVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(OrderMessageVO::from).toList());
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderMessageVO sendMessage(Long orderId, Long currentUserId, OrderMessageRequest request) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        if (!isRequester(order, user.getId()) && !isRunner(order, user.getId())) {
            throw new BusinessException("只有订单发布者和接单跑腿员可以发送消息");
        }
        ensureChatCreated(order);
        ensureActiveOrder(order, "当前订单状态不支持发送消息");

        String content = request.getContent().trim();
        String messageType = normalizeMessageType(request.getMessageType());
        Long receiverId = isRequester(order, currentUserId) ? order.getRunnerId() : order.getRequesterId();
        OrderMessage message = insertMessage(orderId, currentUserId, receiverId, content, messageType);
        notificationService.notifyUser(receiverId, "订单新消息", "订单《" + order.getTitle() + "》有新消息：" + content, "ORDER", "ORDER", orderId);
        return OrderMessageVO.from(message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markMessagesRead(Long orderId, Long currentUserId) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        assertCanView(order, user);
        ensureChatCreated(order);
        List<OrderMessage> unread = orderMessageMapper.selectList(new LambdaQueryWrapper<OrderMessage>()
                .eq(OrderMessage::getOrderId, orderId)
                .eq(OrderMessage::getReceiverId, currentUserId)
                .eq(OrderMessage::getIsRead, 0));
        LocalDateTime now = LocalDateTime.now();
        for (OrderMessage message : unread) {
            message.setIsRead(1);
            message.setReadAt(now);
            orderMessageMapper.updateById(message);
        }
    }

    @Override
    public List<OrderAddOnRequestVO> listAddOns(Long orderId, Long currentUserId) {
        ErrandOrder order = requireOrder(orderId);
        SysUser user = requireUser(currentUserId);
        assertCanView(order, user);
        return addOnRequestMapper.selectList(new LambdaQueryWrapper<OrderAddOnRequest>()
                        .eq(OrderAddOnRequest::getOrderId, orderId)
                        .orderByDesc(OrderAddOnRequest::getCreatedAt))
                .stream()
                .map(OrderAddOnRequestVO::from)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderAddOnRequestVO createAddOn(Long orderId, Long currentUserId, OrderAddOnCreateRequest request) {
        ErrandOrder order = lockOrder(orderId);
        SysUser user = requireUser(currentUserId);
        if (!"STUDENT".equals(user.getRole()) || !isRequester(order, currentUserId)) {
            throw new BusinessException("只有订单发布者可以发起顺路加带请求");
        }
        ensureChatCreated(order);
        ensureActiveOrder(order, "当前订单状态不支持发起顺路加带");
        Long pendingCount = addOnRequestMapper.selectCount(new LambdaQueryWrapper<OrderAddOnRequest>()
                .eq(OrderAddOnRequest::getOrderId, orderId)
                .eq(OrderAddOnRequest::getStatus, "PENDING"));
        if (pendingCount != null && pendingCount > 0) {
            throw new BusinessException("已有待处理加带请求，请等待跑腿员处理");
        }

        boolean flexibleRoute = Boolean.TRUE.equals(request.getFlexibleRoute());
        String pickupAddress = trimToNull(request.getPickupAddress());
        String deliveryAddress = trimToNull(request.getDeliveryAddress());
        BigDecimal pickupLatitude = request.getPickupLatitude();
        BigDecimal pickupLongitude = request.getPickupLongitude();
        BigDecimal deliveryLatitude = request.getDeliveryLatitude();
        BigDecimal deliveryLongitude = request.getDeliveryLongitude();
        if (flexibleRoute) {
            if (pickupAddress == null) pickupAddress = "Runner can arrange along the way";
            if (deliveryAddress == null) deliveryAddress = "Runner can arrange along the way";
        } else {
            if (pickupAddress == null || deliveryAddress == null) {
                throw new BusinessException("指定地点加带需要填写取件和送达地址");
            }
            if (!sharesMainEndpoint(order, pickupAddress, deliveryAddress)) {
                throw new BusinessException("指定地点加带必须与主任务的取件点或送达点至少一个一致");
            }
            if (samePlace(pickupAddress, order.getPickupAddress())) {
                pickupLatitude = defaultIfNull(pickupLatitude, order.getPickupLatitude());
                pickupLongitude = defaultIfNull(pickupLongitude, order.getPickupLongitude());
            } else if (samePlace(pickupAddress, order.getDeliveryAddress())) {
                pickupLatitude = defaultIfNull(pickupLatitude, order.getDeliveryLatitude());
                pickupLongitude = defaultIfNull(pickupLongitude, order.getDeliveryLongitude());
            }
            if (samePlace(deliveryAddress, order.getPickupAddress())) {
                deliveryLatitude = defaultIfNull(deliveryLatitude, order.getPickupLatitude());
                deliveryLongitude = defaultIfNull(deliveryLongitude, order.getPickupLongitude());
            } else if (samePlace(deliveryAddress, order.getDeliveryAddress())) {
                deliveryLatitude = defaultIfNull(deliveryLatitude, order.getDeliveryLatitude());
                deliveryLongitude = defaultIfNull(deliveryLongitude, order.getDeliveryLongitude());
            }
            if (!validCoordinate(pickupLatitude, pickupLongitude) || !validCoordinate(deliveryLatitude, deliveryLongitude)) {
                throw new BusinessException("指定地点加带必须通过地图选点，确保取件和送达地址都能导航");
            }
        }
        BigDecimal systemExtraFee = calculateAddOnFee(request, flexibleRoute);

        LocalDateTime now = LocalDateTime.now();
        OrderAddOnRequest addOn = new OrderAddOnRequest();
        addOn.setOrderId(orderId);
        addOn.setRequesterId(currentUserId);
        addOn.setRunnerId(order.getRunnerId());
        addOn.setTitle(request.getTitle().trim());
        addOn.setContent(request.getContent().trim());
        addOn.setPickupAddress(pickupAddress);
        addOn.setPickupLatitude(pickupLatitude);
        addOn.setPickupLongitude(pickupLongitude);
        addOn.setDeliveryAddress(deliveryAddress);
        addOn.setDeliveryLatitude(deliveryLatitude);
        addOn.setDeliveryLongitude(deliveryLongitude);
        addOn.setExtraFee(systemExtraFee);
        addOn.setStatus("PENDING");
        addOn.setCreatedAt(now);
        addOnRequestMapper.insert(addOn);

        order.setTags(appendTag(order.getTags(), "已有加带请求"));
        orderMapper.updateById(order);
        insertMessage(orderId, currentUserId, order.getRunnerId(), "学生发起顺路加带：" + addOn.getTitle(), "SYSTEM");
        notificationService.notifyUser(order.getRunnerId(), "新的顺路加带请求", "订单《" + order.getTitle() + "》有新的加带请求。", "ORDER", "ORDER", orderId);
        return OrderAddOnRequestVO.from(addOn);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderAddOnRequestVO handleAddOn(Long orderId, Long addOnId, Long currentUserId, OrderAddOnHandleRequest request) {
        ErrandOrder order = lockOrder(orderId);
        OrderAddOnRequest addOn = requireAddOn(addOnId, orderId);
        SysUser operator = requireUser(currentUserId);
        String action = request.getAction().trim().toUpperCase(Locale.ROOT);

        if ("CANCELED".equals(action)) {
            return cancelAddOn(order, addOn, operator);
        }
        if (!"RUNNER".equals(operator.getRole()) || !currentUserId.equals(addOn.getRunnerId()) || !currentUserId.equals(order.getRunnerId())) {
            throw new BusinessException("只有该订单接单跑腿员可以处理加带请求");
        }
        ensureActiveOrder(order, "当前订单状态不支持处理顺路加带");
        if (!"PENDING".equals(addOn.getStatus())) {
            throw new BusinessException("该加带请求已处理");
        }
        if ("ACCEPTED".equals(action)) {
            acceptAddOn(order, addOn, currentUserId);
        } else if ("REJECTED".equals(action)) {
            rejectAddOn(order, addOn, currentUserId);
        } else {
            throw new BusinessException("不支持的加带处理动作");
        }
        return OrderAddOnRequestVO.from(addOn);
    }

    private void acceptAddOn(ErrandOrder order, OrderAddOnRequest addOn, Long runnerId) {
        SysUser requester = userMapper.selectForUpdate(order.getRequesterId());
        if (requester == null) throw new BusinessException("用户不存在");
        BigDecimal extraFee = nullToZero(addOn.getExtraFee());
        if (nullToZero(requester.getWalletBalance()).compareTo(extraFee) < 0) {
            throw new BusinessException("学生钱包余额不足，无法接受该加带请求");
        }
        requester.setWalletBalance(nullToZero(requester.getWalletBalance()).subtract(extraFee));
        requester.setFrozenAmount(nullToZero(requester.getFrozenAmount()).add(extraFee));
        userMapper.updateById(requester);
        if (extraFee.compareTo(ZERO) > 0) {
            addWalletLog(requester.getId(), order.getId(), "ADD_ON_FREEZE", extraFee.negate(), requester.getWalletBalance(), "顺路加带追加冻结费用");
            PaymentRecord payment = new PaymentRecord();
            payment.setOrderId(order.getId());
            payment.setAmount(extraFee);
            payment.setPayStatus("PAID");
            payment.setPayTime(LocalDateTime.now());
            paymentRecordMapper.insert(payment);
        }

        order.setFee(nullToZero(order.getFee()).add(extraFee));
        order.setTags(appendTag(order.getTags(), "已有加带请求"));
        order.setRemark(appendRemark(order.getRemark(), "顺路加带：" + addOn.getTitle()));
        orderMapper.updateById(order);

        addOn.setStatus("ACCEPTED");
        addOn.setHandledAt(LocalDateTime.now());
        addOnRequestMapper.updateById(addOn);
        insertMessage(order.getId(), runnerId, order.getRequesterId(), "跑腿员已接受顺路加带：" + addOn.getTitle(), "SYSTEM");
        notificationService.notifyUser(order.getRequesterId(), "顺路加带已接受", "订单《" + order.getTitle() + "》的加带请求已接受，追加费用已冻结。", "WALLET", "ORDER", order.getId());
    }

    private void rejectAddOn(ErrandOrder order, OrderAddOnRequest addOn, Long runnerId) {
        addOn.setStatus("REJECTED");
        addOn.setHandledAt(LocalDateTime.now());
        addOnRequestMapper.updateById(addOn);
        insertMessage(order.getId(), runnerId, order.getRequesterId(), "跑腿员已拒绝顺路加带：" + addOn.getTitle(), "SYSTEM");
        notificationService.notifyUser(order.getRequesterId(), "顺路加带被拒绝", "订单《" + order.getTitle() + "》的加带请求已被跑腿员拒绝。", "ORDER", "ORDER", order.getId());
    }

    private OrderAddOnRequestVO cancelAddOn(ErrandOrder order, OrderAddOnRequest addOn, SysUser operator) {
        if (!operator.getId().equals(addOn.getRequesterId())) {
            throw new BusinessException("只有加带请求发起人可以取消");
        }
        if (!"PENDING".equals(addOn.getStatus())) {
            throw new BusinessException("已处理的加带请求不能取消");
        }
        addOn.setStatus("CANCELED");
        addOn.setHandledAt(LocalDateTime.now());
        addOnRequestMapper.updateById(addOn);
        insertMessage(order.getId(), operator.getId(), order.getRunnerId(), "学生已取消顺路加带：" + addOn.getTitle(), "SYSTEM");
        return OrderAddOnRequestVO.from(addOn);
    }

    private OrderMessage insertMessage(Long orderId, Long senderId, Long receiverId, String content, String messageType) {
        OrderMessage message = new OrderMessage();
        message.setOrderId(orderId);
        message.setSenderId(senderId);
        message.setReceiverId(receiverId);
        message.setContent(content);
        message.setMessageType(messageType);
        message.setIsRead(0);
        message.setCreatedAt(LocalDateTime.now());
        orderMessageMapper.insert(message);
        return message;
    }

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

    private String normalizeMessageType(String type) {
        if (!StringUtils.hasText(type)) return "TEXT";
        String normalized = type.trim().toUpperCase(Locale.ROOT);
        if (!"TEXT".equals(normalized) && !"QUICK".equals(normalized)) {
            throw new BusinessException("消息类型仅支持 TEXT 或 QUICK");
        }
        return normalized;
    }

    private void ensureChatCreated(ErrandOrder order) {
        if (order.getRunnerId() == null || "PENDING".equals(order.getStatus())) {
            throw new BusinessException("订单接单后才开放双方聊天");
        }
    }

    private void ensureActiveOrder(ErrandOrder order, String message) {
        if (!ACTIVE_LOCATION_STATUSES.contains(order.getStatus())) {
            throw new BusinessException(message);
        }
    }

    private void assertCanView(ErrandOrder order, SysUser user) {
        if ("ADMIN".equals(user.getRole())) return;
        if (isRequester(order, user.getId()) || isRunner(order, user.getId())) return;
        throw new BusinessException("无权查看该订单协作信息");
    }

    private boolean isRequester(ErrandOrder order, Long userId) {
        return userId != null && userId.equals(order.getRequesterId());
    }

    private boolean isRunner(ErrandOrder order, Long userId) {
        return userId != null && order.getRunnerId() != null && userId.equals(order.getRunnerId());
    }

    private ErrandOrder lockOrder(Long orderId) {
        ErrandOrder order = orderMapper.selectForUpdate(orderId);
        if (order == null) throw new BusinessException("订单不存在");
        return order;
    }

    private ErrandOrder requireOrder(Long orderId) {
        ErrandOrder order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException("订单不存在");
        return order;
    }

    private OrderAddOnRequest requireAddOn(Long addOnId, Long orderId) {
        OrderAddOnRequest addOn = addOnRequestMapper.selectById(addOnId);
        if (addOn == null || !orderId.equals(addOn.getOrderId())) {
            throw new BusinessException("顺路加带请求不存在");
        }
        return addOn;
    }

    private SysUser requireUser(Long userId) {
        if (userId == null) throw new BusinessException("缺少当前用户");
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException("用户不存在");
        return user;
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    private BigDecimal defaultIfNull(BigDecimal value, BigDecimal fallback) {
        return value == null ? fallback : value;
    }

    private boolean validCoordinate(BigDecimal latitude, BigDecimal longitude) {
        if (latitude == null || longitude == null) return false;
        return latitude.compareTo(BigDecimal.valueOf(-90)) >= 0
                && latitude.compareTo(BigDecimal.valueOf(90)) <= 0
                && longitude.compareTo(BigDecimal.valueOf(-180)) >= 0
                && longitude.compareTo(BigDecimal.valueOf(180)) <= 0
                && latitude.compareTo(ZERO) != 0
                && longitude.compareTo(ZERO) != 0;
    }

    private BigDecimal calculateAddOnFee(OrderAddOnCreateRequest request, boolean flexibleRoute) {
        BigDecimal fee = BigDecimal.valueOf(flexibleRoute ? 1.0 : 2.0);
        String text = ((request.getTitle() == null ? "" : request.getTitle()) + " "
                + (request.getContent() == null ? "" : request.getContent())).toLowerCase(Locale.ROOT);
        if (containsAny(text, "milk", "tea", "drink", "coffee", "奶茶", "饮料", "咖啡", "水", "餐", "饭")) {
            fee = fee.add(BigDecimal.valueOf(1.0));
        }
        if (containsAny(text, "heavy", "large", "fragile", "重", "大件", "多件", "易碎", "两", "2", "三", "3")) {
            fee = fee.add(BigDecimal.valueOf(1.0));
        }
        return fee.min(BigDecimal.valueOf(20.0));
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    private boolean sharesMainEndpoint(ErrandOrder order, String pickupAddress, String deliveryAddress) {
        return samePlace(pickupAddress, order.getPickupAddress())
                || samePlace(pickupAddress, order.getDeliveryAddress())
                || samePlace(deliveryAddress, order.getPickupAddress())
                || samePlace(deliveryAddress, order.getDeliveryAddress());
    }

    private boolean samePlace(String left, String right) {
        String a = normalizePlace(left);
        String b = normalizePlace(right);
        if (!StringUtils.hasText(a) || !StringUtils.hasText(b)) return false;
        if (a.equals(b)) return true;
        int minLength = Math.min(a.length(), b.length());
        return minLength >= 6 && (a.contains(b) || b.contains(a));
    }

    private String normalizePlace(String value) {
        if (!StringUtils.hasText(value)) return "";
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[\\s,，。.;；:：()（）\\-_/\\\\]+", "");
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) return null;
        return value.trim();
    }

    private String appendTag(String rawTags, String tag) {
        List<String> tags = new ArrayList<>();
        if (StringUtils.hasText(rawTags)) {
            for (String item : rawTags.split(",")) {
                String trimmed = item.trim();
                if (StringUtils.hasText(trimmed) && !tags.contains(trimmed)) {
                    tags.add(trimmed);
                }
            }
        }
        if (!tags.contains(tag)) tags.add(tag);
        return String.join(",", tags);
    }

    private String appendRemark(String rawRemark, String extra) {
        if (!StringUtils.hasText(rawRemark)) return extra;
        if (rawRemark.contains(extra)) return rawRemark;
        return rawRemark.trim() + "；" + extra;
    }
}
