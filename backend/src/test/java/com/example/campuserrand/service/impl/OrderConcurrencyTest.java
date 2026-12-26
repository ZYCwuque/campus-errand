package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.OrderActionRequest;
import com.example.campuserrand.dto.OrderCreateRequest;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.mapper.ErrandOrderMapper;
import com.example.campuserrand.service.CreditScoreService;
import com.example.campuserrand.service.NotificationService;
import com.example.campuserrand.service.OperationLogService;
import com.example.campuserrand.service.OrderService;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.session.SqlSessionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@SpringJUnitConfig
class OrderConcurrencyTest {
    @Configuration
    @EnableTransactionManagement
    @MapperScan(basePackageClasses = ErrandOrderMapper.class)
    @Import({OrderServiceImpl.class, RunnerEligibilityServiceImpl.class})
    static class TestConfig {
        @Bean
        DataSource dataSource() {
            // 不加载应用配置，环境变量也不能把测试重定向到 MySQL。
            JdbcDataSource source = new JdbcDataSource();
            source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000");
            new ResourceDatabasePopulator(new ClassPathResource("order-concurrency.sql")).execute(source);
            return source;
        }

        @Bean
        DataSourceTransactionManager transactionManager(DataSource source) {
            return new DataSourceTransactionManager(source);
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource source, ReadBarrier barrier) throws Exception {
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(source);
            factory.setPlugins(barrier);
            return factory.getObject();
        }

        @Bean ReadBarrier barrier() { return new ReadBarrier(); }
        @Bean JdbcTemplate jdbc(DataSource source) { return new JdbcTemplate(source); }
        @Bean CreditScoreService creditScore() { return mock(CreditScoreService.class); }
        @Bean NotificationService notifications() { return mock(NotificationService.class); }
        @Bean OperationLogService operations() { return mock(OperationLogService.class); }
    }

