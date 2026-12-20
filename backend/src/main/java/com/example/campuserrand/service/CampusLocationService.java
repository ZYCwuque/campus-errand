package com.example.campuserrand.service;

import com.example.campuserrand.entity.CampusLocation;

import java.util.List;

/**
 * 校园地点字典服务。
 *
 * 普通用户读取启用地点，管理员维护地点名称、类型、区域、排序和启停状态。
 */
public interface CampusLocationService {
    List<CampusLocation> listAll();

    List<CampusLocation> listEnabled();

    CampusLocation create(CampusLocation location);

    CampusLocation update(Long id, CampusLocation location);

    void delete(Long id);

    void setEnabled(Long id, boolean enabled);
}
