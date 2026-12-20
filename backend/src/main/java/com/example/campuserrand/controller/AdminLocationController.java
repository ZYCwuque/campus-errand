package com.example.campuserrand.controller;

import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.entity.CampusLocation;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.service.CampusLocationService;
import com.example.campuserrand.service.OperationLogService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员校园地点维护接口。
 *
 * 支持新增、编辑、删除、启用/禁用和排序，是“规范校园地址”的后台入口。
 */
@RestController
@RequestMapping("/api/admin/locations")
public class AdminLocationController {
    private final CampusLocationService campusLocationService;
    private final SysUserMapper userMapper;
    private final OperationLogService operationLogService;

    public AdminLocationController(CampusLocationService campusLocationService,
                                   SysUserMapper userMapper,
                                   OperationLogService operationLogService) {
        this.campusLocationService = campusLocationService;
        this.userMapper = userMapper;
        this.operationLogService = operationLogService;
    }

    @GetMapping
    public ApiResponse<List<CampusLocation>> list(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireAdmin(userId);
        return ApiResponse.ok(campusLocationService.listAll());
    }

    @PostMapping
    public ApiResponse<CampusLocation> create(@RequestHeader(value = "X-User-Id", required = false) Long userId, @RequestBody CampusLocation location) {
        requireAdmin(userId);
        CampusLocation created = campusLocationService.create(location);
        operationLogService.log(userId, "ADMIN_CREATE_LOCATION", "LOCATION", created.getId(), "新增校园地点：" + created.getName());
        return ApiResponse.ok(created);
    }

    @PutMapping("/{id}")
    public ApiResponse<CampusLocation> update(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                              @PathVariable Long id,
                                              @RequestBody CampusLocation location) {
        requireAdmin(userId);
        CampusLocation updated = campusLocationService.update(id, location);
        operationLogService.log(userId, "ADMIN_UPDATE_LOCATION", "LOCATION", updated.getId(), "更新校园地点：" + updated.getName());
        return ApiResponse.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@RequestHeader(value = "X-User-Id", required = false) Long userId, @PathVariable Long id) {
        requireAdmin(userId);
        campusLocationService.delete(id);
        operationLogService.log(userId, "ADMIN_DELETE_LOCATION", "LOCATION", id, "删除校园地点");
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/enable")
    public ApiResponse<Void> enable(@RequestHeader(value = "X-User-Id", required = false) Long userId, @PathVariable Long id) {
        requireAdmin(userId);
        campusLocationService.setEnabled(id, true);
        operationLogService.log(userId, "ADMIN_ENABLE_LOCATION", "LOCATION", id, "启用校园地点");
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/disable")
    public ApiResponse<Void> disable(@RequestHeader(value = "X-User-Id", required = false) Long userId, @PathVariable Long id) {
        requireAdmin(userId);
        campusLocationService.setEnabled(id, false);
        operationLogService.log(userId, "ADMIN_DISABLE_LOCATION", "LOCATION", id, "禁用校园地点");
        return ApiResponse.ok();
    }

    private void requireAdmin(Long userId) {
        if (userId == null || userId <= 0) throw new BusinessException("缺少当前登录用户标识");
        SysUser current = userMapper.selectById(userId);
        if (current == null || !"ADMIN".equals(current.getRole())) throw new BusinessException("无权限访问管理员接口");
    }
}
