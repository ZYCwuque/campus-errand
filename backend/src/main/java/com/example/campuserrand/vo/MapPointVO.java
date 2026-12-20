package com.example.campuserrand.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MapPointVO {
    private BigDecimal latitude;
    private BigDecimal longitude;
}
