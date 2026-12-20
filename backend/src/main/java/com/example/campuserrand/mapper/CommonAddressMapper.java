package com.example.campuserrand.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campuserrand.entity.CommonAddress;
import org.apache.ibatis.annotations.Mapper;

@Mapper
/**
 * 用户常用地址表访问接口。
 */
public interface CommonAddressMapper extends BaseMapper<CommonAddress> {
}
