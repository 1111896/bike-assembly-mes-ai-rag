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

    /**
     * [答辩入口] 工序开始 —— 工序流转状态机的核心操作之一。
     * [状态变化] READY → IN_PROGRESS
     * [业务规则] 开始条件（按判断顺序）：
     *   1. 工单必须处于可生产状态（RELEASED 或 IN_PROGRESS），暂停中不可操作
     *   2. 工序状态必须是 READY（前序工序完成后自动标记的）
     *   3. 前序工序必须已完成（COMPLETED）或被跳过（SKIPPED）
     * [调用链] Controller → ProWorkProcessService.startProWorkProcess → optimisticUpdate → ProWorkProcessMapper.updateById
     * [事务] @Transactional(rollbackFor = Exception.class)
     * [并发控制] 乐观锁：乐观更新 version，更新行数为 0 时抛 StateMachineException
     * [状态变化联动] 如果是首道工序（stepSeq=1），自动调用 onFirstProcessStarted 将工单状态从 RELEASED 转为 IN_PROGRESS
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO startProWorkProcess(Long id) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 校验工单必须处于可生产状态（RELEASED 或 IN_PROGRESS），暂停中不可操作
        validateWorkOrderActive(existing.getWorkOrderId());

        // 3. 校验工序状态：只能从 READY 开始
        if (currentStatus != WorkProcessStatus.READY) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有可开工的工序才能开始", id, currentStatus.getLabel()));
        }

        // 4. 校验前序工序：前序必须已完成（COMPLETED）或被跳过（SKIPPED）
        validatePredecessorCompletion(existing.getWorkOrderId(), existing.getStepSeq());

        // 5. 状态转换校验：READY → IN_PROGRESS
        requireProcessTransition(currentStatus, WorkProcessStatus.IN_PROGRESS, id);

        // 6. 乐观锁更新：状态改为 IN_PROGRESS，记录开始时间和操作人
        optimisticUpdate(id, existing.getVersion(),
                WorkProcessStatus.IN_PROGRESS.getCode(), LocalDateTime.now(), BaseContext.getCurrentId());

        // 7. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.IN_PROGRESS.getCode(), "start", null);

        // 8. 联动：首道工序开工 → 工单自动从 RELEASED 转为 IN_PROGRESS
        if (existing.getStepSeq() != null && existing.getStepSeq() == 1) {
            proWorkOrderServiceImpl.onFirstProcessStarted(existing.getWorkOrderId());
        }

        log.info("开始工序成功：processRecordId={}, userId={}", id, BaseContext.getCurrentId());
        return getByIdAsVO(id);
    }

    // ==================== 状态机：报工完成（无需质检） ====================

    /**
     * [答辩入口] 工序报工完成（无需质检）。
     * [状态变化] IN_PROGRESS → COMPLETED
     * [业务规则] 只有 IN_PROGRESS 状态的工序才能报工完成
     * [状态变化联动] 报工完成后自动调用 advanceToNextProcess：
     *   - 存在下一道工序 → PENDING → READY（标记可开工）
     *   - 不存在下一道工序 → 检查所有工序是否都已终端 → 自动完工工单
     * [并发控制] 乐观锁 + 报工数量原子累加（accumulateReportQty SQL）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO completeProWorkProcess(Long id) {
        // 兼容旧接口：简单完成 → 报工完成
        return reportComplete(id, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reportComplete(Long id, BigDecimal reportQty) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 校验工序状态：只有进行中（IN_PROGRESS）的工序才能报工完成
        if (currentStatus != WorkProcessStatus.IN_PROGRESS) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有进行中的工序才能报工完成", id, currentStatus.getLabel()));
        }

        // 3. 校验工单必须处于可生产状态
        validateWorkOrderActive(existing.getWorkOrderId());

        // 4. 状态转换校验：IN_PROGRESS → COMPLETED
        requireProcessTransition(currentStatus, WorkProcessStatus.COMPLETED, id);

        // 5. 乐观锁更新：原子累加报工数量，同时更新状态为 COMPLETED
        optimisticUpdateWithReport(id, existing.getVersion(),
                WorkProcessStatus.COMPLETED.getCode(), reportQty, null, null);

        // 6. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.COMPLETED.getCode(), "report_complete", null);

        // 7. 联动：自动推进下一道工序（PENDING → READY），或自动完工工单
        advanceToNextProcess(existing.getWorkOrderId(), existing.getStepSeq());

        log.info("报工完成成功：processRecordId={}, reportQty={}", id, reportQty);
        return getByIdAsVO(id);
    }

    // ==================== 状态机：报工并送检 ====================

    /**
     * [答辩入口] 报工并送检（需要质检的工序）。
     * [状态变化] IN_PROGRESS → WAIT_INSPECTION（待检）
     * [核心业务] 工序完成后不直接标记完成，而是进入待检状态，等待质检员判定
     * [业务规则] qcResult 设置为 "0"（待检）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reportWithInspection(Long id, BigDecimal reportQty, String qcResultNote) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 校验工序状态：只有进行中（IN_PROGRESS）的工序才能报工送检
        if (currentStatus != WorkProcessStatus.IN_PROGRESS) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有进行中的工序才能报工送检", id, currentStatus.getLabel()));
        }

        // 3. 校验工单必须处于可生产状态
        validateWorkOrderActive(existing.getWorkOrderId());

        // 4. 状态转换校验：IN_PROGRESS → WAIT_INSPECTION（待检）
        requireProcessTransition(currentStatus, WorkProcessStatus.WAIT_INSPECTION, id);

        // 5. 乐观锁更新：原子累加报工数量，状态改为 WAIT_INSPECTION，qcResult 设为 "0"（待检）
        optimisticUpdateWithReport(id, existing.getVersion(),
                WorkProcessStatus.WAIT_INSPECTION.getCode(), reportQty, "0", qcResultNote);

        // 6. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.WAIT_INSPECTION.getCode(),
                "report_with_qc", qcResultNote);

        log.info("报工送检成功：processRecordId={}, reportQty={}", id, reportQty);
        return getByIdAsVO(id);
    }

    // ==================== 状态机：质检 ====================

    /**
     * [答辩入口] 质检通过。
     * [状态变化] WAIT_INSPECTION → QUALIFIED → COMPLETED（两步自动完成）
     * [核心业务] 质检通过后自动标记为完成，并推进下一道工序
     * [业务规则] qcResult 设置为 "1"（合格）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO qcPass(Long id, String qcNote) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 校验工序状态：只有待检（WAIT_INSPECTION）的工序才能质检
        if (currentStatus != WorkProcessStatus.WAIT_INSPECTION) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有待检的工序才能质检", id, currentStatus.getLabel()));
        }

        // 3. 状态转换校验：WAIT_INSPECTION → QUALIFIED（检验合格）
        requireProcessTransition(currentStatus, WorkProcessStatus.QUALIFIED, id);

        // 4. 乐观锁更新：状态改为 QUALIFIED，qcResult 设为 "1"（合格）
        optimisticUpdateWithQc(id, existing.getVersion(),
                WorkProcessStatus.QUALIFIED.getCode(), "1", qcNote);

        // 5. 记录质检合格日志
        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.QUALIFIED.getCode(), "qc_pass", qcNote);

        // 6. 自动流转：QUALIFIED → COMPLETED（质检合格后自动完成）
        ProWorkProcess qualified = proWorkProcessMapper.selectById(id);
        optimisticUpdate(id, qualified.getVersion(),
                WorkProcessStatus.COMPLETED.getCode(), null, null);

        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                WorkProcessStatus.QUALIFIED.getCode(), WorkProcessStatus.COMPLETED.getCode(),
                "qualified_complete", null);

        // 7. 联动：自动推进下一道工序
        advanceToNextProcess(existing.getWorkOrderId(), existing.getStepSeq());

        log.info("质检通过并完成：processRecordId={}", id);
        return getByIdAsVO(id);
    }

    /**
     * [答辩入口] 质检不合格。
     * [状态变化] WAIT_INSPECTION（待检）→ REJECTED（检验不合格）
     * [业务规则] 只有待检状态的工序才能质检，不合格后 qcResult 设置为 "2"（不合格）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO qcFail(Long id, String qcNote) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 校验工序状态：只有待检（WAIT_INSPECTION）的工序才能进行质检判定
        if (currentStatus != WorkProcessStatus.WAIT_INSPECTION) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有待检的工序才能质检", id, currentStatus.getLabel()));
        }

        // 3. 状态转换校验：WAIT_INSPECTION → REJECTED（检验不合格）
        requireProcessTransition(currentStatus, WorkProcessStatus.REJECTED, id);

        // 4. 乐观锁更新：状态改为 REJECTED，qcResult 设为 "2"（不合格）
        optimisticUpdateWithQc(id, existing.getVersion(),
                WorkProcessStatus.REJECTED.getCode(), "2", qcNote);

        // 5. 记录质检不合格日志
        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.REJECTED.getCode(), "qc_fail", qcNote);

        log.info("质检不合格：processRecordId={}", id);
        return getByIdAsVO(id);
    }

    // ==================== 状态机：返工 ====================

    /**
     * [答辩入口] 返工开始。
     * [状态变化] REJECTED（质检不合格） → REWORK（返工中）
     * [业务规则] 只有质检不合格的工序才能发起返工，返工次数 +1
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reworkStart(Long id) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 校验工序状态：只有检验不合格（REJECTED）的工序才能发起返工
        if (currentStatus != WorkProcessStatus.REJECTED) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有检验不合格的工序才能发起返工", id, currentStatus.getLabel()));
        }

        // 3. 状态转换校验：REJECTED → REWORK（返工中）
        requireProcessTransition(currentStatus, WorkProcessStatus.REWORK, id);

        // 4. 返工次数 +1
        int newReworkCount = (existing.getReworkCount() != null ? existing.getReworkCount() : 0) + 1;

        // 5. 乐观锁更新：状态改为 REWORK，记录开始时间
        LambdaQueryWrapper<ProWorkProcess> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProWorkProcess::getProcessRecordId, id)
               .eq(ProWorkProcess::getVersion, existing.getVersion());

        ProWorkProcess update = new ProWorkProcess();
        update.setStatus(WorkProcessStatus.REWORK.getCode());
        update.setReworkCount(newReworkCount);
        update.setStartTime(LocalDateTime.now());

        optimisticUpdateEntity(id, existing.getVersion(), update);

        // 6. 记录返工开始日志
        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.REWORK.getCode(), "rework_start",
                "第" + newReworkCount + "次返工");

        log.info("开始返工：processRecordId={}, reworkCount={}", id, newReworkCount);
        return getByIdAsVO(id);
    }

    /**
     * [答辩入口] 返工完成。
     * [状态变化] REWORK（返工中）→ WAIT_INSPECTION（待检）
     * [业务规则] 只有返工中的工序才能完成返工，返工完成后必须重新进入待检状态（不可直接完成）
     * qcResult 设置为 "3"（待复检）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO reworkComplete(Long id, BigDecimal reportQty) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 校验工序状态：只有返工中（REWORK）的工序才能完成返工
        if (currentStatus != WorkProcessStatus.REWORK) {
            throw new StateMachineException(
                    String.format("工序[%d]当前状态为[%s]，只有返工中的工序才能完成返工", id, currentStatus.getLabel()));
        }

        // 3. 状态转换校验：REWORK → WAIT_INSPECTION（返工完成后必须重新送检，不可直接完成）
        requireProcessTransition(currentStatus, WorkProcessStatus.WAIT_INSPECTION, id);

        // 4. 乐观锁更新：状态改为 WAIT_INSPECTION，qcResult 设为 "3"（待复检）
        ProWorkProcess update = new ProWorkProcess();
        update.setStatus(WorkProcessStatus.WAIT_INSPECTION.getCode());
        update.setQcResult("3"); // 待复检
        update.setEndTime(LocalDateTime.now());
        if (reportQty != null) {
            update.setReportQty(reportQty);
        }

        optimisticUpdateEntity(id, existing.getVersion(), update);

        // 5. 记录返工完成日志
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
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 状态转换校验：允许从 PENDING（待开始）或 READY（可开工）→ SKIPPED（已跳过）
        requireProcessTransition(currentStatus, WorkProcessStatus.SKIPPED, id);

        // 3. 乐观锁更新：状态改为 SKIPPED
        optimisticUpdateStatusOnly(id, existing.getVersion(), WorkProcessStatus.SKIPPED.getCode());

        // 4. 记录跳过日志
        statusTransitionLogService.logTransition("WORK_PROCESS", id,
                currentStatus.getCode(), WorkProcessStatus.SKIPPED.getCode(), "skip", remark);

        // 5. 联动：被跳过的工序也要触发推进下一道（不阻塞工序流转）
        advanceToNextProcess(existing.getWorkOrderId(), existing.getStepSeq());

        log.info("跳过工序：processRecordId={}, remark={}", id, remark);
        return getByIdAsVO(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkProcessVO cancelProcess(Long id, String remark) {
        // 1. 查询当前工序记录，获取当前状态
        ProWorkProcess existing = getByIdOrThrow(id);
        WorkProcessStatus currentStatus = WorkProcessStatus.fromCode(existing.getStatus());

        // 2. 状态转换校验：只允许从 PENDING（待开始）→ CANCELLED（已取消）
        requireProcessTransition(currentStatus, WorkProcessStatus.CANCELLED, id);

        // 3. 乐观锁更新：状态改为 CANCELLED
        optimisticUpdateStatusOnly(id, existing.getVersion(), WorkProcessStatus.CANCELLED.getCode());

        // 4. 记录取消日志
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
     * [答辩重点] 自动推进下一道工序 —— 工序流转的核心联动逻辑。
     * [状态变化] 下一道工序 PENDING → READY（标记为可开工）
     * 如果没有下一道工序 → 调用 autoCompleteWorkOrderIfAllDone 判断工单是否可以自动完工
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
     * 优先级：
     * 1. steps_json 中明确标注的 seq
     * 2. steps_json 数组下标 + 1
     * 3. 数据库当前工单最大 step_seq + 1
     * 4. 安全默认值 1
     */
    private int resolveStepSeq(Long workOrderId, Long processId) {
        try {
            ProWorkOrder order = proWorkOrderMapper.selectById(workOrderId);
            if (order == null || order.getRouteId() == null) {
                return fallbackStepSeq(workOrderId);
            }

            BaseRoute route = baseRouteMapper.selectById(order.getRouteId());
            if (route == null || route.getStepsJson() == null || route.getStepsJson().isBlank()) {
                return fallbackStepSeq(workOrderId);
            }

            JsonNode steps = objectMapper.readTree(route.getStepsJson());
            if (!steps.isArray() || steps.size() == 0) {
                return fallbackStepSeq(workOrderId);
            }

            for (int i = 0; i < steps.size(); i++) {
                JsonNode step = steps.get(i);
                if (step.has("processId")
                        && step.get("processId").asLong() == processId.longValue()) {
                    if (step.has("seq")) {
                        JsonNode seqNode = step.get("seq");
                        int seq;
                        if (seqNode.isInt()) {
                            seq = seqNode.asInt();
                        } else if (seqNode.isTextual()) {
                            try {
                                seq = Integer.parseInt(seqNode.asText());
                            } catch (NumberFormatException e) {
                                log.warn("stepSeq 为非数字字符串，使用数组下标：workOrderId={}, processId={}, seqText={}",
                                        workOrderId, processId, seqNode.asText());
                                return i + 1;
                            }
                        } else {
                            log.warn("stepSeq 类型不支持，使用数组下标：workOrderId={}, processId={}",
                                    workOrderId, processId);
                            return i + 1;
                        }
                        if (seq <= 0) {
                            log.warn("stepSeq <= 0，使用数组下标：workOrderId={}, processId={}, seq={}",
                                    workOrderId, processId, seq);
                            return i + 1;
                        }
                        return seq;
                    }
                    // 无 seq 字段，使用数组下标 + 1
                    return i + 1;
                }
            }
            // 工序不在 steps_json 中
            log.info("工序 {} 不在工艺路线的 steps_json 中，使用 fallback：workOrderId={}",
                    processId, workOrderId);
        } catch (Exception e) {
            log.warn("解析工艺路线工序顺序失败：workOrderId={}, processId={}", workOrderId, processId, e);
        }
        return fallbackStepSeq(workOrderId);
    }

    /**
     * 安全兜底：查询当前工单最大 step_seq，返回其 + 1。
     * 如果没有其他工序，返回 1。
     */
    private int fallbackStepSeq(Long workOrderId) {
        try {
            int maxSeq = proWorkProcessMapper.selectMaxStepSeqByWorkOrderId(workOrderId);
            return Math.max(1, maxSeq + 1);
        } catch (Exception e) {
            log.warn("查询最大 step_seq 失败，使用默认值 1：workOrderId={}", workOrderId, e);
            return 1;
        }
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

    /**
     * [答辩重点] 带报工数量的乐观锁更新 —— 两步操作保护并发报工。
     * [并发控制] 第一步：accumulateReportQty 使用原子 SQL（UPDATE SET report_qty = report_qty + #{qty} WHERE version = ?）
     *   在 SQL 层面保证报工数量的原子累加，同时校验不超过计划数量
     * [并发控制] 第二步：重新读取 version（第一步已 +1）后再更新状态字段
     */
    private void optimisticUpdateWithReport(Long id, Integer expectedVersion,
                                             String newStatus, BigDecimal reportQty,
                                             String qcResult, String qcResultNote) {
        // [并发控制] 使用原子 SQL 累加报工数量，同时校验不超过计划数量
        if (reportQty != null && reportQty.compareTo(BigDecimal.ZERO) > 0) {
            int rows = proWorkProcessMapper.accumulateReportQty(id, expectedVersion, reportQty);
            if (rows == 0) {
                // 区分冲突原因：重新查询验证
                ProWorkProcess current = proWorkProcessMapper.selectById(id);
                if (current == null) {
                    throw new StateMachineException(MessageConstant.DATA_NOT_FOUND);
                }
                // 版本冲突或超量
                if (!expectedVersion.equals(current.getVersion())) {
                    throw new StateMachineException(MessageConstant.DATA_CONCURRENT_MODIFIED);
                }
                throw new StateMachineException("报工数量超出计划数量或工序状态已变更，请刷新后重试");
            }
        }

        // 然后更新状态和其它字段
        ProWorkProcess update = new ProWorkProcess();
        update.setProcessRecordId(id);
        update.setStatus(newStatus);
        update.setEndTime(LocalDateTime.now());
        if (qcResult != null) update.setQcResult(qcResult);
        if (qcResultNote != null) update.setQcResultNote(qcResultNote);
        // 注意：此时 version 已被 accumulateReportQty + 1，
        // 需要重新读取 version 或使用条件较宽松的 update
        ProWorkProcess refreshed = proWorkProcessMapper.selectById(id);
        update.setVersion(refreshed.getVersion());
        int statusRows = proWorkProcessMapper.updateById(update);
        if (statusRows == 0) {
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
