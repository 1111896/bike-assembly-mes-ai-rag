package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.EqmRepairOrderDTO;
import com.bikeassembly.entity.EqmRepairOrder;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.EqmRepairOrderMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.EqmRepairOrderService;
import com.bikeassembly.vo.EqmRepairOrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

import java.util.stream.Collectors;

@Service
@Slf4j
public class EqmRepairOrderServiceImpl extends ServiceImpl<EqmRepairOrderMapper, EqmRepairOrder> implements EqmRepairOrderService {

    @Autowired
    private EqmRepairOrderMapper eqmRepairOrderMapper;

    @Autowired
    private BaseEquipmentMapper baseEquipmentMapper;

    @Override
    public EqmRepairOrderVO saveEqmRepairOrder(EqmRepairOrderDTO dto) {
        checkEquipmentExists(dto.getEquipmentId());

        EqmRepairOrder entity = toEntity(dto);
        eqmRepairOrderMapper.insert(entity);
        log.info("新增设备维修工单成功：repairId={}", entity.getRepairId());

        return toVO(entity);
    }

    @Override
    public EqmRepairOrderVO updateEqmRepairOrder(Long id, EqmRepairOrderDTO dto) {
        EqmRepairOrder existing = eqmRepairOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        if (dto.getEquipmentId() != null) {
            checkEquipmentExists(dto.getEquipmentId());
        }

        EqmRepairOrder entity = toEntity(dto);
        entity.setRepairId(id);
        eqmRepairOrderMapper.updateById(entity);
        log.info("修改设备维修工单成功：repairId={}", id);

        EqmRepairOrder updated = eqmRepairOrderMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public EqmRepairOrderVO getEqmRepairOrderById(Long id) {
        EqmRepairOrder entity = eqmRepairOrderMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<EqmRepairOrderVO> listEqmRepairOrders(Long page, Long size) {
        Page<EqmRepairOrder> pageParam = new Page<>(page, size);
        IPage<EqmRepairOrder> pageResult = eqmRepairOrderMapper.selectPage(pageParam, null);
        List<EqmRepairOrderVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteEqmRepairOrder(Long id) {
        EqmRepairOrder existing = eqmRepairOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        eqmRepairOrderMapper.deleteById(id);
        log.info("删除设备维修工单成功：repairId={}", id);
    }

    private void checkEquipmentExists(Long equipmentId) {
        if (baseEquipmentMapper.selectById(equipmentId) == null) {
            throw new BaseException("设备不存在");
        }
    }

    private EqmRepairOrder toEntity(EqmRepairOrderDTO dto) {
        EqmRepairOrder entity = new EqmRepairOrder();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private EqmRepairOrderVO toVO(EqmRepairOrder entity) {
        EqmRepairOrderVO vo = new EqmRepairOrderVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
