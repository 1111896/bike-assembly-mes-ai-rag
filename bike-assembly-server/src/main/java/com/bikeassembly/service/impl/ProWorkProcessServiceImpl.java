package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.entity.BaseRoute;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.enums.StatusTransitionValidator;
import com.bikeassembly.enums.WorkOrderStatus;
import com.bikeassembly.enums.WorkProcessStatus;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.exception.StateMachineException;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.BaseProcessMapper;
import com.bikeassembly.mapper.BaseRouteMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.service.StatusTransitionLogService;
import com.bikeassembly.vo.ProWorkProcessVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ProWorkProcessServiceImpl extends ServiceImpl<ProWorkProcessMapper, ProWorkProcess>
        implements ProWorkProcessService {

    @Autowired
    private ProWorkProcessMapper proWorkProcessMapper;
    @Autowired
    private ProWorkOrderMapper proWorkOrderMapper;
    @Autowired
    private BaseProcessMapper baseProcessMapper;
    @Autowired
    private BaseEquipmentMapper baseEquipmentMapper;
    @Autowired
    private BaseRouteMapper baseRouteMapper;
    @Autowired
    private StatusTransitionLogService statusTransitionLogService;
    @Autowired
    private ProWorkOrderServiceImpl proWorkOrderServiceImpl;

    private static final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== 基础 CRUD ====================

    @Override
    public ProWorkProcessVO saveProWorkProcess(ProWorkProcessDTO dto) {
        checkBusinessRules(dto);

        if (dto.getWorkOrderId() == null || proWorkOrderMapper.selectById(dto.getWorkOrderId()) == null) {
            throw new BaseException("工单不存在");
        }
        if (dto.getProcessId() == null || baseProcessMapper.selectById(dto.getProcessId()) == null) {
            throw new BaseException("工序不存在");
        }

        ProWorkProcess entity = toEntity(dto);
        // 新创建的工序记录默认为 PENDING
        if (entity.getStatus() == null) {
            entity.setStatus(WorkProcessStatus.PENDING.getCode());
        }
        // 尝试从工艺路线解析工序顺序号
        if (entity.getStepSeq() == null || entity.getStepSeq() == 0) {
            entity.setStepSeq(resolveStepSeq(dto.getWorkOrderId(), dto.getProcessId()));
        }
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
        // 终端状态不允许修改
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());
        if (currentStatus.isTerminal()) {
            throw new BaseException("已" + currentStatus.getLabel() + "的工序记录不可修改");
        }

        checkBusinessRules(dto);

        dto.setOperatorUserId(null);

        ProWorkProcess entity = toEntity(dto);
        entity.setProcessRecordId(id);
        entity.setVersion(existing.getVersion());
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
    public PageResult<ProWorkProcessVO> listProWorkProcesses(Long page, Long size, String scope) {
        Page<ProWorkProcess> pageParam = new Page<>(page, size);
        IPage<ProWorkProcess> pageResult;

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

    // ==================== 状态机：开始工序 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO startProWorkProcess(Long id) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 工单必须处于可生产状态
        validateWorkOrderActive(existing.getWorkOrderId());

        // 只能从 READY 开始
        if (currentStatus != WorkProcessStatus.READY) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有可开工的工序才能开始", id, currentStatus.getLabel()));
        }

        // 前序工序校验
        validatePredecessorCompletion(existing.getWorkOrderId(), existing.getStepSeq());

        requireProcessTransition(currentStatus, WorkProcessStatus.IN_PROGRESS, id);

        optimisticUpdate(id, existing.getVersion(),
                WorkProcessStatus.IN_PROGRESS.getCode(), LocalDateTime.now(), BaseContext.getCurrentId());

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.IN_PROGRESS.getCode(), "start", null);

        // 首道工序开工 → 工单自动进入 IN_PROGRESS
        if (existing.getStepSeq() != null && existing.getStepSeq() == 1) {
            proWorkOrderServiceImpl.onFirstProcessStarted(existing.getWorkOrderId());
        }

        log.info("开始工序成功：processRecordId={}, userId={}", id, BaseContext.getCurrentId());
        return getByIdAsVO(id);
    }

    // ==================== 状态机：报工完成（无需质检） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO completeProWorkProcess(Long id) {
        // 兼容旧接口：简单完成 → 报工完成
        return reportComplete(id, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reportComplete(Long id, BigDecimal reportQty) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.IN_PROGRESS) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有进行中的工序才能报工完成", id, currentStatus.getLabel()));
        }

        validateWorkOrderActive(existing.getWorkOrderId());

        requireProcessTransition(currentStatus, WorkProcessStatus.COMPLETED, id);

        optimisticUpdateWithReport(id, existing.getVersion(),
                WorkProcessStatus.COMPLETED.getCode(), reportQty, null, null);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.COMPLETED.getCode(), "report_complete", null);

        // 自动推进下一道工序
        advanceToNextProcess(existing.getWorkOrderId(), existing.getStepSeq());

        log.info("报工完成成功：processRecordId={}, reportQty={}", id, reportQty);
        return getByIdAsVO(id);
    }

    // ==================== 状态机：报工并送检 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reportWithInspection(Long id, BigDecimal reportQty, String qcResultNote) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.IN_PROGRESS) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有进行中的工序才能报工送检", id, currentStatus.getLabel()));
        }

        validateWorkOrderActive(existing.getWorkOrderId());

        requireProcessTransition(currentStatus, WorkProcessStatus.WAIT_INSPECTION, id);

        optimisticUpdateWithReport(id, existing.getVersion(),
                WorkProcessStatus.WAIT_INSPECTION.getCode(), reportQty, "0", qcResultNote);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.WAIT_INSPECTION.getCode(),
                "report_with_qc", qcResultNote);

        log.info("报工送检成功：processRecordId={}, reportQty={}", id, reportQty);
        return getByIdAsVO(id);
    }

    // ==================== 状态机：质检 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO qcPass(Long id, String qcNote) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.WAIT_INSPECTION) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有待检的工序才能质检", id, currentStatus.getLabel()));
        }

        requireProcessTransition(currentStatus, WorkProcessStatus.QUALIFIED, id);

        // 质检通过：WAIT_INSPECTION → QUALIFIED
        optimisticUpdateWithQc(id, existing.getVersion(),
                WorkProcessStatus.QUALIFIED.getCode(), "1", qcNote);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.QUALIFIED.getCode(), "qc_pass", qcNote);

        // 自动流转：QUALIFIED → COMPLETED
        ProWorkProcess qualified = proWorkProcessMapper.selectById(id);
        optimisticUpdate(id, qualified.getVersion(),
                WorkProcessStatus.COMPLETED.getCode(), null, null);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                WorkProcessStatus.QUALIFIED.getCode(), WorkProcessStatus.COMPLETED.getCode(),
                "qualified_complete", null);

        // 自动推进下一道工序
        advanceToNextProcess(existing.getWorkOrderId(), existing.getStepSeq());

        log.info("质检通过并完成：processRecordId={}", id);
        return getByIdAsVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO qcFail(Long id, String qcNote) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.WAIT_INSPECTION) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有待检的工序才能质检", id, currentStatus.getLabel()));
        }

        requireProcessTransition(currentStatus, WorkProcessStatus.REJECTED, id);

        optimisticUpdateWithQc(id, existing.getVersion(),
                WorkProcessStatus.REJECTED.getCode(), "2", qcNote);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.REJECTED.getCode(), "qc_fail", qcNote);

        log.info("质检不合格：processRecordId={}", id);
        return getByIdAsVO(id);
    }

    // ==================== 状态机：返工 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reworkStart(Long id) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.REJECTED) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有检验不合格的工序才能发起返工", id, currentStatus.getLabel()));
        }

        requireProcessTransition(currentStatus, WorkProcessStatus.REWORK, id);

        // 返工次数 +1
        int newReworkCount = (existing.getReworkCount() != null ? existing.getReworkCount() : 0) + 1;

        LambdaQueryWrapper<ProWorkProcess> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProWorkProcess::getProcessRecordId, id)
               .eq(ProWorkProcess::getVersion, existing.getVersion());

        ProWorkProcess update = new ProWorkProcess();
        update.setStatus(WorkProcessStatus.REWORK.getCode());
        update.setReworkCount(newReworkCount);
        update.setStartTime(LocalDateTime.now());

        optimisticUpdateEntity(id, existing.getVersion(), update);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.REWORK.getCode(), "rework_start",
                "第" + newReworkCount + "次返工");

        log.info("开始返工：processRecordId={}, reworkCount={}", id, newReworkCount);
        return getByIdAsVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reworkComplete(Long id, BigDecimal reportQty) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.REWORK) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有返工中的工序才能完成返工", id, currentStatus.getLabel()));
        }

        // 返工完成后必须重新进入待检状态（不可直接完成）
        requireProcessTransition(currentStatus, WorkProcessStatus.WAIT_INSPECTION, id);

        ProWorkProcess update = new ProWorkProcess();
        update.setStatus(WorkProcessStatus.WAIT_INSPECTION.getCode());
        update.setQcResult("3"); // 待复检
        update.setEndTime(LocalDateTime.now());
        if (reportQty != null) {
            update.setReportQty(reportQty);
        }

        optimisticUpdateEntity(id, existing.getVersion(), update);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.WAIT_INSPECTION.getCode(),
                "rework_complete", "返工完成，待复检");

        log.info("返工完成，待复检：processRecordId={}", id);
        return getByIdAsVO(id);
    }

    // ==================== 状态机：跳过/取消 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO skipProcess(Long id, String remark) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.PENDING && currentStatus != WorkProcessStatus.READY) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有待开始或可开工的工序才能跳过", id, currentStatus.getLabel()));
        }

        optimisticUpdateStatusOnly(id, existing.getVersion(), WorkProcessStatus.SKIPPED.getCode());

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.SKIPPED.getCode(), "skip", remark);

        // 被跳过的工序也要触发推进下一道
        advanceToNextProcess(existing.getWorkOrderId(), existing.getStepSeq());

        log.info("跳过工序：processRecordId={}, remark={}", id, remark);
        return getByIdAsVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO cancelProcess(Long id, String remark) {
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        if (currentStatus != WorkProcessStatus.PENDING) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有待开始的工序才能取消", id, currentStatus.getLabel()));
        }

        optimisticUpdateStatusOnly(id, existing.getVersion(), WorkProcessStatus.CANCELLED.getCode());

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.CANCELLED.getCode(), "cancel", remark);

        log.info("取消工序：processRecordId={}, remark={}", id, remark);
        return getByIdAsVO(id);
    }

    // ==================== 私有辅助方法 ====================

    private ProWorkProcess getByIdOrThrow(Long id) {
        ProWorkProcess entity = proWorkProcessMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return entity;
    }

    private ProWorkProcessVO getByIdAsVO(Long id) {
        return toVO(proWorkProcessMapper.selectById(id));
    }

    /**
     * 校验工单是否处于可生产状态。
     */
    private void validateWorkOrderActive(Long workOrderId) {
        ProWorkOrder order = proWorkOrderMapper.selectById(workOrderId);
        if (order == null) return;
        WorkOrderStatus orderStatus = WorkOrderStatus.fromCode(order.getStatus());
        if (!orderStatus.isProductionActive()) {
            throw new StateMachineException(
                    String.format("工单[%d]当前状态为[%s]，不允许生产操作", workOrderId, orderStatus.getLabel()));
        }
        if (orderStatus == WorkOrderStatus.PAUSED) {
            throw new StateMachineException("工单已暂停，请先恢复后再操作");
        }
    }

    /**
     * 校验前序工序是否已完成。
     */
    private void validatePredecessorCompletion(Long workOrderId, int stepSeq) {
        if (stepSeq <= 1) return;

        ProWorkProcess predecessor = getOne(new LambdaQueryWrapper<ProWorkProcess>()
                .eq(ProWorkProcess::getWorkOrderId, workOrderId)
                .eq(ProWorkProcess::getStepSeq, stepSeq - 1));

        if (predecessor == null) {
            log.warn("前序工序不存在：workOrderId={}, stepSeq={}", workOrderId, stepSeq);
            return;
        }

        WorkProcessStatus predStatus = WorkProcessStatus.fromCode(predecessor.getStatus());
        if (predStatus != WorkProcessStatus.COMPLETED && predStatus != WorkProcessStatus.SKIPPED) {
            throw new StateMachineException(MessageConstant.PREDECESSOR_NOT_COMPLETED);
        }
    }

    /**
     * 前序完成后，自动将下一道工序标记为 READY。
     * 如果没有下一道工序，判断工单是否全部完成。
     */
    private void advanceToNextProcess(Long workOrderId, int completedStepSeq) {
        ProWorkProcess next = getOne(new LambdaQueryWrapper<ProWorkProcess>()
                .eq(ProWorkProcess::getWorkOrderId, workOrderId)
                .eq(ProWorkProcess::getStepSeq, completedStepSeq + 1));

        if (next != null) {
            if (WorkProcessStatus.PENDING.getCode().equals(next.getStatus())) {
                optimisticUpdateStatusOnly(next.getProcessRecordId(), next.getVersion(),
                        WorkProcessStatus.READY.getCode());

                statusTransitionLogService.logTransition("WORK_PROCESS", next.getProcessRecordId(),
                        WorkProcessStatus.PENDING.getCode(), WorkProcessStatus.READY.getCode(),
                        "mark_ready", "前序工序完成自动触发");
                log.info("自动标记下一道工序可开工：processRecordId={}, stepSeq={}",
                        next.getProcessRecordId(), completedStepSeq + 1);
            }
        } else {
            // 没有下一道工序 — 判断工单所有工序是否都已终端
            autoCompleteWorkOrderIfAllDone(workOrderId);
        }
    }

    /**
     * 如果工单所有工序都已到达终端状态，自动完工。
     */
    private void autoCompleteWorkOrderIfAllDone(Long workOrderId) {
        List<ProWorkProcess> allProcesses = list(new LambdaQueryWrapper<ProWorkProcess>()
                .eq(ProWorkProcess::getWorkOrderId, workOrderId));

        boolean allDone = allProcesses.stream().allMatch(p -> {
            try {
                return WorkProcessStatus.fromCode(p.getStatus()).isTerminal();
            } catch (Exception e) {
                return false;
            }
        });

        if (allDone && !allProcesses.isEmpty()) {
            proWorkOrderServiceImpl.onLastProcessCompleted(workOrderId);
        }
    }

    /**
     * 从工艺路线 steps_json 中解析工序的顺序号。
     */
    private int resolveStepSeq(Long workOrderId, Long processId) {
        try {
            ProWorkOrder order = proWorkOrderMapper.selectById(workOrderId);
            if (order == null || order.getRouteId() == null) return 0;

            BaseRoute route = baseRouteMapper.selectById(order.getRouteId());
            if (route == null || route.getStepsJson() == null) return 0;

            JsonNode steps = objectMapper.readTree(route.getStepsJson());
            if (!steps.isArray()) return 0;

            for (int i = 0; i < steps.size(); i++) {
                JsonNode step = steps.get(i);
                if (step.has("processId")
                        && step.get("processId").asLong() == processId.longValue()) {
                    return step.has("seq") ? step.get("seq").asInt() : (i + 1);
                }
            }
        } catch (Exception e) {
            log.warn("解析工艺路线工序顺序失败：workOrderId={}, processId={}", workOrderId, processId, e);
        }
        return 0;
    }

    // ==================== 乐观锁更新方法 ====================

    private void optimisticUpdateStatusOnly(Long id, Integer expectedVersion, String newStatus) {
        ProWorkProcess update = new ProWorkProcess();
        update.setProcessRecordId(id);
        update.setStatus(newStatus);
        update.setVersion(expectedVersion);
        int rows = proWorkProcessMapper.updateById(update);
        if (rows == 0) {
            throw new StateMachineException(MessageConstant.DATA_CONCURRENT_MODIFIED);
        }
    }

    private void optimisticUpdate(Long id, Integer expectedVersion,
                                   String newStatus, LocalDateTime startTime, Long operatorUserId) {
        ProWorkProcess update = new ProWorkProcess();
        update.setProcessRecordId(id);
        update.setStatus(newStatus);
        if (startTime != null) update.setStartTime(startTime);
        if (operatorUserId != null) update.setOperatorUserId(operatorUserId);
        update.setVersion(expectedVersion);
        int rows = proWorkProcessMapper.updateById(update);
        if (rows == 0) {
            throw new StateMachineException(MessageConstant.DATA_CONCURRENT_MODIFIED);
        }
    }

    private void optimisticUpdateWithReport(Long id, Integer expectedVersion,
                                             String newStatus, BigDecimal reportQty,
                                             String qcResult, String qcResultNote) {
        ProWorkProcess update = new ProWorkProcess();
        update.setProcessRecordId(id);
        update.setStatus(newStatus);
        update.setEndTime(LocalDateTime.now());
        if (reportQty != null) update.setReportQty(reportQty);
        if (qcResult != null) update.setQcResult(qcResult);
        if (qcResultNote != null) update.setQcResultNote(qcResultNote);
        update.setVersion(expectedVersion);
        int rows = proWorkProcessMapper.updateById(update);
        if (rows == 0) {
            throw new StateMachineException(MessageConstant.DATA_CONCURRENT_MODIFIED);
        }
    }

    private void optimisticUpdateWithQc(Long id, Integer expectedVersion,
                                         String newStatus, String qcResult, String qcResultNote) {
        ProWorkProcess update = new ProWorkProcess();
        update.setProcessRecordId(id);
        update.setStatus(newStatus);
        update.setQcResult(qcResult);
        if (qcResultNote != null) update.setQcResultNote(qcResultNote);
        update.setVersion(expectedVersion);
        int rows = proWorkProcessMapper.updateById(update);
        if (rows == 0) {
            throw new StateMachineException(MessageConstant.DATA_CONCURRENT_MODIFIED);
        }
    }

    private void optimisticUpdateEntity(Long id, Integer expectedVersion, ProWorkProcess updateData) {
        updateData.setProcessRecordId(id);
        updateData.setVersion(expectedVersion);
        int rows = proWorkProcessMapper.updateById(updateData);
        if (rows == 0) {
            throw new StateMachineException(MessageConstant.DATA_CONCURRENT_MODIFIED);
        }
    }

    /**
     * 封装工序状态转换校验，不合法时抛出 StateMachineException。
     */
    private static void requireProcessTransition(WorkProcessStatus from, WorkProcessStatus to, Long entityId) {
        if (!StatusTransitionValidator.canTransition(from, to)) {
            throw new StateMachineException(
                    String.format("工序[%d]不允许从[%s]流转到[%s]", entityId, from.getLabel(), to.getLabel()));
        }
    }

    // ==================== 校验与转换 ====================

    private void checkBusinessRules(ProWorkProcessDTO dto) {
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
