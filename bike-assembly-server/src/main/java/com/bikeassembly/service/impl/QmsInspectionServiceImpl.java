package com.bikeassembly.service.impl;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.dto.message.QualityMessageDTO;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.enums.InspectionStatus;
import com.bikeassembly.enums.WorkProcessStatus;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.exception.StateMachineException;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import com.bikeassembly.mapper.QmsInspectionMapper;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.service.IdempotencyService;
import com.bikeassembly.service.IdempotentResult;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.MessageProducerService;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.service.QmsInspectionService;
import com.bikeassembly.utils.ScopeValidator;
import com.bikeassembly.vo.QmsInspectionVO;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    private PermissionService permissionService;
    @Autowired
    private ObjectProvider<MessageProducerService> messageProducerProvider;
    @Autowired
    private IdempotencyService idempotencyService;

    private static final ObjectMapper objectMapper = new ObjectMapper();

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

    /**
     * 录入检验结果：更新已有待检质检单，status: 0(待检) → 1(已录入)。
     * 不允许创建新记录，只更新已有 inspectionId 的 result/detailsJson/inspector。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public QmsInspectionVO enterInspectionResult(Long id, QmsInspectionDTO dto) {
        // [幂等保护]
        java.util.LinkedHashMap<String, Object> idmParams = new java.util.LinkedHashMap<>();
        idmParams.put("inspectionId", id);
        idmParams.put("result", dto.getResult());
        idmParams.put("detailsJson", dto.getDetailsJson());
        QmsInspectionVO cachedVo = checkInspectionIdempotency(
                IdempotencyService.ACTION_ENTER_RESULT, idmParams, id);
        if (cachedVo != null) {
            return cachedVo;
        }

        try {
            QmsInspectionVO result = doEnterInspectionResult(id, dto);
            markInspectionIdempotencySuccess(result);
            return result;
        } catch (Exception e) {
            markInspectionIdempotencyFailure();
            throw e;
        }
    }

    private QmsInspectionVO doEnterInspectionResult(Long id, QmsInspectionDTO dto) {
        QmsInspection existing = qmsInspectionMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        InspectionStatus currentStatus = InspectionStatus.fromCode(existing.getStatus());
        if (currentStatus != InspectionStatus.PENDING) {
            if (currentStatus == InspectionStatus.ENTERED) {
                throw new BaseException("该质检单已录入，请确认结果或联系管理员");
            }
            if (currentStatus == InspectionStatus.CONFIRMED) {
                throw new BaseException("该质检单已确认，不可修改");
            }
            throw new BaseException("当前状态不允许录入检验结果");
        }

        // 归属校验：已分配给其他质检员的不能录入
        Long currentUserId = BaseContext.getCurrentId();
        if (existing.getInspectorUserId() != null
                && !existing.getInspectorUserId().equals(currentUserId)) {
            throw new BaseException("该质检单已分配给其他质检员");
        }

        // 原子领取：未分配任务 → 首次录入时原子绑定当前质检员
        if (existing.getInspectorUserId() == null) {
            LambdaUpdateWrapper<QmsInspection> claimWrapper = new LambdaUpdateWrapper<>();
            claimWrapper.eq(QmsInspection::getInspectionId, id)
                       .eq(QmsInspection::getStatus, InspectionStatus.PENDING.getCode())
                       .isNull(QmsInspection::getInspectorUserId)
                       .eq(QmsInspection::getVersion, existing.getVersion())
                       .set(QmsInspection::getInspectorUserId, currentUserId)
                       .set(QmsInspection::getInspector, dto.getInspector())
                       .setSql("version = version + 1");
            int claimRows = qmsInspectionMapper.update(null, claimWrapper);
            if (claimRows == 0) {
                throw new BaseException("该质检单已被其他质检员领取，请刷新后重试");
            }
            // 重新读取最新版本号
            existing = qmsInspectionMapper.selectById(id);
        }

        // 校验质检单绑定了工序执行记录
        if (existing.getProcessRecordId() == null) {
            throw new BaseException("质检单未绑定工序执行记录，无法录入结果");
        }

        // 校验关联工序存在且状态为待检
        ProWorkProcess linkedProcess = proWorkProcessMapper.selectById(existing.getProcessRecordId());
        if (linkedProcess == null) {
            throw new BaseException("未找到质检单关联的工序记录：processRecordId=" + existing.getProcessRecordId());
        }
        if (!WorkProcessStatus.WAIT_INSPECTION.getCode().equals(linkedProcess.getStatus())) {
            throw new BaseException(String.format("关联工序[%d]当前状态为[%s]，不是待检状态，无法录入检验结果",
                    linkedProcess.getProcessRecordId(),
                    WorkProcessStatus.fromCode(linkedProcess.getStatus()).getLabel()));
        }
        if (!existing.getWorkOrderId().equals(linkedProcess.getWorkOrderId())) {
            throw new BaseException("质检单与关联工序的工单不一致");
        }
        if (existing.getProcessId() != null
                && !existing.getProcessId().equals(linkedProcess.getProcessId())) {
            throw new BaseException("质检单与关联工序的工序ID不一致");
        }

        // 校验检验结果
        if (dto.getResult() == null || dto.getResult().isBlank()) {
            throw new BaseException("检验结果不能为空");
        }
        String result = dto.getResult();
        if (!"P".equals(result) && !"F".equals(result)) {
            throw new BaseException("检验结果必须为 P(合格) 或 F(不合格)");
        }

        // 更新质检单：状态、结果、明细、时间
        QmsInspection entity = new QmsInspection();
        entity.setInspectionId(id);
        entity.setStatus(InspectionStatus.ENTERED.getCode());
        entity.setResult(result);
        entity.setDetailsJson(dto.getDetailsJson() != null ? dto.getDetailsJson() : "[]");
        entity.setInspectionTime(dto.getInspectionTime());
        entity.setVersion(existing.getVersion());
        int rows = qmsInspectionMapper.updateById(entity);
        if (rows == 0) {
            throw new BaseException("数据已被其他用户修改，请刷新后重试");
        }
        log.info("录入检验结果成功：inspectionId={}, result={}, inspector={}", id, result, dto.getInspector());

        QmsInspection updated = qmsInspectionMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public QmsInspectionVO updateQmsInspection(Long id, QmsInspectionDTO dto) {
        QmsInspection existing = qmsInspectionMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        // 已确认记录不允许修改
        if (InspectionStatus.CONFIRMED.getCode().equals(existing.getStatus())) {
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

    /**
     * 校验质检单读取归属。
     * 质检员（有 inspection:view 权限）可查看活动质检单；
     * 生产操作员只能查看自己工单的质检单。
     * 此方法在 Controller 确认用户无 view-all 权限后调用。
     */
    @Override
    public void validateInspectionOwnershipForRead(Long inspectionId) {
        QmsInspection inspection = qmsInspectionMapper.selectById(inspectionId);
        if (inspection == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        if (inspection.getWorkOrderId() == null) {
            throw new BaseException("质检单未关联工单");
        }
        ProWorkOrder order = proWorkOrderMapper.selectById(inspection.getWorkOrderId());
        if (order == null) {
            throw new BaseException("工单不存在");
        }
        Long currentUserId = BaseContext.getCurrentId();
        // 工单执行人可以查看自己工单的质检单
        if (currentUserId.equals(order.getAssigneeUserId())) {
            return;
        }
        // PENDING 或 ENTERED 的任务：质检员可查看（inspection:view 权限已在 Controller 验证）
        String status = inspection.getStatus();
        if (InspectionStatus.PENDING.getCode().equals(status)
                || InspectionStatus.ENTERED.getCode().equals(status)) {
            return;
        }
        // CONFIRMED 任务非工单执行人不可查看
        throw new BaseException("您无权查看此质检单");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public QmsInspectionVO confirmInspection(Long id) {
        // [幂等保护]
        java.util.LinkedHashMap<String, Object> idmParams = new java.util.LinkedHashMap<>();
        idmParams.put("inspectionId", id);
        QmsInspectionVO cachedVo = checkInspectionIdempotency(
                IdempotencyService.ACTION_CONFIRM_INSPECTION, idmParams, id);
        if (cachedVo != null) {
            return cachedVo;
        }

        try {
            QmsInspectionVO result = doConfirmInspection(id);
            markInspectionIdempotencySuccess(result);
            return result;
        } catch (Exception e) {
            markInspectionIdempotencyFailure();
            throw e;
        }
    }

    private QmsInspectionVO doConfirmInspection(Long id) {
        QmsInspection existing = qmsInspectionMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从已录入变为已确认
        InspectionStatus currentInspectionStatus = InspectionStatus.fromCode(existing.getStatus());
        if (currentInspectionStatus == InspectionStatus.CONFIRMED) {
            throw new BaseException("该质检单已确认，请勿重复操作");
        }
        if (currentInspectionStatus == InspectionStatus.PENDING) {
            throw new BaseException("待检的质检单请先录入检验结果");
        }
        if (currentInspectionStatus != InspectionStatus.ENTERED) {
            throw new BaseException("当前状态不允许确认操作");
        }

        // 归属校验：只有当前 inspector 可以确认（管理员例外通过 view-all 权限）
        Long currentUserId = BaseContext.getCurrentId();
        if (existing.getInspectorUserId() != null
                && !existing.getInspectorUserId().equals(currentUserId)) {
            boolean isAdmin = permissionService.hasPermission(currentUserId,
                    PermissionConstant.APP_INSPECTION_VIEW_ALL);
            if (!isAdmin) {
                throw new BaseException("只有当前检验人可以确认质检结果");
            }
        }

        // 校验质检单关联了工单和工序
        if (existing.getWorkOrderId() == null || existing.getProcessId() == null) {
            throw new BaseException("质检单缺少工单或工序关联，无法确认");
        }
        QmsInspection entity = new QmsInspection();
        entity.setInspectionId(id);
        entity.setStatus(InspectionStatus.CONFIRMED.getCode());
        entity.setInspectorUserId(currentUserId);
        // 乐观锁：防止并发重复确认
        entity.setVersion(existing.getVersion());
        int rows = qmsInspectionMapper.updateById(entity);
        if (rows == 0) {
            throw new BaseException("数据已被其他用户修改，请刷新后重试");
        }
        log.info("确认质检单成功：inspectionId={}, inspectorUserId={}", id, currentUserId);

        // ====== 联动工序状态机 ======
        syncProcessStatusAfterConfirm(existing);

        QmsInspection updated = qmsInspectionMapper.selectById(id);
        return toVO(updated);
    }

    /**
     * 质检确认后联动更新对应工序的流转状态。
     * 找不到对应 WAIT_INSPECTION 工序时抛出异常，不允许静默成功。
     */
    private void syncProcessStatusAfterConfirm(QmsInspection inspection) {
        // 按 processRecordId 精确查找工序执行记录（不再按 workOrderId+processId 模糊匹配）
        Long processRecordId = inspection.getProcessRecordId();
        if (processRecordId == null) {
            throw new BaseException("质检单未绑定工序执行记录，无法联动");
        }

        ProWorkProcess process = proWorkProcessMapper.selectById(processRecordId);
        if (process == null) {
            throw new BaseException("未找到对应工序记录：processRecordId=" + processRecordId);
        }

        // 校验工序属于同一工单
        if (!inspection.getWorkOrderId().equals(process.getWorkOrderId())) {
            throw new BaseException("质检单与工序记录工单不一致");
        }

        // 校验工序状态为待检
        if (!WorkProcessStatus.WAIT_INSPECTION.getCode().equals(process.getStatus())) {
            throw new StateMachineException(String.format(
                    "工序[%d]当前状态为[%s]，不是待检状态，无法联动质检确认",
                    processRecordId,
                    WorkProcessStatus.fromCode(process.getStatus()).getLabel()));
        }

        // 根据检验结果联动工序
        String result = inspection.getResult();
        if ("P".equalsIgnoreCase(result) || "1".equals(result)) {
            proWorkProcessService.qcPass(processRecordId,
                    "质检单[" + inspection.getInspectionNo() + "]确认合格");
            log.info("质检单确认联动工序质检合格：inspectionId={}, processRecordId={}",
                    inspection.getInspectionId(), processRecordId);
        } else if ("F".equalsIgnoreCase(result) || "2".equals(result)) {
            proWorkProcessService.qcFail(processRecordId,
                    "质检单[" + inspection.getInspectionNo() + "]确认不合格");
            log.info("质检单确认联动工序质检不合格：inspectionId={}, processRecordId={}",
                    inspection.getInspectionId(), processRecordId);
        } else {
            throw new BaseException("质检结果无效：" + result + "，必须为 P(合格) 或 F(不合格)");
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
        // Service 层最终安全边界：重新校验 scope 合法性，防止 Controller 被绕过
        scope = ScopeValidator.requireValid(scope, ScopeValidator.MINE_PENDING_ALL);
        boolean isMine = "mine".equals(scope);
        boolean isPending = "pending".equals(scope);
        boolean hasFilter = (inspectionNo != null && !inspectionNo.isBlank())
                || (itemName != null && !itemName.isBlank())
                || (inspector != null && !inspector.isBlank())
                || isMine || isPending;
        Page<QmsInspection> pageParam = new Page<>(page, size);
        IPage<QmsInspection> pageResult;
        if (hasFilter) {
            Long inspectorUserId = isMine ? BaseContext.getCurrentId() : null;
            Boolean isPendingFilter = isPending ? Boolean.TRUE : null;
            pageResult = qmsInspectionMapper.selectPageByCondition(
                    pageParam, inspectionNo, itemName, inspector, inspectorUserId, isPendingFilter, isMine);
        } else {
            // scope=all 且无其他筛选条件：查询全部（Controller 已校验 all 权限）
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

    // ==================== 幂等保护辅助方法 ====================

    private QmsInspectionVO checkInspectionIdempotency(String action,
                                                        java.util.Map<String, Object> requestParams,
                                                        Long businessId) {
        String idempotencyKey = BaseContext.getIdempotencyKey();
        if (idempotencyKey == null) {
            return null; // 内部调用，跳过
        }

        Long userId = BaseContext.getCurrentId();
        IdempotentResult result = idempotencyService.tryAcquire(
                idempotencyKey, IdempotencyService.BIZ_TYPE_INSPECTION,
                action, requestParams, userId);

        if (result.isDuplicate()) {
            try {
                return objectMapper.readValue(result.getExistingResponse(), QmsInspectionVO.class);
            } catch (Exception e) {
                log.error("解析质检幂等缓存响应失败：recordId={}", result.getRecordId(), e);
                throw new BaseException("系统繁忙，请稍后重试");
            }
        }

        if (result.isProcessing()) {
            throw new BaseException(result.getExistingResponse());
        }

        BaseContext.setIdempotencyKey(idempotencyKey + "::" + result.getRecordId());
        return null;
    }

    private void markInspectionIdempotencySuccess(QmsInspectionVO vo) {
        String keyWithId = BaseContext.getIdempotencyKey();
        if (keyWithId == null || !keyWithId.contains("::")) return;
        try {
            String[] parts = keyWithId.split("::", 2);
            long recordId = Long.parseLong(parts[1]);
            String responseJson = objectMapper.writeValueAsString(vo);
            idempotencyService.markSuccess(recordId, vo.getInspectionId(), responseJson);
        } catch (Exception e) {
            log.error("标记质检幂等成功失败（不影响业务）：inspectionId={}", vo.getInspectionId(), e);
        }
    }

    private void markInspectionIdempotencyFailure() {
        String keyWithId = BaseContext.getIdempotencyKey();
        if (keyWithId == null || !keyWithId.contains("::")) return;
        try {
            String[] parts = keyWithId.split("::", 2);
            long recordId = Long.parseLong(parts[1]);
            idempotencyService.markFailure(recordId, 0, "business_error");
        } catch (Exception e) {
            log.error("标记质检幂等失败异常", e);
        }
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
