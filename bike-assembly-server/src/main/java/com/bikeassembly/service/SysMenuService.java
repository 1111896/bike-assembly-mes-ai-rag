package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.SysMenuDTO;
import com.bikeassembly.entity.SysMenu;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.vo.SysMenuVO;

public interface SysMenuService extends IService<SysMenu> {

    SysMenuVO saveMenu(SysMenuDTO dto);

    SysMenuVO updateMenu(Long id, SysMenuDTO dto);

    SysMenuVO getMenuById(Long id);

    PageResult<SysMenuVO> listMenus(Long page, Long size);

    void deleteMenu(Long id);
}
