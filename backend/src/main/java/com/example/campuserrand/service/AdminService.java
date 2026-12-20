package com.example.campuserrand.service;

import java.util.Map;
import java.util.List;

/**
 * 管理员统计服务。
 *
 * 聚合用户、订单、投诉、钱包等数据，为后台概览和 ECharts 图表提供数据源。
 */
public interface AdminService {
    Map<String, Object> dashboard();

    List<Map<String, Object>> orderTrend(int days);

    List<Map<String, Object>> taskTypeStats();

    List<Map<String, Object>> orderStatusStats();

    List<Map<String, Object>> disputeStatusStats();

    List<Map<String, Object>> runnerRanking(int limit);

    List<Map<String, Object>> walletFlow(int days);
}
