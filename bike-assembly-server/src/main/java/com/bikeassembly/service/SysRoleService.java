package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.SysRoleDTO;
import com.bikeassembly.entity.SysRole;
import com.bikeassembly.vo.SysRoleVO;

import java.util.List;

public interface SysRoleService extends IService<SysRole> {

    SysRoleVO saveRole(SysRoleDTO dto);

    SysRoleVO updateRole(Long id, SysRoleDTO dto);

    SysRoleVO getRoleById(Long id);

    List<SysRoleVO> listRoles();

    void deleteRole(Long id);
}
