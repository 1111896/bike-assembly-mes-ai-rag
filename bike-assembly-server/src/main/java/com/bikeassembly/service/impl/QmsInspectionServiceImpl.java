package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.dto.message.QualityMessageDTO;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.QmsInspectionMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.MessageProducerService;
import com.bikeassembly.service.QmsInspectionService;
import com.bikeassembly.vo.QmsInspectionVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import java.util.List;

import java.util.stream.Collectors;

@Service
@Slf4j
public class QmsInspectionServiceImpl extends ServiceImpl<QmsInspectionMapper, QmsInspection> implements QmsInspectionService {

    @Autowired
    private QmsInspectionMapper qmsInspectionMapper;
    @Autowired
    private ProWorkOrderMapper proWorkOrderMapper;
    @Autowired
    private ObjectProvider<MessageProducerService> messageProducerProvider;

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

        // 发送 RabbitMQ 质检消息（RabbitMQ 未启用时优雅降级）
        sendQualityMessageSafely(entity);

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
    public PageResult<QmsInspectionVO> listQmsInspections(Long page, Long size, String inspectionNo, String itemName, String inspector) {
        boolean hasFilter = (inspectionNo != null && !inspectionNo.isBlank())
                || (itemName != null && !itemName.isBlank())
                || (inspector != null && !inspector.isBlank());
        Page<QmsInspection> pageParam = new Page<>(page, size);
        IPage<QmsInspection> pageResult;
        if (hasFilter) {
            pageResult = qmsInspectionMapper.selectPageByCondition(pageParam, inspectionNo, itemName, inspector);
        } else {
            pageResult = qmsInspectionMapper.selectPage(pageParam, null);
        }
        List<QmsInspectionVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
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

    /**
     * 安全发送质检单创建消息。
     * <p>
     * 当 RabbitMQ 未启用（{@code app.rabbitmq.enabled=false}）时，
     * {@code MessageProducerService} Bean 不存在，通过 {@code ObjectProvider} 优雅降级。
     * 发送失败不影响主业务创建结果。
     */
    private void sendQualityMessageSafely(QmsInspection entity) {
        try {
            MessageProducerService producer = messageProducerProvider.getIfAvailable();
            if (producer == null) {
                log.debug("RabbitMQ 未启用，跳过质检消息发送：inspectionId={}", entity.getInspectionId());
                return;
            }
            QualityMessageDTO message = QualityMessageDTO.builder()
                    .inspectionId(entity.getInspectionId())
                    .workOrderId(entity.getWorkOrderId())
                    .result(entity.getResult())
                    .eventType("QMS_INSPECTION_CREATED")
                    .createTime(LocalDateTime.now())
                    .build();
            producer.sendQualityMessage(message);
        } catch (Exception e) {
            log.warn("质检消息发送失败（不影响主业务）：inspectionId={}, error={}",
                    entity.getInspectionId(), e.getMessage(), e);
        }
    }
}
