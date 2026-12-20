package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.campuserrand.entity.Dispute;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.Rating;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.entity.WalletTransaction;
import com.example.campuserrand.mapper.DisputeMapper;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.mapper.RatingMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.mapper.WalletTransactionMapper;
import com.example.campuserrand.service.AdminService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员统计服务。
 *
 * 将用户、订单、投诉、评价、钱包流水等表中的数据加工成后台卡片和 ECharts 图表需要的结构。
 */
@Service
public class AdminServiceImpl implements AdminService {
    private final SysUserMapper userMapper;
    private final ErrandOrderMapper orderMapper;
    private final DisputeMapper disputeMapper;
    private final RatingMapper ratingMapper;
    private final WalletTransactionMapper walletTransactionMapper;

    public AdminServiceImpl(SysUserMapper userMapper,
                            ErrandOrderMapper orderMapper,
                            DisputeMapper disputeMapper,
                            RatingMapper ratingMapper,
                            WalletTransactionMapper walletTransactionMapper) {
        this.userMapper = userMapper;
        this.orderMapper = orderMapper;
        this.disputeMapper = disputeMapper;
        this.ratingMapper = ratingMapper;
        this.walletTransactionMapper = walletTransactionMapper;
    }

    @Override
    public Map<String, Object> dashboard() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userCount", userMapper.selectCount(new LambdaQueryWrapper<SysUser>().ne(SysUser::getRole, "ADMIN")));
        data.put("orderCount", orderMapper.selectCount(new LambdaQueryWrapper<ErrandOrder>()));
        data.put("pendingOrderCount", orderMapper.selectCount(new LambdaQueryWrapper<ErrandOrder>().eq(ErrandOrder::getStatus, "PENDING")));
        data.put("completedOrderCount", orderMapper.selectCount(new LambdaQueryWrapper<ErrandOrder>().eq(ErrandOrder::getStatus, "COMPLETED")));
        data.put("disputeCount", disputeMapper.selectCount(new LambdaQueryWrapper<Dispute>().eq(Dispute::getStatus, "PENDING")));
        data.put("timeoutOrderCount", orderMapper.selectCount(new LambdaQueryWrapper<ErrandOrder>().eq(ErrandOrder::getIsTimeout, 1)));
        return data;
    }

    @Override
    public List<Map<String, Object>> orderTrend(int days) {
        int range = Math.max(days, 1);
        LocalDate start = LocalDate.now().minusDays(range - 1L);
        List<Map<String, Object>> rows = orderMapper.selectMaps(new QueryWrapper<ErrandOrder>()
                .select("DATE(create_time) as d", "COUNT(*) as c")
                .ge("create_time", start.atStartOfDay())
                .groupBy("DATE(create_time)")
                .orderByAsc("d"));
        Map<String, Long> countByDate = new HashMap<>();
        for (Map<String, Object> row : rows) {
            countByDate.put(String.valueOf(row.get("d")), ((Number) row.get("c")).longValue());
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < range; i++) {
            LocalDate d = start.plusDays(i);
            result.add(Map.of("date", d.toString(), "count", countByDate.getOrDefault(d.toString(), 0L)));
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> taskTypeStats() {
        List<Map<String, Object>> rows = orderMapper.selectMaps(new QueryWrapper<ErrandOrder>()
                .select("type as name", "COUNT(*) as value")
                .groupBy("type")
                .orderByDesc("value"));
        return normalizeNameValue(rows);
    }

    @Override
    public List<Map<String, Object>> orderStatusStats() {
        List<Map<String, Object>> rows = orderMapper.selectMaps(new QueryWrapper<ErrandOrder>()
                .select("status as name", "COUNT(*) as value")
                .groupBy("status")
                .orderByDesc("value"));
        return normalizeNameValue(rows);
    }

    @Override
    public List<Map<String, Object>> disputeStatusStats() {
        List<Map<String, Object>> rows = disputeMapper.selectMaps(new QueryWrapper<Dispute>()
                .select("status as name", "COUNT(*) as value")
                .groupBy("status")
                .orderByDesc("value"));
        return normalizeNameValue(rows);
    }

    @Override
    public List<Map<String, Object>> runnerRanking(int limit) {
        int size = Math.max(limit, 1);
        List<Map<String, Object>> rows = orderMapper.selectMaps(new QueryWrapper<ErrandOrder>()
                .select("runner_id as runnerId", "COUNT(*) as completedCount")
                .eq("status", "COMPLETED")
                .isNotNull("runner_id")
                .groupBy("runner_id")
                .orderByDesc("completedCount")
                .last("LIMIT " + size));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Long runnerId = ((Number) row.get("runnerId")).longValue();
            long completedCount = ((Number) row.get("completedCount")).longValue();
            SysUser runner = userMapper.selectById(runnerId);
            if (runner == null) continue;
            Map<String, Object> avgMap = ratingMapper.selectMaps(new QueryWrapper<Rating>()
                    .select("AVG(score) as avgScore")
                    .eq("to_user_id", runnerId))
                    .stream()
                    .findFirst()
                    .orElseGet(HashMap::new);
            Object avgScoreObj = avgMap.get("avgScore");
            double avgScore = avgScoreObj == null ? 0.0 : ((Number) avgScoreObj).doubleValue();
            result.add(Map.of(
                    "runnerId", runnerId,
                    "username", runner.getUsername(),
                    "nickname", runner.getNickname(),
                    "completedCount", completedCount,
                    "avgRating", Math.round(avgScore * 100.0) / 100.0,
                    "creditScore", runner.getCreditScore() == null ? 0 : runner.getCreditScore()
            ));
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> walletFlow(int days) {
        int range = Math.max(days, 1);
        LocalDate start = LocalDate.now().minusDays(range - 1L);
        List<Map<String, Object>> rows = walletTransactionMapper.selectMaps(new QueryWrapper<WalletTransaction>()
                .select("DATE(create_time) as d", "type", "SUM(amount) as amt")
                .ge("create_time", start.atStartOfDay())
                .groupBy("DATE(create_time)", "type")
                .orderByAsc("d"));
        Map<String, BigDecimal> incomeByDate = new HashMap<>();
        Map<String, BigDecimal> expenseByDate = new HashMap<>();
        for (Map<String, Object> row : rows) {
            String date = String.valueOf(row.get("d"));
            String type = String.valueOf(row.get("type"));
            BigDecimal amt = new BigDecimal(String.valueOf(row.get("amt")));
            boolean income = "RECHARGE".equals(type) || "REFUND".equals(type) || "SETTLEMENT".equals(type);
            Map<String, BigDecimal> target = income ? incomeByDate : expenseByDate;
            target.put(date, target.getOrDefault(date, BigDecimal.ZERO).add(income ? amt.abs() : amt.abs()));
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < range; i++) {
            String date = start.plusDays(i).toString();
            result.add(Map.of(
                    "date", date,
                    "income", incomeByDate.getOrDefault(date, BigDecimal.ZERO),
                    "expense", expenseByDate.getOrDefault(date, BigDecimal.ZERO)
            ));
        }
        return result;
    }

    private List<Map<String, Object>> normalizeNameValue(List<Map<String, Object>> rows) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            result.add(Map.of(
                    "name", String.valueOf(row.get("name")),
                    "value", ((Number) row.get("value")).longValue()
            ));
        }
        return result;
    }
}
