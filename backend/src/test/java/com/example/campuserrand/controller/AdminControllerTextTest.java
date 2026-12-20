package com.example.campuserrand.controller;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminControllerTextTest {
    private final String source;

    AdminControllerTextTest() throws Exception {
        source = Files.readString(Path.of("src/main/java/com/example/campuserrand/controller/AdminController.java"));
    }

    @Test
    void adminUsersReturnUnmaskedContactFieldsButNeverPasswords() {
        assertFalse(source.contains("SensitiveDataMaskUtil.maskPhone"));
        assertFalse(source.contains("SensitiveDataMaskUtil.maskStudentNo"));
        assertTrue(source.contains("copy.setPhone(item.getPhone())"));
        assertTrue(source.contains("copy.setStudentNo(item.getStudentNo())"));
        assertFalse(source.contains("copy.setPassword"));
    }

    @Test
    void adminCanUpdateWhitelistedUserFields() {
        assertTrue(source.contains("@PutMapping(\"/users/{id}\")"));
        assertTrue(source.contains("user.setNickname(body.getNickname())"));
        assertTrue(source.contains("user.setPhone(body.getPhone())"));
        assertTrue(source.contains("user.setStudentNo(body.getStudentNo())"));
        assertTrue(source.contains("user.setRole(body.getRole())"));
        assertTrue(source.contains("user.setWalletBalance(body.getWalletBalance())"));
        assertTrue(source.contains("user.setFrozenAmount(body.getFrozenAmount())"));
        assertTrue(source.contains("user.setCreditScore(body.getCreditScore())"));
    }
}
