package com.example.campuserrand.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class MapGeocodeVO {
    private String formattedAddress;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String provider;
}
