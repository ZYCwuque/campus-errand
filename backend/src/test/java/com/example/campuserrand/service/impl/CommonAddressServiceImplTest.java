package com.example.campuserrand.service.impl;

import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.CommonAddressRequest;
import com.example.campuserrand.entity.CommonAddress;
import com.example.campuserrand.mapper.CommonAddressMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CommonAddressServiceImplTest {

    private final CommonAddressMapper commonAddressMapper = mock(CommonAddressMapper.class);
    private final CommonAddressServiceImpl service = new CommonAddressServiceImpl(commonAddressMapper);

    @Test
    void create_shouldRejectAddressWithoutMapCoordinate() {
        CommonAddressRequest request = new CommonAddressRequest();
        request.setName("Dormitory");
        request.setAddress("South dormitory 1");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(1L, request));

        assertEquals("Common address must be selected from map for navigation", ex.getMessage());
    }

    @Test
    void create_shouldPersistMapCoordinate() {
        CommonAddressRequest request = new CommonAddressRequest();
        request.setName("Dormitory");
        request.setAddress("East China Jiaotong University south dormitory 1");
        request.setLatitude(new BigDecimal("28.690100"));
        request.setLongitude(new BigDecimal("115.824200"));

        CommonAddress result = service.create(1L, request);

        assertEquals(request.getLatitude(), result.getLatitude());
        assertEquals(request.getLongitude(), result.getLongitude());
        verify(commonAddressMapper).insert(any(CommonAddress.class));
    }
}
