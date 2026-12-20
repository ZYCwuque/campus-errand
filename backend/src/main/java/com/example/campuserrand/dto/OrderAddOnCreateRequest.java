package com.example.campuserrand.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class OrderAddOnCreateRequest {
    @NotBlank
    @Size(max = 80)
    private String title;

    @NotBlank
    @Size(max = 500)
    private String content;

    @Size(max = 160)
    private String pickupAddress;

    private BigDecimal pickupLatitude;

    private BigDecimal pickupLongitude;

    @Size(max = 160)
    private String deliveryAddress;

    private BigDecimal deliveryLatitude;

    private BigDecimal deliveryLongitude;

    @DecimalMin(value = "0.0")
    @DecimalMax(value = "200.0")
    private BigDecimal extraFee;

    /**
     * true means the requester allows the runner to choose any convenient place
     * along the route. When false, at least one add-on endpoint must match the
     * main order pickup or delivery endpoint.
     */
    private Boolean flexibleRoute;
}
