package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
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

    /**
     * 工序报工状态机：
     * 0 = 待开始 → 1 = 进行中 → 2 = 已完成
     */
    private static final String STATUS_PENDING = "0";
    private static final String STATUS_IN_PROGRESS = "1";
    private static final String STATUS_COMPLETED = "2";

    @Override
    public ProWorkProcessVO saveProWorkProcess(ProWorkProcessDTO dto) {
        checkBusinessRules(dto);
        // FK 校验
        if (dto.getWorkOrderId() == null || proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }
        if (dto.getProcessId() == null || baseProcessMapper.selectById(dto.getProcessId()) == null) {
            throw new BaseException("工序不存在");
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
        // 已完成记录不允许修改
        if (STATUS_COMPLETED.equals(existing.getStatus())) {
            throw new BaseException("已完成的工序记录不可修改");
        }

        checkBusinessRules(dto);

        // 禁止前端传入 user_id 字段
        dto.setOperatorUserId(null);

        ProWorkProcess entity = toEntity(dto);
        entity.setProcessRecordId(id);
        proWorkProcessMapper.updateById(entity);
        log.info("修改生产工序记录成功：processRecordId={}", id);

        ProWorkProcess updated = proWorkProcessMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO startProWorkProcess(Long id) {
        ProWorkProcess existing = proWorkProcessMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从待开始变为进行中
        if (!STATUS_PENDING.equals(existing.getStatus())) {
            if (STATUS_IN_PROGRESS.equals(existing.getStatus())) {
                throw new BaseException("该工序已在进行中，请勿重复开始");
            }
            if (STATUS_COMPLETED.equals(existing.getStatus())) {
                throw new BaseException("已完成的工序不可重新开始");
            }
            throw new BaseException("当前状态不允许开始操作");
        }

        // 归属校验：只能开始自己的工序
        Long currentUserId = BaseContext.getCurrentId();
        if (existing.getOperatorUserId() != null && !existing.getOperatorUserId().equals(currentUserId)) {
            throw new BaseException("只能开始自己创建的工序记录");
        }

        Long userId = BaseContext.getCurrentId();
        ProWorkProcess entity = new ProWorkProcess();
        entity.setProcessRecordId(id);
        entity.setStatus(STATUS_IN_PROGRESS);
        entity.setStartTime(LocalDateTime.now());
        entity.setOperatorUserId(userId);
        proWorkProcessMapper.updateById(entity);
        log.info("开始工序成功：processRecordId={}, userId={}", id, userId);

        ProWorkProcess updated = proWorkProcessMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO completeProWorkProcess(Long id) {
        ProWorkProcess existing = proWorkProcessMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从进行中变为已完成
        if (!STATUS_IN_PROGRESS.equals(existing.getStatus())) {
            if (STATUS_COMPLETED.equals(existing.getStatus())) {
                throw new BaseException("该工序已完成，请勿重复操作");
            }
            if (STATUS_PENDING.equals(existing.getStatus())) {
                throw new BaseException("待开始的工序请先开始");
            }
            throw new BaseException("当前状态不允许完成操作");
        }

        // 归属校验：只能完成自己的工序
        Long currentUserId = BaseContext.getCurrentId();
        if (existing.getOperatorUserId() != null && !existing.getOperatorUserId().equals(currentUserId)) {
            throw new BaseException("只能完成自己创建的工序记录");
        }

        ProWorkProcess entity = new ProWorkProcess();
        entity.setProcessRecordId(id);
        entity.setStatus(STATUS_COMPLETED);
        entity.setEndTime(LocalDateTime.now());
        proWorkProcessMapper.updateById(entity);
        log.info("完成工序成功：processRecordId={}, userId={}", id, currentUserId);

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
    public PageResult<ProWorkProcessVO> listProWorkProcesses(Long page, Long size, String scope) {
        Page<ProWorkProcess> pageParam = new Page<>(page, size);
        IPage<ProWorkProcess> pageResult;

        // dataScope=ALL 的用户（管理员等），mine 等同于 all
        if ("mine".equals(scope) && !"ALL".equals(BaseContext.getCurrentDataScope())) {
            Long currentUserId = BaseContext.getCurrentId();
            pageResult = proWorkProcessMapper.selectPageByCondition(pageParam, currentUserId);
        } else {
            pageResult = proWorkProcessMapper.selectPage(pageParam, null);
        }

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

    private void checkBusinessRules(ProWorkProcessDTO dto) {
        // FK 校验：设备（非空时）是否存在
        if (dto.getEquipmentId() != null && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }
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
