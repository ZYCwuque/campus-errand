package com.example.campuserrand.controller;

import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.security.CurrentUserContext;
import com.example.campuserrand.service.OrderService;
import com.example.campuserrand.service.RunnerEligibilityService;
import com.example.campuserrand.vo.RunnerEligibilityVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 跑腿员专属接口。
 *
 * 当前主要提供接单资格查询，前端任务大厅会根据结果展示是否可接单及原因。
 */
@RestController
@RequestMapping("/api/runners")
public class RunnerController {
    private final RunnerEligibilityService runnerEligibilityService;
    private final OrderService orderService;

    public RunnerController(RunnerEligibilityService runnerEligibilityService, OrderService orderService) {
        this.runnerEligibilityService = runnerEligibilityService;
        this.orderService = orderService;
    }

    @GetMapping("/me/eligibility")
    public ApiResponse<RunnerEligibilityVO> myEligibility() {
        return ApiResponse.ok(runnerEligibilityService.checkEligibility(CurrentUserContext.requireCurrentUserId()));
    }

    @GetMapping("/me/orders/{orderId}/eligibility")
    public ApiResponse<RunnerEligibilityVO> myOrderEligibility(@PathVariable Long orderId,
                                                               @RequestParam(required = false) BigDecimal runnerLatitude,
                                                               @RequestParam(required = false) BigDecimal runnerLongitude) {
        return ApiResponse.ok(runnerEligibilityService.checkEligibilityForOrder(
                CurrentUserContext.requireCurrentUserId(),
                orderService.getOrder(orderId),
                runnerLatitude,
                runnerLongitude
        ));
    }
}
