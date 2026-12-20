package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.CommonAddressRequest;
import com.example.campuserrand.entity.CommonAddress;
import com.example.campuserrand.mapper.CommonAddressMapper;
import com.example.campuserrand.service.CommonAddressService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 常用地址服务。
 *
 * 每个学生只能维护自己的常用地址；设置默认地址时会先清除同一用户的旧默认值。
 */
@Service
public class CommonAddressServiceImpl implements CommonAddressService {
    private final CommonAddressMapper commonAddressMapper;

    public CommonAddressServiceImpl(CommonAddressMapper commonAddressMapper) {
        this.commonAddressMapper = commonAddressMapper;
    }

    @Override
    public List<CommonAddress> listByUser(Long userId) {
        return commonAddressMapper.selectList(
                new LambdaQueryWrapper<CommonAddress>()
                        .eq(CommonAddress::getUserId, userId)
                        .orderByDesc(CommonAddress::getIsDefault)
                        .orderByDesc(CommonAddress::getUpdateTime)
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CommonAddress create(Long userId, CommonAddressRequest request) {
        CommonAddress address = new CommonAddress();
        address.setUserId(userId);
        address.setName(request.getName());
        address.setAddress(request.getAddress());
        address.setLatitude(normalizeLatitude(request.getLatitude()));
        address.setLongitude(normalizeLongitude(request.getLongitude()));
        address.setContactName(request.getContactName());
        address.setContactPhone(request.getContactPhone());
        address.setRemark(request.getRemark());
        address.setIsDefault(request.getIsDefault() != null && request.getIsDefault() == 1 ? 1 : 0);
        if (address.getIsDefault() == 1) {
            clearDefault(userId);
        }
        commonAddressMapper.insert(address);
        return address;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CommonAddress update(Long userId, Long id, CommonAddressRequest request) {
        CommonAddress exist = getOwned(userId, id);
        exist.setName(request.getName());
        exist.setAddress(request.getAddress());
        exist.setLatitude(normalizeLatitude(request.getLatitude()));
        exist.setLongitude(normalizeLongitude(request.getLongitude()));
        exist.setContactName(request.getContactName());
        exist.setContactPhone(request.getContactPhone());
        exist.setRemark(request.getRemark());
        int nextDefault = request.getIsDefault() != null && request.getIsDefault() == 1 ? 1 : 0;
        exist.setIsDefault(nextDefault);
        if (nextDefault == 1) {
            clearDefault(userId);
        }
        commonAddressMapper.updateById(exist);
        return exist;
    }

    @Override
    public void delete(Long userId, Long id) {
        CommonAddress exist = getOwned(userId, id);
        commonAddressMapper.deleteById(exist.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long userId, Long id) {
        CommonAddress exist = getOwned(userId, id);
        clearDefault(userId);
        exist.setIsDefault(1);
        commonAddressMapper.updateById(exist);
    }

    private CommonAddress getOwned(Long userId, Long id) {
        CommonAddress address = commonAddressMapper.selectById(id);
        if (address == null || !userId.equals(address.getUserId())) {
            throw new BusinessException("地址不存在或无权操作");
        }
        return address;
    }

    private BigDecimal normalizeLatitude(BigDecimal latitude) {
        if (latitude == null
                || latitude.compareTo(new BigDecimal("-90")) < 0
                || latitude.compareTo(new BigDecimal("90")) > 0
                || latitude.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException("Common address must be selected from map for navigation");
        }
        return latitude;
    }

    private BigDecimal normalizeLongitude(BigDecimal longitude) {
        if (longitude == null
                || longitude.compareTo(new BigDecimal("-180")) < 0
                || longitude.compareTo(new BigDecimal("180")) > 0
                || longitude.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException("Common address must be selected from map for navigation");
        }
        return longitude;
    }

    private void clearDefault(Long userId) {
        List<CommonAddress> defaults = commonAddressMapper.selectList(
                new LambdaQueryWrapper<CommonAddress>()
                        .eq(CommonAddress::getUserId, userId)
                        .eq(CommonAddress::getIsDefault, 1)
        );
        for (CommonAddress address : defaults) {
            address.setIsDefault(0);
            commonAddressMapper.updateById(address);
        }
    }
}
