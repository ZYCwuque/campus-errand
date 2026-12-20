package com.example.campuserrand.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campuserrand.dto.DisputeRequest;
import com.example.campuserrand.dto.OrderActionRequest;
import com.example.campuserrand.dto.OrderCreateRequest;
import com.example.campuserrand.dto.RatingRequest;
import com.example.campuserrand.dto.RewardSuggestionRequest;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.vo.RewardSuggestionVO;

/**
 * 订单业务服务。
 *
 * 负责订单查询、发布、接单、状态流转、评价、投诉、超时处理和费用建议。
 * 权限校验、钱包变动、信用分、通知、操作日志等关键副作用也在实现类中统一协调。
 */
public interface OrderService {
    /**
     * 分页查询订单列表。
     *
     * 学生、跑腿员、管理员会传入不同过滤条件；任务大厅也复用该方法完成地点、标签、加急筛选。
     */
    IPage<ErrandOrder> pageOrders(
            Integer page,
            Integer size,
            String status,
            Long requesterId,
            Long runnerId,
            Integer isTimeout,
            Integer urgent,
            String tag,
            Long pickupLocationId,
            Long deliveryLocationId,
            String area,
            String locationType,
            String keyword
    );

    /**
     * 查询订单详情，并在实现层根据当前用户身份处理敏感信息展示。
     */
    ErrandOrder getOrder(Long id);

    /**
     * 创建订单。
     *
     * 发布者必须来自当前登录学生，不能信任请求体中的 requesterId。
     */
    ErrandOrder createOrder(OrderCreateRequest request);

    /**
     * 跑腿员接单。
     *
     * 接单前必须经过跑腿员资格、订单状态和“不能接自己订单”等规则校验。
     */
    ErrandOrder acceptOrder(Long id, OrderActionRequest request);

    /**
     * 修改订单状态，例如取件、送达、确认完成、取消等。
     */
    ErrandOrder changeStatus(Long id, String nextStatus, OrderActionRequest request);

    /**
     * 添加状态备注，用于轻量沟通而不改变订单真实状态。
     */
    void addStatusNote(Long id, OrderActionRequest request);

    /**
     * 对完成订单进行评价。
     */
    void rateOrder(Long id, RatingRequest request);

    /**
     * 对订单发起投诉。
     */
    void disputeOrder(Long id, DisputeRequest request);

    /**
     * 定时任务触发的单个订单超时处理。
     */
    void handleTimeoutOrder(Long orderId);

    /**
     * 根据任务复杂度和地点区域估算建议报酬。
     */
    RewardSuggestionVO suggestReward(RewardSuggestionRequest request);
}