    // 在真实查询返回之后放行，确保所有并发事务都已读到原状态。
    @Intercepts(@Signature(type = Executor.class, method = "query",
            args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}))
    static class ReadBarrier implements Interceptor {
        volatile CountDownLatch reads;

        @Override
        public Object intercept(Invocation invocation) throws Throwable {
            Object result = invocation.proceed();
            CountDownLatch latch = reads;
            MappedStatement statement = (MappedStatement) invocation.getArgs()[0];
            if (latch != null && statement.getId().equals(ErrandOrderMapper.class.getName() + ".selectById")) {
                assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
                latch.countDown();
                assertThat(latch.await(10, TimeUnit.SECONDS)).as("所有事务已读取订单").isTrue();
            }
            return result;
        }
    }

    @Autowired OrderService orders;
    @Autowired JdbcTemplate jdbc;
    @Autowired ReadBarrier barrier;

    @BeforeEach
    void reset() {
        for (String table : List.of("order_status_log", "order_cancel_record", "wallet_transaction",
                "payment_record", "errand_order", "sys_user")) {
            jdbc.update("DELETE FROM " + table);
        }
        // 保留其他订单的冻结款，避免第二次扣款仅因冻结不足而意外失败。
        jdbc.update("""
                INSERT INTO sys_user(id, role, wallet_balance, frozen_amount) VALUES
                (1, 'STUDENT', 100, 20), (2, 'RUNNER', 10, 0), (3, 'RUNNER', 10, 0),
                (4, 'RUNNER', 10, 0), (5, 'ADMIN', 0, 0)
                """);
    }

    @Test
    void onlyOneRunnerCanAccept() throws Exception {
        long id = givenOrder("PENDING");
        List<ErrandOrder> winners = race(() -> orders.acceptOrder(id, action(2)),
                () -> orders.acceptOrder(id, action(3)), () -> orders.acceptOrder(id, action(4)));
        assertThat(winners).hasSize(1);
        ErrandOrder saved = orders.getOrder(id);
        assertThat(saved.getStatus()).isEqualTo("ACCEPTED");
        assertThat(saved.getRunnerId()).isIn(2L, 3L, 4L).isEqualTo(winners.get(0).getRunnerId());
        assertThat(saved.getDeadline()).isNotNull();
        assertThat(jdbc.queryForObject("SELECT operator_id FROM order_status_log WHERE to_status='ACCEPTED'",
                Long.class)).isEqualTo(saved.getRunnerId());
        assertUnsettled(id);
    }

    @Test
    void acceptanceAndCancellationCannotBothActOnPendingSnapshot() throws Exception {
        long id = givenOrder("PENDING");
        List<ErrandOrder> winners = race(() -> orders.acceptOrder(id, action(2)),
                () -> orders.changeStatus(id, "CANCELED", action(1)));
        assertThat(winners).hasSize(1);
        if ("ACCEPTED".equals(winners.get(0).getStatus())) {
            assertThat(orders.getOrder(id).getStatus()).isEqualTo("ACCEPTED");
            assertUnsettled(id);
        } else {
            assertThat(orders.getOrder(id).getRunnerId()).isNull();
            assertFinalState(id, "CANCELED");
        }
    }

    @Test
    void racingTimeoutScansMarkOrderOnce() throws Exception {
        long id = givenOrder("ACCEPTED");
        jdbc.update("UPDATE errand_order SET last_status_time=? WHERE id=?", LocalDateTime.now().minusHours(2), id);
        Supplier<Boolean> scan = () -> {
            orders.handleTimeoutOrder(id);
            return true;
        };
        assertThat(race(scan, scan)).hasSize(2);
        assertThat(orders.getOrder(id).getIsTimeout()).isOne();
        assertThat(jdbc.queryForList("SELECT to_status FROM order_status_log ORDER BY id", String.class))
                .containsExactly("PENDING", "ACCEPTED");
        assertUnsettled(id);
    }

    @Test
    void repeatedCompletionPaysOnce() throws Exception {
        long id = givenOrder("DELIVERED");
        Supplier<ErrandOrder> complete = () -> orders.changeStatus(id, "COMPLETED", action(1));
        assertThat(race(complete, complete, complete)).hasSize(1);
        assertThatThrownBy(complete::get).isInstanceOf(BusinessException.class);
        assertFinalState(id, "COMPLETED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "ACCEPTED"})
    void repeatedCancellationRefundsOnce(String status) throws Exception {
        long id = givenOrder(status);
        Supplier<ErrandOrder> cancel = () -> orders.changeStatus(id, "CANCELED", action(1));
        assertThat(race(cancel, cancel, cancel)).hasSize(1);
        assertThatThrownBy(cancel::get).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> orders.changeStatus(id, "DISPUTED", action(1)))
                .isInstanceOf(BusinessException.class);
        assertFinalState(id, "CANCELED");
    }

    @Test
    void deliveredOrderCannotBeRefundedWhileCompleting() throws Exception {
        long id = givenOrder("DELIVERED");
        List<ErrandOrder> winners = race(() -> orders.changeStatus(id, "COMPLETED", action(1)),
                () -> {
                    assertThatThrownBy(() -> orders.changeStatus(id, "CANCELED", action(1)))
                            .isInstanceOf(BusinessException.class).hasMessageContaining("请通过投诉处理");
                    return null;
                });
        assertThat(winners).extracting(ErrandOrder::getStatus).containsExactly("COMPLETED");
        assertFinalState(id, "COMPLETED");
    }

    @Test
    void requesterCompletionAndAdminCancellationCompeteAfterDispute() throws Exception {
        // 此状态下双方操作均合法，只有条件更新成功的事务可以动账。
        long id = givenOrder("DISPUTE_RESOLVED");
        List<ErrandOrder> winners = race(() -> orders.changeStatus(id, "COMPLETED", action(1)),
                () -> orders.changeStatus(id, "CANCELED", action(5)));
        assertThat(winners).hasSize(1);
        assertThat(winners.get(0).getStatus()).isIn("COMPLETED", "CANCELED");
        assertFinalState(id, winners.get(0).getStatus());
    }

    @ParameterizedTest
    @CsvSource({"DELIVERED,COMPLETED", "ACCEPTED,CANCELED"})
    void statusLogFailureRollsBackOrderWalletAndLedger(String from, String to) {
        long id = givenOrder(from);
        OrderActionRequest request = action(1);
        request.setRemark("fail-after-wallet");
        assertThatThrownBy(() -> orders.changeStatus(id, to, request))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("FAIL_AFTER_WALLET");
        ErrandOrder saved = orders.getOrder(id);
        assertThat(saved.getStatus()).isEqualTo(from);
        assertThat(saved.getCancelAt()).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_status_log", Integer.class)).isOne();
        assertUnsettled(id);
        orders.changeStatus(id, to, action(1));
        assertFinalState(id, to);
    }

    @Test
    void runnerReturnClearsAssignmentWithoutRefund() {
        long id = givenOrder("PENDING");
        orders.acceptOrder(id, action(2));
        orders.changeStatus(id, "CANCELED", action(2));
        ErrandOrder returned = orders.getOrder(id);
        assertThat(returned.getStatus()).isEqualTo("PENDING");
        assertThat(returned.getRunnerId()).isNull();
        assertThat(returned.getDeadline()).isNull();
        assertThat(jdbc.queryForObject("SELECT action_result FROM order_cancel_record", String.class))
                .isEqualTo("RETURNED_PENDING");
        orders.acceptOrder(id, action(3));
        assertThat(orders.getOrder(id).getRunnerId()).isEqualTo(3L);
        assertWallet(1, "92.50", "27.50");
        assertLedger(id, FREEZE);
    }

    @Test
    void concurrentOrdersSharingWalletDoNotLoseUpdates() throws Exception {
        long first = givenOrder("DELIVERED");
        long second = givenOrder("DELIVERED");
        assertThat(race(() -> orders.changeStatus(first, "COMPLETED", action(1)),
                () -> orders.changeStatus(second, "COMPLETED", action(1)))).hasSize(2);
        assertWallet(1, "85.00", "20.00");
        assertWallet(2, "25.00", "0.00");
        assertThat(jdbc.queryForList("SELECT balance_after FROM wallet_transaction WHERE type='SETTLEMENT' ORDER BY id",
                BigDecimal.class)).containsExactly(new BigDecimal("17.50"), new BigDecimal("25.00"));
    }

    @Test
    void insufficientFrozenFundsCannotProduceIncome() {
        long id = givenOrder("DELIVERED");
        jdbc.update("UPDATE sys_user SET frozen_amount = 2 WHERE id = 1");
        assertThatThrownBy(() -> orders.changeStatus(id, "COMPLETED", action(1)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("冻结金额不足");
        assertThat(orders.getOrder(id).getStatus()).isEqualTo("DELIVERED");
        assertWallet(1, "92.50", "2.00");
        assertWallet(2, "10.00", "0.00");
        assertLedger(id, FREEZE);
    }

    @SafeVarargs
    private final <T> List<T> race(Supplier<T>... actions) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(actions.length);
        barrier.reads = new CountDownLatch(actions.length);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Supplier<T> action : actions) {
                futures.add(pool.submit(() -> {
                    try {
                        return action.get();
                    } catch (BusinessException ex) {
                        assertThat(ex.getMessage()).isEqualTo("订单已变更，请刷新后重试");
                        return null;
                    }
                }));
            }
            List<T> winners = new ArrayList<>();
            for (Future<T> future : futures) {
                T result = future.get(20, TimeUnit.SECONDS);
                if (result != null) winners.add(result);
            }
            assertThat(barrier.reads.getCount()).isZero();
            return winners;
        } finally {
            barrier.reads = null;
            pool.shutdownNow();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private long givenOrder(String status) {
        OrderCreateRequest request = new OrderCreateRequest();
        request.setRequesterId(1L);
        request.setType("SEND");
        request.setTitle("送文件");
        request.setPickupAddress("图书馆");
        request.setPickupLatitude(new BigDecimal("28.746"));
        request.setPickupLongitude(new BigDecimal("115.860"));
        request.setDeliveryAddress("食堂");
        request.setFee(new BigDecimal("7.50"));
        long id = orders.createOrder(request).getId();
        if (!"PENDING".equals(status)) {
            jdbc.update("UPDATE errand_order SET status = ?, runner_id = 2 WHERE id = ?", status, id);
        }
        return id;
    }

    private OrderActionRequest action(long operator) {
        OrderActionRequest request = new OrderActionRequest();
        request.setOperatorId(operator);
        request.setRunnerLatitude(new BigDecimal("28.746"));
        request.setRunnerLongitude(new BigDecimal("115.860"));
        request.setRemark("测试操作");
        return request;
    }

    private void assertUnsettled(long id) {
        assertWallet(1, "92.50", "27.50");
        assertWallet(2, "10.00", "0.00");
        assertLedger(id, FREEZE);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_cancel_record", Integer.class)).isZero();
    }

    private void assertFinalState(long id, String status) {
        ErrandOrder saved = orders.getOrder(id);
        assertThat(saved.getStatus()).isEqualTo(status);
        assertThat(jdbc.queryForList("SELECT to_status FROM order_status_log WHERE order_id=? ORDER BY id",
                String.class, id)).containsExactly("PENDING", status);
        if ("COMPLETED".equals(status)) {
            assertWallet(1, "92.50", "20.00");
            assertWallet(2, "17.50", "0.00");
            assertLedger(id, FREEZE, new Entry(2, "SETTLEMENT", "7.50", "17.50"));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_cancel_record", Integer.class)).isZero();
        } else {
            assertWallet(1, "100.00", "20.00");
            assertWallet(2, "10.00", "0.00");
            assertLedger(id, FREEZE, new Entry(1, "REFUND", "7.50", "100.00"));
            assertThat(saved.getCancelAt()).isNotNull();
            assertThat(jdbc.queryForObject("SELECT operator_id FROM order_cancel_record WHERE order_id=?",
                    Long.class, id)).isEqualTo(saved.getCancelBy());
        }
    }

    private void assertWallet(long userId, String balance, String frozen) {
        assertThat(jdbc.queryForObject("SELECT wallet_balance FROM sys_user WHERE id=?", BigDecimal.class, userId))
                .isEqualByComparingTo(balance);
        assertThat(jdbc.queryForObject("SELECT frozen_amount FROM sys_user WHERE id=?", BigDecimal.class, userId))
                .isEqualByComparingTo(frozen);
    }

    private record Entry(long user, String type, String amount, String balanceAfter) {}
    private static final Entry FREEZE = new Entry(1, "FREEZE", "-7.50", "92.50");

    private void assertLedger(long id, Entry... expected) {
        assertThat(jdbc.query("SELECT * FROM wallet_transaction WHERE order_id=? ORDER BY id",
                (rs, row) -> new Entry(rs.getLong("user_id"), rs.getString("type"),
                        rs.getBigDecimal("amount").toPlainString(), rs.getBigDecimal("balance_after").toPlainString()), id))
                .containsExactly(expected);
    }
}
