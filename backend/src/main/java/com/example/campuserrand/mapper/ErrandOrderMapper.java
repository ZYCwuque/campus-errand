package com.example.campuserrand.mapper;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campuserrand.entity.ErrandOrder;
import org.apache.ibatis.annotations.Select;

/**
 * 跑腿订单表访问接口。
 */
public interface ErrandOrderMapper extends BaseMapper<ErrandOrder> {
    @Select("SELECT * FROM errand_order WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    ErrandOrder selectForUpdate(Long id);

    // 加带可能改变费用，退单重接可能改变跑腿员。两者都不能沿用旧快照处理。
    default int transition(ErrandOrder order, String from, Long previousRunner) {
        LambdaUpdateWrapper<ErrandOrder> changes = new LambdaUpdateWrapper<ErrandOrder>()
                .eq(ErrandOrder::getId, order.getId())
                .eq(ErrandOrder::getStatus, from)
                .eq(ErrandOrder::getFee, order.getFee())
                .isNull(previousRunner == null, ErrandOrder::getRunnerId)
                .eq(previousRunner != null, ErrandOrder::getRunnerId, previousRunner)
                .set(ErrandOrder::getStatus, order.getStatus())
                .set(ErrandOrder::getLastStatusTime, order.getLastStatusTime());
        if ("ACCEPTED".equals(order.getStatus()) || "PENDING".equals(order.getStatus())) {
            changes.set(ErrandOrder::getRunnerId, order.getRunnerId())
                    .set(ErrandOrder::getDeadline, order.getDeadline());
        } else if ("CANCELED".equals(order.getStatus())) {
            changes.set(ErrandOrder::getCancelReason, order.getCancelReason())
                    .set(ErrandOrder::getCancelBy, order.getCancelBy())
                    .set(ErrandOrder::getCancelRole, order.getCancelRole())
                    .set(ErrandOrder::getCancelAt, order.getCancelAt());
        }
        return update(null, changes);
    }

    default int markTimeout(ErrandOrder order) {
        return update(null, new LambdaUpdateWrapper<ErrandOrder>()
                .eq(ErrandOrder::getId, order.getId())
                .eq(ErrandOrder::getStatus, order.getStatus())
                .eq(ErrandOrder::getRunnerId, order.getRunnerId())
                .eq(order.getLastStatusTime() != null, ErrandOrder::getLastStatusTime, order.getLastStatusTime())
                .and(w -> w.isNull(ErrandOrder::getIsTimeout).or().eq(ErrandOrder::getIsTimeout, 0))
                .set(ErrandOrder::getIsTimeout, 1)
                .set(ErrandOrder::getTimeoutAt, order.getTimeoutAt())
                .set(ErrandOrder::getTimeoutReason, order.getTimeoutReason()));
    }
}
