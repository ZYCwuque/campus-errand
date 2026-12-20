package com.example.campuserrand.controller;

import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.entity.CampusLocation;
import com.example.campuserrand.service.CampusLocationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 普通用户校园地点查询接口。
 *
 * 学生发布任务和跑腿员筛选任务会使用启用状态的地点；禁用地点只保留历史订单展示能力。
 */
@RestController
@RequestMapping("/api/locations")
public class CampusLocationController {
    private final CampusLocationService campusLocationService;

    public CampusLocationController(CampusLocationService campusLocationService) {
        this.campusLocationService = campusLocationService;
    }

    @GetMapping
    public ApiResponse<List<CampusLocation>> list() {
        return ApiResponse.ok(campusLocationService.listAll());
    }

    @GetMapping("/enabled")
    public ApiResponse<List<CampusLocation>> enabled() {
        return ApiResponse.ok(campusLocationService.listEnabled());
    }
}
