package com.example.campuserrand.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.campuserrand.dto.OrderAddOnCreateRequest;
import com.example.campuserrand.dto.OrderAddOnHandleRequest;
import com.example.campuserrand.dto.OrderMessageRequest;
import com.example.campuserrand.dto.RunnerLocationRequest;
import com.example.campuserrand.vo.OrderAddOnRequestVO;
import com.example.campuserrand.vo.OrderMessageVO;
import com.example.campuserrand.vo.RunnerLocationVO;

import java.util.List;

/**
 * 订单协作能力：位置共享、订单聊天和顺路加带。
 */
public interface OrderCollaborationService {
    RunnerLocationVO reportRunnerLocation(Long orderId, Long currentUserId, RunnerLocationRequest request);

    RunnerLocationVO getRunnerLocation(Long orderId, Long currentUserId);

    IPage<OrderMessageVO> pageMessages(Long orderId, Long currentUserId, Integer page, Integer size, Long afterId);

    OrderMessageVO sendMessage(Long orderId, Long currentUserId, OrderMessageRequest request);

    void markMessagesRead(Long orderId, Long currentUserId);

    List<OrderAddOnRequestVO> listAddOns(Long orderId, Long currentUserId);

    OrderAddOnRequestVO createAddOn(Long orderId, Long currentUserId, OrderAddOnCreateRequest request);

    OrderAddOnRequestVO handleAddOn(Long orderId, Long addOnId, Long currentUserId, OrderAddOnHandleRequest request);
}
