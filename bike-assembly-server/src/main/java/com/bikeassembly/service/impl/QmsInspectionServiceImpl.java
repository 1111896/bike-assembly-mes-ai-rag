package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.dto.message.QualityMessageDTO;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.enums.WorkProcessStatus;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import com.bikeassembly.mapper.QmsInspectionMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.MessageProducerService;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.service.QmsInspectionService;
import com.bikeassembly.vo.QmsInspectionVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private ProWorkProcessMapper proWorkProcessMapper;
    @Autowired
    private ProWorkProcessService proWorkProcessService;
    @Autowired
    private ObjectProvider<MessageProducerService> messageProducerProvider;

    /**
     * 质检状态机：
     * 0 = 待检 → 1 = 已录入 → 2 = 已确认
     */
    private static final String STATUS_PENDING = "0";
    private static final String STATUS_ENTERED = "1";
    private static final String STATUS_CONFIRMED = "2";

    @Override
    public QmsInspectionVO saveQmsInspection(QmsInspectionDTO dto) {
        checkInspectionNoUnique(dto.getInspectionNo(), null);

        if (dto.getWorkOrderId() != null
                && proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }

        QmsInspection entity = toEntity(dto);
        qmsInspectionMapper.insert(entity);
        log.info("新增质检单成功：inspectionId={}, inspectionNo={}", entity.getInspectionId(), entity.getInspectionNo());

        sendQualityMessageSafely(entity);

        return toVO(entity);
    }

    @Override
    public QmsInspectionVO updateQmsInspection(Long id, QmsInspectionDTO dto) {
        QmsInspection existing = qmsInspectionMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        // 已确认记录不允许修改
        if (STATUS_CONFIRMED.equals(existing.getStatus())) {
            throw new BaseException("已确认的质检单不可修改");
        }

        checkInspectionNoUnique(dto.getInspectionNo(), id);

        if (dto.getWorkOrderId() != null
                && proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }

        // 禁止前端传入 user_id 字段
        dto.setInspectorUserId(null);

        QmsInspection entity = toEntity(dto);
        entity.setInspectionId(id);
        qmsInspectionMapper.updateById(entity);
        log.info("修改质检单成功：inspectionId={}", id);

        QmsInspection updated = qmsInspectionMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QmsInspectionVO confirmInspection(Long id) {
        QmsInspection existing = qmsInspectionMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从已录入变为已确认
        if (!STATUS_ENTERED.equals(existing.getStatus())) {
            if (STATUS_CONFIRMED.equals(existing.getStatus())) {
                throw new BaseException("该质检单已确认，请勿重复操作");
            }
            if (STATUS_PENDING.equals(existing.getStatus())) {
                throw new BaseException("待检的质检单请先录入检验结果");
            }
            throw new BaseException("当前状态不允许确认操作");
        }

        Long currentUserId = BaseContext.getCurrentId();
        QmsInspection entity = new QmsInspection();
        entity.setInspectionId(id);
        entity.setStatus(STATUS_CONFIRMED);
        entity.setInspectorUserId(currentUserId);
        // 乐观锁：防止并发重复确认
        entity.setVersion(existing.getVersion());
        int rows = qmsInspectionMapper.updateById(entity);
        if (rows == 0) {
            throw new BaseException("数据已被其他用户修改，请刷新后重试");
        }
        log.info("确认质检单成功：inspectionId={}, inspectorUserId={}", id, currentUserId);

        // ====== 联动工序状态机 ======
        trySyncProcessStatus(existing);

        QmsInspection updated = qmsInspectionMapper.selectById(id);
        return toVO(updated);
    }

    /**
     * 质检确认后联动更新对应工序的流转状态。
     */
    private void trySyncProcessStatus(QmsInspection inspection) {
        if (inspection.getWorkOrderId() == null || inspection.getProcessId() == null) {
            return;
        }
        // 查找对应工单+工序、处于待检状态的工序流转记录
        ProWorkProcess process = proWorkProcessMapper.selectOne(
                new LambdaQueryWrapper<ProWorkProcess>()
                        .eq(ProWorkProcess::getWorkOrderId, inspection.getWorkOrderId())
                        .eq(ProWorkProcess::getProcessId, inspection.getProcessId())
                        .eq(ProWorkProcess::getStatus, WorkProcessStatus.WAIT_INSPECTION.getCode())
                        .last("LIMIT 1"));
        if (process == null) {
            log.debug("未找到待检状态的工序流转记录：workOrderId={}, processId={}",
                    inspection.getWorkOrderId(), inspection.getProcessId());
            return;
        }
        // 根据检验结果联动工序
        String result = inspection.getResult();
        if ("P".equalsIgnoreCase(result) || "1".equals(result) || "合格".equals(result)) {
            proWorkProcessService.qcPass(process.getProcessRecordId(),
                    "质检单[" + inspection.getInspectionNo() + "]确认通过");
            log.info("质检单确认联动工序质检通过：inspectionId={}, processRecordId={}",
                    inspection.getInspectionId(), process.getProcessRecordId());
        } else if ("F".equalsIgnoreCase(result) || "2".equals(result) || "不合格".equals(result)) {
            proWorkProcessService.qcFail(process.getProcessRecordId(),
                    "质检单[" + inspection.getInspectionNo() + "]确认不合格");
            log.info("质检单确认联动工序质检不合格：inspectionId={}, processRecordId={}",
                    inspection.getInspectionId(), process.getProcessRecordId());
        }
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
    public PageResult<QmsInspectionVO> listQmsInspections(Long page, Long size, String inspectionNo, String itemName, String inspector, String scope) {
        // dataScope=ALL 的用户（管理员等），mine 等同于 all
        boolean isMine = "mine".equals(scope) && !"ALL".equals(BaseContext.getCurrentDataScope());
        boolean hasFilter = (inspectionNo != null && !inspectionNo.isBlank())
                || (itemName != null && !itemName.isBlank())
                || (inspector != null && !inspector.isBlank())
                || isMine;
        Page<QmsInspection> pageParam = new Page<>(page, size);
        IPage<QmsInspection> pageResult;
        if (hasFilter) {
            Long inspectorUserId = null;
            if (isMine) {
                inspectorUserId = BaseContext.getCurrentId();
            }
            pageResult = qmsInspectionMapper.selectPageByCondition(pageParam, inspectionNo, itemName, inspector, inspectorUserId);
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
