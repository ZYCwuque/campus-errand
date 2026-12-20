package com.example.campuserrand.service.impl;

import com.example.campuserrand.dto.OrderCreateRequest;
import com.example.campuserrand.entity.ErrandOrder;
import com.example.campuserrand.util.SensitiveDataMaskUtil;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;

class RemovedOrderCredentialFieldTest {

    @Test
    void orderModel_shouldNotExposeLegacyCredentialField() {
        String legacyField = "pickup" + "Code";
        assertFalse(hasDeclaredField(OrderCreateRequest.class, legacyField));
        assertFalse(hasDeclaredField(ErrandOrder.class, legacyField));
        assertFalse(hasDeclaredMethod(SensitiveDataMaskUtil.class, "mask" + "Pickup" + "CodeForPreAccept"));
        assertFalse(hasDeclaredMethod(SensitiveDataMaskUtil.class, "mask" + "Pickup" + "CodeForCompleted"));
    }

    private boolean hasDeclaredField(Class<?> type, String fieldName) {
        return Arrays.stream(type.getDeclaredFields()).anyMatch(field -> fieldName.equals(field.getName()));
    }

    private boolean hasDeclaredMethod(Class<?> type, String methodName) {
        return Arrays.stream(type.getDeclaredMethods()).anyMatch(method -> methodName.equals(method.getName()));
    }
}
