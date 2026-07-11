package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.BaseEquipmentDTO;
import com.bikeassembly.entity.BaseEquipment;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.BaseEquipmentService;
import com.bikeassembly.vo.BaseEquipmentVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

import java.util.stream.Collectors;

@Service
@Slf4j
public class BaseEquipmentServiceImpl extends ServiceImpl<BaseEquipmentMapper, BaseEquipment> implements BaseEquipmentService {

    @Autowired
    private BaseEquipmentMapper baseEquipmentMapper;

    @Autowired
    private BaseWorkUnitMapper baseWorkUnitMapper;

    @Override
    public BaseEquipmentVO saveEquipment(BaseEquipmentDTO dto) {
        checkEquipmentCodeUnique(dto.getEquipmentCode(), null);
        if (dto.getUnitId() != null) {
            checkWorkUnitExists(dto.getUnitId());
        }

        BaseEquipment entity = toEntity(dto);
        baseEquipmentMapper.insert(entity);
        log.info("新增设备成功：equipmentId={}, equipmentCode={}", entity.getEquipmentId(), entity.getEquipmentCode());

        return toVO(entity);
    }

    @Override
    public BaseEquipmentVO updateEquipment(Long id, BaseEquipmentDTO dto) {
        BaseEquipment existing = baseEquipmentMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        checkEquipmentCodeUnique(dto.getEquipmentCode(), id);
        if (dto.getUnitId() != null) {
            checkWorkUnitExists(dto.getUnitId());
        }

        BaseEquipment entity = toEntity(dto);
        entity.setEquipmentId(id);
        baseEquipmentMapper.updateById(entity);
        log.info("修改设备成功：equipmentId={}", id);

        BaseEquipment updated = baseEquipmentMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public BaseEquipmentVO getEquipmentById(Long id) {
        BaseEquipment entity = baseEquipmentMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<BaseEquipmentVO> listEquipments(Long page, Long size, String equipmentCode, String equipmentName) {
        LambdaQueryWrapper<BaseEquipment> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(equipmentCode != null && !equipmentCode.isBlank(), BaseEquipment::getEquipmentCode, equipmentCode)
               .like(equipmentName != null && !equipmentName.isBlank(), BaseEquipment::getEquipmentName, equipmentName);
        Page<BaseEquipment> pageParam = new Page<>(page, size);
        IPage<BaseEquipment> pageResult = baseEquipmentMapper.selectPage(pageParam, wrapper);
        List<BaseEquipmentVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteEquipment(Long id) {
        BaseEquipment existing = baseEquipmentMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        int refCount = baseEquipmentMapper.countReferences(id);
        if (refCount > 0) {
            throw new BaseException("该设备被 " + refCount + " 条业务数据引用，无法删除");
        }

        baseEquipmentMapper.deleteById(id);
        log.info("删除设备成功：equipmentId={}", id);
    }

    private void checkEquipmentCodeUnique(String equipmentCode, Long excludeId) {
        LambdaQueryWrapper<BaseEquipment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BaseEquipment::getEquipmentCode, equipmentCode);
        if (excludeId != null) {
            wrapper.ne(BaseEquipment::getEquipmentId, excludeId);
        }
        if (baseEquipmentMapper.selectCount(wrapper) > 0) {
            throw new BaseException("设备编码已存在：" + equipmentCode);
        }
    }

    private void checkWorkUnitExists(Long unitId) {
        if (baseWorkUnitMapper.selectById(unitId) == null) {
            throw new BaseException("工作单元不存在");
        }
    }

    private BaseEquipment toEntity(BaseEquipmentDTO dto) {
        BaseEquipment entity = new BaseEquipment();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private BaseEquipmentVO toVO(BaseEquipment entity) {
        BaseEquipmentVO vo = new BaseEquipmentVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
