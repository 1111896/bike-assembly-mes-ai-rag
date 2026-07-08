package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.SysMenuDTO;
import com.bikeassembly.entity.SysMenu;
import com.bikeassembly.vo.SysMenuVO;

import java.util.List;

public interface SysMenuService extends IService<SysMenu> {

    SysMenuVO saveMenu(SysMenuDTO dto);

    SysMenuVO updateMenu(Long id, SysMenuDTO dto);

    SysMenuVO getMenuById(Long id);

    List<SysMenuVO> listMenus();

    void deleteMenu(Long id);
}
