package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.BaseProcessMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.vo.ProWorkProcessVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

import java.util.stream.Collectors;

@Service
@Slf4j
public class ProWorkProcessServiceImpl extends ServiceImpl<ProWorkProcessMapper, ProWorkProcess> implements ProWorkProcessService {

    @Autowired
    private ProWorkProcessMapper proWorkProcessMapper;

    @Autowired
    private ProWorkOrderMapper proWorkOrderMapper;

    @Autowired
    private BaseProcessMapper baseProcessMapper;

    @Autowired
    private BaseEquipmentMapper baseEquipmentMapper;

    @Override
    public ProWorkProcessVO saveProWorkProcess(ProWorkProcessDTO dto) {
        // FK 校验：工单是否存在
        if (dto.getWorkOrderId() == null || proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }
        // FK 校验：工序是否存在
        if (dto.getProcessId() == null || baseProcessMapper.selectById(dto.getProcessId()) == null) {
            throw new BaseException("工序不存在");
        }
        // FK 校验：设备（非空时）是否存在
        if (dto.getEquipmentId() != null && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }

        ProWorkProcess entity = toEntity(dto);
        proWorkProcessMapper.insert(entity);
        log.info("新增生产工序记录成功：processRecordId={}", entity.getProcessRecordId());

        return toVO(entity);
    }

    @Override
    public ProWorkProcessVO updateProWorkProcess(Long id, ProWorkProcessDTO dto) {
        ProWorkProcess existing = proWorkProcessMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // FK 校验：工单（非空时）是否存在
        if (dto.getWorkOrderId() != null && proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }
        // FK 校验：工序（非空时）是否存在
        if (dto.getProcessId() != null && baseProcessMapper.selectById(dto.getProcessId()) == null) {
            throw new BaseException("工序不存在");
        }
        // FK 校验：设备（非空时）是否存在
        if (dto.getEquipmentId() != null && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }

        ProWorkProcess entity = toEntity(dto);
        entity.setProcessRecordId(id);
        proWorkProcessMapper.updateById(entity);
        log.info("修改生产工序记录成功：processRecordId={}", id);

        ProWorkProcess updated = proWorkProcessMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public ProWorkProcessVO getProWorkProcessById(Long id) {
        ProWorkProcess entity = proWorkProcessMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<ProWorkProcessVO> listProWorkProcesses(Long page, Long size) {
        Page<ProWorkProcess> pageParam = new Page<>(page, size);
        IPage<ProWorkProcess> pageResult = proWorkProcessMapper.selectPage(pageParam, null);
        List<ProWorkProcessVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteProWorkProcess(Long id) {
        ProWorkProcess existing = proWorkProcessMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        proWorkProcessMapper.deleteById(id);
        log.info("删除生产工序记录成功：processRecordId={}", id);
    }

    private ProWorkProcess toEntity(ProWorkProcessDTO dto) {
        ProWorkProcess entity = new ProWorkProcess();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private ProWorkProcessVO toVO(ProWorkProcess entity) {
        ProWorkProcessVO vo = new ProWorkProcessVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
