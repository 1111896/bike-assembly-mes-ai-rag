package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.dto.MesFactoryDTO;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.MesFactoryService;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.mapper.MesFactoryMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.entity.BaseWorkUnit;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@RestController
@RequestMapping("/admin/factories")
@RequiredArgsConstructor
public class MesFactoryController {
    private final MesFactoryService service;
    private final MesFactoryMapper factoryMapper;
    private final BaseWorkUnitMapper workUnitMapper;
    private final PermissionService permissionService;

    @GetMapping
    @RequirePermission(PermissionConstant.ADMIN_WORK_UNIT_VIEW)
    public Result<List<com.bikeassembly.entity.MesFactory>> list() { return Result.success(service.list()); }

    @GetMapping("/units")
    @RequirePermission(PermissionConstant.ADMIN_WORK_UNIT_VIEW)
    public Result<List<BaseWorkUnit>> units() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null || !"ALL".equals(permissionService.getUserDataScope(userId)))
            throw new com.bikeassembly.exception.ForbiddenException("厂区地图配置仅限全部数据权限管理员");
        return Result.success(workUnitMapper.selectList(new LambdaQueryWrapper<BaseWorkUnit>()
                .in(BaseWorkUnit::getUnitType, "W", "L", "S").orderByAsc(BaseWorkUnit::getUnitId)));
    }

    @PutMapping("/units/{unitId}")
    @RequirePermission(PermissionConstant.ADMIN_WORK_UNIT_MANAGE)
    @Transactional(rollbackFor = Exception.class)
    public Result<BaseWorkUnit> assignUnit(@PathVariable Long unitId, @RequestBody UnitAssignment assignment) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null || !"ALL".equals(permissionService.getUserDataScope(userId)))
            throw new com.bikeassembly.exception.ForbiddenException("厂区地图配置仅限全部数据权限管理员");
        BaseWorkUnit unit = workUnitMapper.selectById(unitId);
        if (unit == null || !List.of("W", "L", "S").contains(unit.getUnitType()))
            throw new com.bikeassembly.exception.BaseException("仅能配置车间、产线或工位");
        if (assignment.getFactoryId() != null && factoryMapper.selectById(assignment.getFactoryId()) == null)
            throw new com.bikeassembly.exception.BaseException("厂区不存在");
        if (assignment.getLayoutX() != null && (assignment.getLayoutX().signum() < 0
                || assignment.getLayoutX().compareTo(new java.math.BigDecimal("100")) > 0))
            throw new com.bikeassembly.exception.BaseException("布局 X 坐标必须在 0 到 100 之间");
        if (assignment.getLayoutY() != null && (assignment.getLayoutY().signum() < 0
                || assignment.getLayoutY().compareTo(new java.math.BigDecimal("100")) > 0))
            throw new com.bikeassembly.exception.BaseException("布局 Y 坐标必须在 0 到 100 之间");
        if ("W".equals(unit.getUnitType()) || "L".equals(unit.getUnitType())) {
            List<Long> descendants = workUnitMapper.selectDescendantUnitIds(unitId);
            workUnitMapper.assignFactoryToDescendants(descendants, assignment.getFactoryId());
        } else {
            unit.setFactoryId(assignment.getFactoryId());
            workUnitMapper.updateById(unit);
        }
        unit = workUnitMapper.selectById(unitId);
        unit.setLayoutX(assignment.getLayoutX());
        unit.setLayoutY(assignment.getLayoutY());
        workUnitMapper.updateById(unit);
        return Result.success(workUnitMapper.selectById(unitId));
    }

    @PostMapping
    @RequirePermission(PermissionConstant.ADMIN_WORK_UNIT_MANAGE)
    public Result<com.bikeassembly.entity.MesFactory> create(@Valid @RequestBody MesFactoryDTO dto) {
        return Result.success(service.save(dto));
    }

    @PutMapping("/{id}")
    @RequirePermission(PermissionConstant.ADMIN_WORK_UNIT_MANAGE)
    public Result<com.bikeassembly.entity.MesFactory> update(@PathVariable Long id, @Valid @RequestBody MesFactoryDTO dto) {
        return Result.success(service.update(id, dto));
    }

    @DeleteMapping("/{id}")
    @RequirePermission(PermissionConstant.ADMIN_WORK_UNIT_MANAGE)
    public Result<Void> delete(@PathVariable Long id) { service.delete(id); return Result.success(); }

    @lombok.Data
    public static class UnitAssignment {
        private Long factoryId;
        private java.math.BigDecimal layoutX;
        private java.math.BigDecimal layoutY;
    }
}
