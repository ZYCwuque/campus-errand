package com.example.campuserrand.vo;

import com.example.campuserrand.entity.RunnerLocation;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class RunnerLocationVO {
    private Long id;
    private Long orderId;
    private Long runnerId;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private BigDecimal accuracy;
    private String source;
    private LocalDateTime lastReportTime;
    private LocalDateTime updatedAt;

    public static RunnerLocationVO from(RunnerLocation location) {
        if (location == null) return null;
        RunnerLocationVO vo = new RunnerLocationVO();
        vo.setId(location.getId());
        vo.setOrderId(location.getOrderId());
        vo.setRunnerId(location.getRunnerId());
        vo.setLatitude(location.getLatitude());
        vo.setLongitude(location.getLongitude());
        vo.setAccuracy(location.getAccuracy());
        vo.setSource(location.getSource());
        vo.setLastReportTime(location.getLastReportTime());
        vo.setUpdatedAt(location.getUpdatedAt());
        return vo;
    }
}
