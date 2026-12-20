package com.example.campuserrand.vo;

import com.example.campuserrand.entity.OrderAddOnRequest;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class OrderAddOnRequestVO {
    private Long id;
    private Long orderId;
    private Long requesterId;
    private Long runnerId;
    private String title;
    private String content;
    private String pickupAddress;
    private BigDecimal pickupLatitude;
    private BigDecimal pickupLongitude;
    private String deliveryAddress;
    private BigDecimal deliveryLatitude;
    private BigDecimal deliveryLongitude;
    private BigDecimal extraFee;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;

    public static OrderAddOnRequestVO from(OrderAddOnRequest request) {
        OrderAddOnRequestVO vo = new OrderAddOnRequestVO();
        vo.setId(request.getId());
        vo.setOrderId(request.getOrderId());
        vo.setRequesterId(request.getRequesterId());
        vo.setRunnerId(request.getRunnerId());
        vo.setTitle(request.getTitle());
        vo.setContent(request.getContent());
        vo.setPickupAddress(request.getPickupAddress());
        vo.setPickupLatitude(request.getPickupLatitude());
        vo.setPickupLongitude(request.getPickupLongitude());
        vo.setDeliveryAddress(request.getDeliveryAddress());
        vo.setDeliveryLatitude(request.getDeliveryLatitude());
        vo.setDeliveryLongitude(request.getDeliveryLongitude());
        vo.setExtraFee(request.getExtraFee());
        vo.setStatus(request.getStatus());
        vo.setCreatedAt(request.getCreatedAt());
        vo.setHandledAt(request.getHandledAt());
        return vo;
    }
}
