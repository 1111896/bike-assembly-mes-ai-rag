package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.AndonAlertDTO;
import com.bikeassembly.entity.AndonAlert;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.mapper.AndonAlertMapper;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.service.AndonAlertService;
import com.bikeassembly.vo.AndonAlertVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;


@Service
@Slf4j
public class AndonAlertServiceImpl extends ServiceImpl<AndonAlertMapper, AndonAlert> implements AndonAlertService {

    @Autowired
    private AndonAlertMapper andonAlertMapper;
    @Autowired
    private BaseEquipmentMapper baseEquipmentMapper;
    @Autowired
    private BaseWorkUnitMapper baseWorkUnitMapper;

    @Override
    public AndonAlertVO saveAndonAlert(AndonAlertDTO dto) {
        // FK 预校验：设备
        if (dto.getEquipmentId() != null
                && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }
        // FK 预校验：生产单元
        if (dto.getUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getUnitId()) == null) {
            throw new BaseException("生产单元不存在");
        }

        AndonAlert entity = toEntity(dto);
        andonAlertMapper.insert(entity);
        log.info("新增安灯告警成功：alertId={}", entity.getAlertId());

        return toVO(entity);
    }

    @Override
    public AndonAlertVO updateAndonAlert(Long id, AndonAlertDTO dto) {
        AndonAlert existing = andonAlertMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // FK 预校验：设备
        if (dto.getEquipmentId() != null
                && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }
        // FK 预校验：生产单元
        if (dto.getUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getUnitId()) == null) {
            throw new BaseException("生产单元不存在");
        }

        AndonAlert entity = toEntity(dto);
        entity.setAlertId(id);
        andonAlertMapper.updateById(entity);
        log.info("修改安灯告警成功：alertId={}", id);

        AndonAlert updated = andonAlertMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public AndonAlertVO getAndonAlertById(Long id) {
        AndonAlert entity = andonAlertMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<AndonAlertVO> listAndonAlerts(Long page, Long size) {
        Page<AndonAlert> pageParam = new Page<>(page, size);
        IPage<AndonAlert> pageResult = andonAlertMapper.selectPage(pageParam, null);
        List<AndonAlertVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteAndonAlert(Long id) {
        AndonAlert existing = andonAlertMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        andonAlertMapper.deleteById(id);
        log.info("删除安灯告警成功：alertId={}", id);
    }

    private AndonAlert toEntity(AndonAlertDTO dto) {
        AndonAlert entity = new AndonAlert();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private AndonAlertVO toVO(AndonAlert entity) {
        AndonAlertVO vo = new AndonAlertVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
