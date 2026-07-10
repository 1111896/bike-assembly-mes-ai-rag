package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.QmsInspectionMapper;
import com.bikeassembly.service.QmsInspectionService;
import com.bikeassembly.vo.QmsInspectionVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class QmsInspectionServiceImpl extends ServiceImpl<QmsInspectionMapper, QmsInspection> implements QmsInspectionService {

    @Autowired
    private QmsInspectionMapper qmsInspectionMapper;
    @Autowired
    private ProWorkOrderMapper proWorkOrderMapper;

    @Override
    public QmsInspectionVO saveQmsInspection(QmsInspectionDTO dto) {
        checkInspectionNoUnique(dto.getInspectionNo(), null);

        // FK 预校验：工单
        if (dto.getWorkOrderId() != null
                && proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }

        QmsInspection entity = toEntity(dto);
        qmsInspectionMapper.insert(entity);
        log.info("新增质检单成功：inspectionId={}, inspectionNo={}", entity.getInspectionId(), entity.getInspectionNo());

        return toVO(entity);
    }

    @Override
    public QmsInspectionVO updateQmsInspection(Long id, QmsInspectionDTO dto) {
        QmsInspection existing = qmsInspectionMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        checkInspectionNoUnique(dto.getInspectionNo(), id);

        // FK 预校验：工单
        if (dto.getWorkOrderId() != null
                && proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }

        QmsInspection entity = toEntity(dto);
        entity.setInspectionId(id);
        qmsInspectionMapper.updateById(entity);
        log.info("修改质检单成功：inspectionId={}", id);

        QmsInspection updated = qmsInspectionMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public QmsInspectionVO getQmsInspectionById(Long id) {
        QmsInspection entity = qmsInspectionMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public List<QmsInspectionVO> listQmsInspections(String inspectionNo, String itemName, String inspector) {
        boolean hasFilter = (inspectionNo != null && !inspectionNo.isBlank())
                || (itemName != null && !itemName.isBlank())
                || (inspector != null && !inspector.isBlank());
        List<QmsInspection> entities;
        if (hasFilter) {
            entities = qmsInspectionMapper.selectListByCondition(inspectionNo, itemName, inspector);
        } else {
            entities = qmsInspectionMapper.selectList(null);
        }
        return entities.stream().map(this::toVO).toList();
    }

    @Override
    public void deleteQmsInspection(Long id) {
        QmsInspection existing = qmsInspectionMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        int refCount = qmsInspectionMapper.countReferences(id);
        if (refCount > 0) {
            throw new BaseException("该质检单被 " + refCount + " 条缺陷记录引用，无法删除");
        }

        qmsInspectionMapper.deleteById(id);
        log.info("删除质检单成功：inspectionId={}", id);
    }

    private void checkInspectionNoUnique(String inspectionNo, Long excludeId) {
        LambdaQueryWrapper<QmsInspection> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QmsInspection::getInspectionNo, inspectionNo);
        if (excludeId != null) {
            wrapper.ne(QmsInspection::getInspectionId, excludeId);
        }
        if (qmsInspectionMapper.selectCount(wrapper) > 0) {
            throw new BaseException("质检单号已存在：" + inspectionNo);
        }
    }

    private QmsInspection toEntity(QmsInspectionDTO dto) {
        QmsInspection entity = new QmsInspection();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private QmsInspectionVO toVO(QmsInspection entity) {
        QmsInspectionVO vo = new QmsInspectionVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
