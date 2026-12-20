package com.example.campuserrand.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.OrderAddOnCreateRequest;
import com.example.campuserrand.dto.OrderAddOnHandleRequest;
import com.example.campuserrand.dto.OrderMessageRequest;
import com.example.campuserrand.dto.RunnerLocationRequest;
import com.example.campuserrand.service.OrderCollaborationService;
import com.example.campuserrand.vo.OrderAddOnRequestVO;
import com.example.campuserrand.vo.OrderMessageVO;
import com.example.campuserrand.vo.RunnerLocationVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderCollaborationController {
    private final OrderCollaborationService collaborationService;

    public OrderCollaborationController(OrderCollaborationService collaborationService) {
        this.collaborationService = collaborationService;
    }

    @PostMapping("/{orderId}/runner-location")
    public ApiResponse<RunnerLocationVO> reportRunnerLocation(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId,
            @Validated @RequestBody RunnerLocationRequest request
    ) {
        return ApiResponse.ok(collaborationService.reportRunnerLocation(orderId, requireCurrentUserId(currentUserId), request));
    }

    @GetMapping("/{orderId}/runner-location")
    public ApiResponse<RunnerLocationVO> getRunnerLocation(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId
    ) {
        return ApiResponse.ok(collaborationService.getRunnerLocation(orderId, requireCurrentUserId(currentUserId)));
    }

    @GetMapping("/{orderId}/messages")
    public ApiResponse<IPage<OrderMessageVO>> messages(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long afterId
    ) {
        return ApiResponse.ok(collaborationService.pageMessages(orderId, requireCurrentUserId(currentUserId), page, size, afterId));
    }

    @PostMapping("/{orderId}/messages")
    public ApiResponse<OrderMessageVO> sendMessage(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId,
            @Validated @RequestBody OrderMessageRequest request
    ) {
        return ApiResponse.ok(collaborationService.sendMessage(orderId, requireCurrentUserId(currentUserId), request));
    }

    @PostMapping("/{orderId}/messages/read")
    public ApiResponse<Void> readMessages(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId
    ) {
        collaborationService.markMessagesRead(orderId, requireCurrentUserId(currentUserId));
        return ApiResponse.ok();
    }

    @GetMapping("/{orderId}/add-ons")
    public ApiResponse<List<OrderAddOnRequestVO>> addOns(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId
    ) {
        return ApiResponse.ok(collaborationService.listAddOns(orderId, requireCurrentUserId(currentUserId)));
    }

    @PostMapping("/{orderId}/add-ons")
    public ApiResponse<OrderAddOnRequestVO> createAddOn(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId,
            @Validated @RequestBody OrderAddOnCreateRequest request
    ) {
        return ApiResponse.ok(collaborationService.createAddOn(orderId, requireCurrentUserId(currentUserId), request));
    }

    @PostMapping("/{orderId}/add-ons/{addOnId}/handle")
    public ApiResponse<OrderAddOnRequestVO> handleAddOn(
            @RequestHeader(value = "X-User-Id", required = false) Long currentUserId,
            @PathVariable Long orderId,
            @PathVariable Long addOnId,
            @Validated @RequestBody OrderAddOnHandleRequest request
    ) {
        return ApiResponse.ok(collaborationService.handleAddOn(orderId, addOnId, requireCurrentUserId(currentUserId), request));
    }

    private Long requireCurrentUserId(Long currentUserId) {
        if (currentUserId == null) throw new BusinessException("缺少当前用户");
        return currentUserId;
    }
}
