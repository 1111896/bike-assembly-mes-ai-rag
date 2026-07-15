package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.SysMenuDTO;
import com.bikeassembly.entity.SysMenu;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.mapper.SysMenuMapper;
import com.bikeassembly.service.SysMenuService;
import com.bikeassembly.vo.SysMenuVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;


@Service
@Slf4j
public class SysMenuServiceImpl extends ServiceImpl<SysMenuMapper, SysMenu> implements SysMenuService {

    @Autowired
    private SysMenuMapper sysMenuMapper;

    @Override
    public SysMenuVO saveMenu(SysMenuDTO dto) {
        SysMenu entity = toEntity(dto);
        sysMenuMapper.insert(entity);
        log.info("新增菜单成功：menuId={}, menuName={}", entity.getMenuId(), entity.getMenuName());

        return toVO(entity);
    }

    @Override
    public SysMenuVO updateMenu(Long id, SysMenuDTO dto) {
        SysMenu existing = sysMenuMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        SysMenu entity = toEntity(dto);
        entity.setMenuId(id);
        sysMenuMapper.updateById(entity);
        log.info("修改菜单成功：menuId={}", id);

        SysMenu updated = sysMenuMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public SysMenuVO getMenuById(Long id) {
        SysMenu entity = sysMenuMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<SysMenuVO> listMenus(Long page, Long size) {
        Page<SysMenu> pageParam = new Page<>(page, size);
        IPage<SysMenu> pageResult = sysMenuMapper.selectPage(pageParam, null);
        List<SysMenuVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteMenu(Long id) {
        SysMenu existing = sysMenuMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        sysMenuMapper.deleteById(id);
        log.info("删除菜单成功：menuId={}", id);
    }

    @Override
    public List<SysMenuVO> listAllPerms() {
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenu::getMenuType, "F")
               .eq(SysMenu::getStatus, "0");
        List<SysMenu> menus = sysMenuMapper.selectList(wrapper);
        return menus.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public List<SysMenuVO> listMenuTree() {
        List<SysMenu> allMenus = sysMenuMapper.selectList(null);
        List<SysMenuVO> allVos = allMenus.stream().map(this::toVO).collect(Collectors.toList());

        // 按 parentId 分组
        Map<Long, List<SysMenuVO>> childrenMap = allVos.stream()
                .filter(m -> m.getParentId() != null && m.getParentId() != 0)
                .collect(Collectors.groupingBy(SysMenuVO::getParentId));

        // 构建树：把子节点挂到父节点下
        List<SysMenuVO> roots = new ArrayList<>();
        for (SysMenuVO vo : allVos) {
            Long parentId = vo.getParentId();
            if (parentId == null || parentId == 0) {
                roots.add(vo);
            }
            // 挂载子节点
            List<SysMenuVO> children = childrenMap.get(vo.getMenuId());
            if (children != null) {
                vo.setChildren(children);
            }
        }
        return roots;
    }

    private SysMenu toEntity(SysMenuDTO dto) {
        SysMenu entity = new SysMenu();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private SysMenuVO toVO(SysMenu entity) {
        SysMenuVO vo = new SysMenuVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
