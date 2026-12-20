package com.example.campuserrand.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campuserrand.entity.Notification;
import org.apache.ibatis.annotations.Mapper;

@Mapper
/**
 * 站内通知表访问接口。
 */
public interface NotificationMapper extends BaseMapper<Notification> {
}
