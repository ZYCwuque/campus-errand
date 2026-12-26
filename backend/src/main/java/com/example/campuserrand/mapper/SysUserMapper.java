package com.example.campuserrand.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campuserrand.entity.SysUser;
import org.apache.ibatis.annotations.Select;

/**
 * 系统用户表访问接口。
 */
public interface SysUserMapper extends BaseMapper<SysUser> {
    // 写入钱包或回写用户实体前，在同一事务内读取最新值并锁定该行。
    @Select("SELECT * FROM sys_user WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    SysUser selectForUpdate(Long id);
}
