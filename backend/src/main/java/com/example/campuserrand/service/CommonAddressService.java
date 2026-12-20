package com.example.campuserrand.service;

import com.example.campuserrand.dto.CommonAddressRequest;
import com.example.campuserrand.entity.CommonAddress;

import java.util.List;

/**
 * 常用地址服务。
 *
 * 所有查询和维护都基于当前登录用户，防止用户查看或修改他人的地址。
 */
public interface CommonAddressService {
    List<CommonAddress> listByUser(Long userId);

    CommonAddress create(Long userId, CommonAddressRequest request);

    CommonAddress update(Long userId, Long id, CommonAddressRequest request);

    void delete(Long userId, Long id);

    void setDefault(Long userId, Long id);
}
