package com.example.campuserrand.vo;

import com.example.campuserrand.entity.Dispute;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.entity.OrderAttachment;
import com.example.campuserrand.entity.SysUser;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 管理员投诉详情视图对象。
 *
 * 将投诉、订单、双方用户、状态轨迹和附件凭证组装到一个返回对象，方便后台一次展示完整上下文。
 */
@Data
@AllArgsConstructor
public class DisputeDetailVO {
    private Dispute dispute;
    private ErrandOrder order;
    private SysUser requester;
    private SysUser runner;
    private String suggestion;
    private List<OrderAttachment> attachments;
}
