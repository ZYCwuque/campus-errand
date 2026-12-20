package com.example.campuserrand.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class MapRouteVO {
    private String provider;
    private String mode;
    private Integer distanceMeters;
    private Integer durationSeconds;
    private List<MapPointVO> points = new ArrayList<>();
}
