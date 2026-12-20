package com.example.campuserrand.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.DisputeRequest;
import com.example.campuserrand.dto.OrderActionRequest;
import com.example.campuserrand.dto.OrderCreateRequest;
import com.example.campuserrand.dto.RatingRequest;
import com.example.campuserrand.dto.RewardSuggestionRequest;
import com.example.campuserrand.entity.CampusLocation;
import com.example.campuserrand.entity.Dispute;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderAttachment;
import com.example.campuserrand.entity.OrderStatusLog;
import com.example.campuserrand.entity.Rating;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.CampusLocationMapper;
import com.example.campuserrand.mapper.DisputeMapper;
import com.example.campuserrand.mapper.OrderStatusLogMapper;
import com.example.campuserrand.mapper.RatingMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.OrderAttachmentService;
import com.example.campuserrand.service.OrderService;
import com.example.campuserrand.vo.RewardSuggestionVO;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 订单业务控制器。
 *
 * 这里是前端任务大厅、我的任务、订单详情、评价、投诉、附件上传等功能的统一入口。
 * 注意：所有涉及“当前操作者”的接口都会优先使用 JWT 过滤器写入的 X-User-Id，
 * 再把它覆盖到请求对象中，避免前端伪造 operatorId/fromUserId/requesterId。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;
    private final RatingMapper ratingMapper;
    private final DisputeMapper disputeMapper;
    private final OrderStatusLogMapper statusLogMapper;
    private final SysUserMapper userMapper;
    private final OrderAttachmentService orderAttachmentService;
    private final CampusLocationMapper campusLocationMapper;

    public OrderController(OrderService orderService,
                           RatingMapper ratingMapper,
                           DisputeMapper disputeMapper,
                           OrderStatusLogMapper statusLogMapper,
                           SysUserMapper userMapper,
                           OrderAttachmentService orderAttachmentService,
                           CampusLocationMapper campusLocationMapper) {
        this.orderService = orderService;
        this.ratingMapper = ratingMapper;
        this.disputeMapper = disputeMapper;
        this.statusLogMapper = statusLogMapper;
        this.userMapper = userMapper;
        this.orderAttachmentService = orderAttachmentService;
        this.campusLocationMapper = campusLocationMapper;
    }

    /**
     * 订单列表接口。
     *
     * 支持任务大厅筛选、我的任务筛选、加急/标签/地点筛选。
     */
    @GetMapping
    public ApiResponse<IPage<ErrandOrder>> page(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) Long requesterId,
                                                @RequestParam(required = false) Long runnerId,
                                                @RequestParam(required = false) Integer isTimeout,
                                                @RequestParam(required = false) Integer urgent,
                                                @RequestParam(required = false) String tag,
                                                @RequestParam(required = false) Long pickupLocationId,
                                                @RequestParam(required = false) Long deliveryLocationId,
                                                @RequestParam(required = false) String area,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String locationType) {
        IPage<ErrandOrder> result = orderService.pageOrders(page, size, status, requesterId, runnerId, isTimeout, urgent, tag, pickupLocationId, deliveryLocationId, area, locationType, keyword);
        List<ErrandOrder> masked = result.getRecords().stream().map(this::copyOrder).collect(Collectors.toList());
        Page<ErrandOrder> responsePage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        responsePage.setRecords(masked);
        return ApiResponse.ok(responsePage);
    }

    /**
     * 订单详情接口。
     *
     * 详情页会先校验当前用户是否为订单相关方或管理员。
     */
    @GetMapping("/{id}")
    public ApiResponse<ErrandOrder> detail(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                           @PathVariable Long id) {
        ErrandOrder order = orderService.getOrder(id);
        assertCanViewOrder(order, currentUserId);
        ErrandOrder masked = copyOrder(order);
        return ApiResponse.ok(masked);
    }

    /**
     * 学生发布订单。
     *
     * requesterId 由当前登录用户强制写入，不信任请求体中的同名字段。
     */
    @PostMapping
    public ApiResponse<ErrandOrder> create(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                           @Validated @RequestBody OrderCreateRequest request) {
        request.setRequesterId(requireCurrentUserId(currentUserId));
        return ApiResponse.ok(orderService.createOrder(request));
    }

    /**
     * 费用建议接口。
     *
     * 根据任务类型、预计耗时、加急、标签、校园地点区域等因素返回建议报酬和计算明细。
     */
    @PostMapping("/reward-suggestion")
    public ApiResponse<RewardSuggestionVO> rewardSuggestion(@RequestBody RewardSuggestionRequest request) {
        return ApiResponse.ok(orderService.suggestReward(request));
    }

    /**
     * 跑腿员接单。
     *
     * operatorId 由 token 覆盖，真正的接单资格校验在 OrderService 和 RunnerEligibilityService 中完成。
     */
    @PostMapping("/{id}/accept")
    public ApiResponse<ErrandOrder> accept(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                           @PathVariable Long id, @Validated @RequestBody OrderActionRequest request) {
        request.setOperatorId(requireCurrentUserId(currentUserId));
        return ApiResponse.ok(orderService.acceptOrder(id, request));
    }

    /**
     * 跑腿员标记已取件。只有已接单跑腿员本人能操作。
     */
    @PostMapping("/{id}/pickup")
    public ApiResponse<ErrandOrder> pickup(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                           @PathVariable Long id, @Validated @RequestBody OrderActionRequest request) {
        request.setOperatorId(requireCurrentUserId(currentUserId));
        return ApiResponse.ok(orderService.changeStatus(id, "PICKED_UP", request));
    }

    /**
     * 跑腿员标记已送达。服务层会校验订单状态和操作者权限。
     */
    @PostMapping("/{id}/deliver")
    public ApiResponse<ErrandOrder> deliver(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                            @PathVariable Long id, @Validated @RequestBody OrderActionRequest request) {
        request.setOperatorId(requireCurrentUserId(currentUserId));
        return ApiResponse.ok(orderService.changeStatus(id, "DELIVERED", request));
    }

    /**
     * 学生确认完成。只有订单发布者本人能完成结算。
     */
    @PostMapping("/{id}/complete")
    public ApiResponse<ErrandOrder> complete(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                             @PathVariable Long id, @Validated @RequestBody OrderActionRequest request) {
        request.setOperatorId(requireCurrentUserId(currentUserId));
        return ApiResponse.ok(orderService.changeStatus(id, "COMPLETED", request));
    }

    /**
     * 轻量沟通：跑腿员写入快捷状态备注，学生可在订单时间线中看到。
     */
    @PostMapping("/{id}/status-note")
    public ApiResponse<Void> statusNote(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                        @PathVariable Long id,
                                        @Validated @RequestBody OrderActionRequest request) {
        request.setOperatorId(requireCurrentUserId(currentUserId));
        orderService.addStatusNote(id, request);
        return ApiResponse.ok();
    }

    /**
     * 取消订单。不同状态下的取消规则、退款、信用分扣减由服务层统一处理。
     */
    @PostMapping("/{id}/cancel")
    public ApiResponse<ErrandOrder> cancel(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                           @PathVariable Long id, @Validated @RequestBody OrderActionRequest request) {
        request.setOperatorId(requireCurrentUserId(currentUserId));
        return ApiResponse.ok(orderService.changeStatus(id, "CANCELED", request));
    }

    /**
     * 订单评价。fromUserId 由当前登录用户覆盖，防止伪造他人评价。
     */
    @PostMapping("/{id}/ratings")
    public ApiResponse<Void> rate(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                  @PathVariable Long id, @Validated @RequestBody RatingRequest request) {
        request.setFromUserId(requireCurrentUserId(currentUserId));
        orderService.rateOrder(id, request);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/ratings")
    public ApiResponse<List<Rating>> ratings(@PathVariable Long id) {
        return ApiResponse.ok(ratingMapper.selectList(
                new LambdaQueryWrapper<Rating>()
                        .eq(Rating::getOrderId, id)
                        .orderByDesc(Rating::getCreateTime)
        ));
    }

    /**
     * 发起投诉。initiatorId 由当前登录用户覆盖，服务层还会校验投诉人必须是订单相关方。
     */
    @PostMapping("/{id}/disputes")
    public ApiResponse<Void> dispute(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                     @PathVariable Long id, @Validated @RequestBody DisputeRequest request) {
        request.setInitiatorId(requireCurrentUserId(currentUserId));
        orderService.disputeOrder(id, request);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/disputes")
    public ApiResponse<List<Dispute>> disputes(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                               @PathVariable Long id) {
        ErrandOrder order = orderService.getOrder(id);
        assertCanViewOrder(order, currentUserId);
        return ApiResponse.ok(disputeMapper.selectList(
                new LambdaQueryWrapper<Dispute>()
                        .eq(Dispute::getOrderId, id)
                        .orderByDesc(Dispute::getCreateTime)
        ));
    }

    /**
     * 查询订单状态轨迹。时间线也是投诉处理和答辩演示的重要证据链。
     */
    @GetMapping("/{id}/logs")
    public ApiResponse<List<OrderStatusLog>> logs(@RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
                                                  @PathVariable Long id) {
        ErrandOrder order = orderService.getOrder(id);
        assertCanViewOrder(order, currentUserId);
        return ApiResponse.ok(statusLogMapper.selectList(
                new LambdaQueryWrapper<OrderStatusLog>()
                        .eq(OrderStatusLog::getOrderId, id)
                        .orderByAsc(OrderStatusLog::getCreateTime)
        ));
    }

    /**
     * 上传订单图片凭证。文件类型、大小、订单关系权限都在 OrderAttachmentService 中校验。
     */
    @PostMapping("/{orderId}/attachments")
    public ApiResponse<OrderAttachment> uploadAttachment(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId,
            @RequestParam String type,
            @RequestParam("file") MultipartFile file
    ) {
        return ApiResponse.ok(orderAttachmentService.upload(orderId, currentUserId, type, file));
    }

    @GetMapping("/{orderId}/attachments")
    public ApiResponse<List<OrderAttachment>> listAttachments(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId
    ) {
        return ApiResponse.ok(orderAttachmentService.listByOrder(orderId, currentUserId));
    }

    /**
     * 通过后端受控接口读取图片内容，避免直接暴露本地 uploads 路径。
     */
    @GetMapping("/{orderId}/attachments/{attachmentId}/content")
    public ResponseEntity<Resource> attachmentContent(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId,
            @PathVariable Long attachmentId
    ) {
        List<OrderAttachment> list = orderAttachmentService.listByOrder(orderId, currentUserId);
        OrderAttachment target = list.stream()
                .filter(item -> attachmentId.equals(item.getId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("附件不存在"));
        Resource resource = orderAttachmentService.loadAttachmentContent(orderId, attachmentId, currentUserId);
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            mediaType = MediaType.parseMediaType(target.getContentType());
        } catch (Exception ignored) {
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(resource);
    }

    private void assertCanViewOrder(ErrandOrder order, Long currentUserId) {
        Long userId = requireCurrentUserId(currentUserId);
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BusinessException("用户不存在");
        if ("ADMIN".equals(user.getRole())) return;
        boolean isRequester = userId.equals(order.getRequesterId());
        boolean isRunner = order.getRunnerId() != null && userId.equals(order.getRunnerId());
        if ("PENDING".equals(order.getStatus()) || isRequester || isRunner) return;
        throw new BusinessException("无权查看该订单详情");
    }

    private Long requireCurrentUserId(Long currentUserId) {
        if (currentUserId == null) throw new BusinessException("缺少当前用户");
        return currentUserId;
    }

    private ErrandOrder copyOrder(ErrandOrder source) {
        ErrandOrder target = new ErrandOrder();
        target.setId(source.getId());
        target.setOrderNo(source.getOrderNo());
        target.setRequesterId(source.getRequesterId());
        target.setRunnerId(source.getRunnerId());
        target.setType(source.getType());
        target.setTitle(source.getTitle());
        target.setPickupLocationId(source.getPickupLocationId());
        target.setPickupAddress(source.getPickupAddress());
        target.setPickupLatitude(source.getPickupLatitude());
        target.setPickupLongitude(source.getPickupLongitude());
        target.setDeliveryLocationId(source.getDeliveryLocationId());
        target.setDeliveryAddress(source.getDeliveryAddress());
        target.setDeliveryLatitude(source.getDeliveryLatitude());
        target.setDeliveryLongitude(source.getDeliveryLongitude());
        target.setItemDesc(source.getItemDesc());
        target.setFee(source.getFee());
        target.setSuggestedReward(source.getSuggestedReward());
        target.setEstimatedMinutes(source.getEstimatedMinutes());
        target.setDeadline(source.getDeadline());
        target.setStatus(source.getStatus());
        target.setRemark(source.getRemark());
        target.setIsUrgent(source.getIsUrgent());
        target.setTags(source.getTags());
        target.setIsTimeout(source.getIsTimeout());
        target.setTimeoutAt(source.getTimeoutAt());
        target.setTimeoutReason(source.getTimeoutReason());
        target.setCancelReason(source.getCancelReason());
        target.setCancelBy(source.getCancelBy());
        target.setCancelRole(source.getCancelRole());
        target.setCancelAt(source.getCancelAt());
        target.setLastStatusTime(source.getLastStatusTime());
        target.setCreateTime(source.getCreateTime());
        target.setUpdateTime(source.getUpdateTime());
        fillLocationMeta(target);
        return target;
    }

    private void fillLocationMeta(ErrandOrder order) {
        if (order.getPickupLocationId() != null) {
            CampusLocation pickup = campusLocationMapper.selectById(order.getPickupLocationId());
            if (pickup != null) {
                order.setPickupLocationName(pickup.getName());
                order.setPickupLocationType(pickup.getType());
                order.setPickupLocationArea(pickup.getArea());
            }
        }
        if (order.getDeliveryLocationId() != null) {
            CampusLocation delivery = campusLocationMapper.selectById(order.getDeliveryLocationId());
            if (delivery != null) {
                order.setDeliveryLocationName(delivery.getName());
                order.setDeliveryLocationType(delivery.getType());
                order.setDeliveryLocationArea(delivery.getArea());
            }
        }
    }
}
