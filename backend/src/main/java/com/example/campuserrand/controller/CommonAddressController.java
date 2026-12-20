package com.example.campuserrand.controller;

import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.dto.CommonAddressRequest;
import com.example.campuserrand.entity.CommonAddress;
import com.example.campuserrand.security.CurrentUserContext;
import com.example.campuserrand.service.CommonAddressService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 常用地址控制器。
 *
 * 所有接口都基于当前登录用户，只能维护自己的地址，发布任务时可快速填充取件或送达地址。
 */
@RestController
@RequestMapping("/api/addresses")
public class CommonAddressController {
    private final CommonAddressService commonAddressService;

    public CommonAddressController(CommonAddressService commonAddressService) {
        this.commonAddressService = commonAddressService;
    }

    @GetMapping
    public ApiResponse<List<CommonAddress>> list() {
        return ApiResponse.ok(commonAddressService.listByUser(CurrentUserContext.requireCurrentUserId()));
    }

    @PostMapping
    public ApiResponse<CommonAddress> create(@Valid @RequestBody CommonAddressRequest request) {
        return ApiResponse.ok(commonAddressService.create(CurrentUserContext.requireCurrentUserId(), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<CommonAddress> update(@PathVariable Long id, @Valid @RequestBody CommonAddressRequest request) {
        return ApiResponse.ok(commonAddressService.update(CurrentUserContext.requireCurrentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        commonAddressService.delete(CurrentUserContext.requireCurrentUserId(), id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/default")
    public ApiResponse<Void> setDefault(@PathVariable Long id) {
        commonAddressService.setDefault(CurrentUserContext.requireCurrentUserId(), id);
        return ApiResponse.ok();
    }
}
