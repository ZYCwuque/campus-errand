package com.example.campuserrand.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.entity.CampusLocation;
import com.example.campuserrand.mapper.CampusLocationMapper;
import com.example.campuserrand.service.CampusLocationService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 校园地点字典服务。
 *
 * 管理员维护标准地点，学生发布任务和跑腿员筛选任务时复用这些地点。
 * 禁用地点不能被新订单选择，但历史订单仍保留文本地址展示。
 */
@Service
public class CampusLocationServiceImpl implements CampusLocationService {
    private final CampusLocationMapper campusLocationMapper;

    public CampusLocationServiceImpl(CampusLocationMapper campusLocationMapper) {
        this.campusLocationMapper = campusLocationMapper;
    }

    @Override
    public List<CampusLocation> listAll() {
        return campusLocationMapper.selectList(new LambdaQueryWrapper<CampusLocation>().orderByAsc(CampusLocation::getSortOrder).orderByAsc(CampusLocation::getId));
    }

    @Override
    public List<CampusLocation> listEnabled() {
        return campusLocationMapper.selectList(new LambdaQueryWrapper<CampusLocation>()
                .eq(CampusLocation::getEnabled, 1)
                .orderByAsc(CampusLocation::getSortOrder)
                .orderByAsc(CampusLocation::getId));
    }

    @Override
    public CampusLocation create(CampusLocation location) {
        validate(location);
        location.setEnabled(location.getEnabled() == null ? 1 : (location.getEnabled() == 1 ? 1 : 0));
        location.setSortOrder(location.getSortOrder() == null ? 0 : location.getSortOrder());
        location.setCreatedAt(LocalDateTime.now());
        location.setUpdatedAt(LocalDateTime.now());
        campusLocationMapper.insert(location);
        return location;
    }

    @Override
    public CampusLocation update(Long id, CampusLocation location) {
        CampusLocation old = get(id);
        if (StringUtils.hasText(location.getName())) old.setName(location.getName().trim());
        if (location.getAlias() != null) old.setAlias(location.getAlias().trim());
        if (StringUtils.hasText(location.getType())) old.setType(location.getType().trim());
        if (location.getArea() != null) old.setArea(location.getArea().trim());
        if (location.getDescription() != null) old.setDescription(location.getDescription().trim());
        if (location.getSortOrder() != null) old.setSortOrder(location.getSortOrder());
        if (location.getEnabled() != null) old.setEnabled(location.getEnabled() == 1 ? 1 : 0);
        validate(old);
        old.setUpdatedAt(LocalDateTime.now());
        campusLocationMapper.updateById(old);
        return old;
    }

    @Override
    public void delete(Long id) {
        if (campusLocationMapper.selectById(id) == null) return;
        campusLocationMapper.deleteById(id);
    }

    @Override
    public void setEnabled(Long id, boolean enabled) {
        CampusLocation old = get(id);
        old.setEnabled(enabled ? 1 : 0);
        old.setUpdatedAt(LocalDateTime.now());
        campusLocationMapper.updateById(old);
    }

    private CampusLocation get(Long id) {
        CampusLocation location = campusLocationMapper.selectById(id);
        if (location == null) throw new BusinessException("地点不存在");
        return location;
    }

    private void validate(CampusLocation location) {
        if (!StringUtils.hasText(location.getName())) throw new BusinessException("地点名称不能为空");
        if (!StringUtils.hasText(location.getType())) throw new BusinessException("地点类型不能为空");
    }
}
