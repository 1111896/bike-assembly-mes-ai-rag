package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.entity.SysRole;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.enums.StatusTransitionValidator;
import com.bikeassembly.enums.WorkOrderStatus;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.exception.StateMachineException;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.SysRoleMapper;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.MessageProducerService;
import com.bikeassembly.service.ProWorkOrderService;
import com.bikeassembly.service.StatusTransitionLogService;
import com.bikeassembly.vo.ProWorkOrderVO;
import com.bikeassembly.vo.SimpleUserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ProWorkOrderServiceImpl extends ServiceImpl<ProWorkOrderMapper, ProWorkOrder> implements ProWorkOrderService {

    @Autowired
    private ProWorkOrderMapper proWorkOrderMapper;
    @Autowired
    private BaseItemMapper baseItemMapper;
    @Autowired
    private BaseWorkUnitMapper baseWorkUnitMapper;
    @Autowired
    private SysUserMapper sysUserMapper;
    @Autowired
    private SysRoleMapper sysRoleMapper;
    @Autowired
    private ObjectProvider<MessageProducerService> messageProducerProvider;
    @Autowired
    private StatusTransitionLogService statusTransitionLogService;

    // ==================== 基础 CRUD ====================

    /**
     * [答辩入口] 新增工单。
     * [业务规则] 1. 检查工单号唯一性 → 2. 验证物料和外键存在 → 3. 设置默认状态为 CREATED（"0"） → 4. 插入数据库 → 5. 发送 RabbitMQ 消息
     * [状态变化] status 初始值为 "0"（已创建/CREATED）
     * [消息发送] 新增成功后通过 MessageProducerService 发送 WORK_ORDER_CREATED 事件（发送失败不影响主业务）
     */
    //没有校验 routeId 对应的工艺路线是否存在
    @Override
    public ProWorkOrderVO saveProWorkOrder(ProWorkOrderDTO dto) {
        checkWorkOrderNoUnique(dto.getWorkOrderNo(), null);

        if (dto.getItemId() != null
                && baseItemMapper.selectById(dto.getItemId()) == null) {
            throw new BaseException("物料不存在");
        }
        if (dto.getWorkUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getWorkUnitId()) == null) {
            throw new BaseException("工作单元不存在");
        }

        ProWorkOrder entity = toEntity(dto);
        // 新创建的工单默认为 CREATED
        if (entity.getStatus() == null) {
            entity.setStatus(WorkOrderStatus.CREATED.getCode());
        }
        proWorkOrderMapper.insert(entity);
        log.info("新增生产工单成功：workOrderId={}, workOrderNo={}", entity.getWorkOrderId(), entity.getWorkOrderNo());

        //尝试发送 RabbitMQ 工单创建消息
        sendWorkOrderMessageSafely(entity);
        return toVO(entity);
    }

    @Override
    public ProWorkOrderVO updateProWorkOrder(Long id, ProWorkOrderDTO dto) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        checkWorkOrderNoUnique(dto.getWorkOrderNo(), id);

        if (dto.getItemId() != null
                && baseItemMapper.selectById(dto.getItemId()) == null) {
            throw new BaseException("物料不存在");
        }
        if (dto.getWorkUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getWorkUnitId()) == null) {
            throw new BaseException("工作单元不存在");
        }

        ProWorkOrder entity = toEntity(dto);
        entity.setWorkOrderId(id);
        entity.setVersion(existing.getVersion());
        proWorkOrderMapper.updateById(entity);
        log.info("修改生产工单成功：workOrderId={}", id);

        ProWorkOrder updated = proWorkOrderMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public ProWorkOrderVO getProWorkOrderById(Long id) {
        ProWorkOrder entity = proWorkOrderMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    /**
     * [答辩入口] 工单分页查询。
     * [核心业务] 支持两种查询模式：
     *   1. 无条件时使用 MyBatis-Plus 默认分页
     *   2. 有条件时（orderNo/productName/指派给我）使用自定义 XML 分页 SQL
     * [数据库操作] 分页查询 pro_work_order 表 LEFT JOIN base_item 表
     * [数据转换] Entity → VO 通过 BeanUtils.copyProperties
     * [权限控制] scope="mine" 时过滤当前登录用户被指派的工单
     */
    @Override
    public PageResult<ProWorkOrderVO> listProWorkOrders(Long page, Long size, String orderNo, String productName, String scope) {
        boolean isMine = "mine".equals(scope) && !"ALL".equals(BaseContext.getCurrentDataScope());
        //只要填了单号 / 产品名，或勾选 “我的工单”，就走带条件的 SQL 查询
        boolean hasFilter = (orderNo != null && !orderNo.isBlank())
                || (productName != null && !productName.isBlank())
                || isMine;
        Page<ProWorkOrder> pageParam = new Page<>(page, size);
        IPage<ProWorkOrder> pageResult;

        if (hasFilter) {
            Long currentUserId = null;
            if ("mine".equals(scope) && !"ALL".equals(BaseContext.getCurrentDataScope())) {
                currentUserId = BaseContext.getCurrentId();
            }
            pageResult = proWorkOrderMapper.selectPageByCondition(pageParam, orderNo, productName, currentUserId);
        } else {
            pageResult = proWorkOrderMapper.selectPage(pageParam, null);
        }
        List<ProWorkOrderVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteProWorkOrder(Long id) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        int refCount = proWorkOrderMapper.countReferences(id);
        if (refCount > 0) {
            throw new BaseException("该生产工单被 " + refCount + " 条业务数据引用，无法删除");
        }

        proWorkOrderMapper.deleteById(id);
        log.info("删除生产工单成功：workOrderId={}", id);
    }

    // ==================== 执行人指派 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO assignAssignee(Long workOrderId, Long userId) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(workOrderId);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        WorkOrderStatus status = WorkOrderStatus.fromCode(existing.getStatus());
        if (status.isTerminal()) {
            throw new BaseException("已" + status.getLabel() + "的工单不可指派执行人");
        }
        if (existing.getAssigneeUserId() != null) {
            throw new BaseException("该工单已指派执行人，请使用更换操作");
        }

        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BaseException("用户不存在");
        }
        if ("1".equals(user.getStatus())) {
            throw new BaseException("禁用的用户不可被指派");
        }

        ProWorkOrder entity = new ProWorkOrder();
        entity.setWorkOrderId(workOrderId);
        entity.setAssigneeUserId(userId);
        entity.setVersion(existing.getVersion());
        proWorkOrderMapper.updateById(entity);
        log.info("指派执行人成功：workOrderId={}, assigneeUserId={}", workOrderId, userId);

        ProWorkOrder updated = proWorkOrderMapper.selectById(workOrderId);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO reassignAssignee(Long workOrderId, Long userId) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(workOrderId);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        WorkOrderStatus status = WorkOrderStatus.fromCode(existing.getStatus());
        if (status.isTerminal()) {
            throw new BaseException("已" + status.getLabel() + "的工单不可更换执行人");
        }

        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BaseException("用户不存在");
        }
        if ("1".equals(user.getStatus())) {
            throw new BaseException("禁用的用户不可被指派");
        }

        Long oldAssigneeUserId = existing.getAssigneeUserId();
        ProWorkOrder entity = new ProWorkOrder();
        entity.setWorkOrderId(workOrderId);
        entity.setAssigneeUserId(userId);
        entity.setVersion(existing.getVersion());
        proWorkOrderMapper.updateById(entity);
        log.info("更换执行人成功：workOrderId={}, oldAssigneeUserId={}, newAssigneeUserId={}",
                workOrderId, oldAssigneeUserId, userId);

        ProWorkOrder updated = proWorkOrderMapper.selectById(workOrderId);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO unassignAssignee(Long workOrderId) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(workOrderId);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        WorkOrderStatus status = WorkOrderStatus.fromCode(existing.getStatus());
        if (status.isTerminal()) {
            throw new BaseException("已" + status.getLabel() + "的工单不可取消指派");
        }

        ProWorkOrder entity = new ProWorkOrder();
        entity.setWorkOrderId(workOrderId);
        entity.setAssigneeUserId(null);
        entity.setVersion(existing.getVersion());
        proWorkOrderMapper.updateById(entity);
        log.info("取消指派成功：workOrderId={}, oldAssigneeUserId={}", workOrderId, existing.getAssigneeUserId());

        ProWorkOrder updated = proWorkOrderMapper.selectById(workOrderId);
        return toVO(updated);
    }

    @Override
    public List<SimpleUserVO> getActiveUsersForAssignment() {
        List<SysUser> users = sysUserMapper.selectList(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getStatus, "0")
        );
        List<SimpleUserVO> result = new ArrayList<>();
        for (SysUser user : users) {
            String roleKey = null;
            if (user.getRoleId() != null) {
                SysRole role = sysRoleMapper.selectById(user.getRoleId());
                if (role != null) roleKey = role.getRoleKey();
            }
            result.add(SimpleUserVO.builder()
                    .userId(user.getUserId())
                    .username(user.getUsername())
                    .nickname(user.getNickname())
                    .roleKey(roleKey)
                    .build());
        }
        return result;
    }

    // ==================== 状态机操作 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO releaseWorkOrder(Long workOrderId) {
        // 1. 查询工单，获取当前状态
        ProWorkOrder existing = getByIdOrThrow(workOrderId);
        WorkOrderStatus currentStatus = WorkOrderStatus.fromCode(existing.getStatus());

        // 2. 状态转换校验：CREATED（已创建）→ RELEASED（已下达）
        requireWorkOrderTransition(currentStatus, WorkOrderStatus.RELEASED, workOrderId);

        // 3. 乐观锁更新状态
        optimisticUpdateStatus(workOrderId, existing.getVersion(), WorkOrderStatus.RELEASED.getCode());

        // 4. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_ORDER", workOrderId,
                currentStatus.getCode(), WorkOrderStatus.RELEASED.getCode(), "release", null);

        log.info("下达工单成功：workOrderId={}", workOrderId);
        return getByIdAsVO(workOrderId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO pauseWorkOrder(Long workOrderId) {
        // 1. 查询工单，获取当前状态
        ProWorkOrder existing = getByIdOrThrow(workOrderId);
        WorkOrderStatus currentStatus = WorkOrderStatus.fromCode(existing.getStatus());

        // 2. 状态转换校验：IN_PROGRESS（生产中）→ PAUSED（已暂停）
        requireWorkOrderTransition(currentStatus, WorkOrderStatus.PAUSED, workOrderId);

        // 3. 乐观锁更新状态
        optimisticUpdateStatus(workOrderId, existing.getVersion(), WorkOrderStatus.PAUSED.getCode());

        // 4. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_ORDER", workOrderId,
                currentStatus.getCode(), WorkOrderStatus.PAUSED.getCode(), "pause", null);

        log.info("暂停工单成功：workOrderId={}", workOrderId);
        return getByIdAsVO(workOrderId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO resumeWorkOrder(Long workOrderId) {
        // 1. 查询工单，获取当前状态
        ProWorkOrder existing = getByIdOrThrow(workOrderId);
        WorkOrderStatus currentStatus = WorkOrderStatus.fromCode(existing.getStatus());

        // 2. 状态转换校验：PAUSED（已暂停）→ IN_PROGRESS（生产中）
        requireWorkOrderTransition(currentStatus, WorkOrderStatus.IN_PROGRESS, workOrderId);

        // 3. 乐观锁更新状态
        optimisticUpdateStatus(workOrderId, existing.getVersion(), WorkOrderStatus.IN_PROGRESS.getCode());

        // 4. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_ORDER", workOrderId,
                currentStatus.getCode(), WorkOrderStatus.IN_PROGRESS.getCode(), "resume", null);

        log.info("恢复工单成功：workOrderId={}", workOrderId);
        return getByIdAsVO(workOrderId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO closeWorkOrder(Long workOrderId) {
        // 1. 查询工单，获取当前状态
        ProWorkOrder existing = getByIdOrThrow(workOrderId);
        WorkOrderStatus currentStatus = WorkOrderStatus.fromCode(existing.getStatus());

        // 2. 状态转换校验：COMPLETED（已完工）→ CLOSED（已关闭）
        requireWorkOrderTransition(currentStatus, WorkOrderStatus.CLOSED, workOrderId);

        // 3. 乐观锁更新状态
        optimisticUpdateStatus(workOrderId, existing.getVersion(), WorkOrderStatus.CLOSED.getCode());

        // 4. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_ORDER", workOrderId,
                currentStatus.getCode(), WorkOrderStatus.CLOSED.getCode(), "close", null);

        log.info("关闭工单成功：workOrderId={}", workOrderId);
        return getByIdAsVO(workOrderId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO cancelWorkOrder(Long workOrderId, String remark) {
        // 1. 查询工单，获取当前状态
        ProWorkOrder existing = getByIdOrThrow(workOrderId);
        WorkOrderStatus currentStatus = WorkOrderStatus.fromCode(existing.getStatus());

        // 2. 状态转换校验：允许从 CREATED（已创建）或 RELEASED（已下达）→ CANCELLED（已取消）
        requireWorkOrderTransition(currentStatus, WorkOrderStatus.CANCELLED, workOrderId);

        // 3. 乐观锁更新状态
        optimisticUpdateStatus(workOrderId, existing.getVersion(), WorkOrderStatus.CANCELLED.getCode());

        // 4. 记录状态转换日志
        statusTransitionLogService.logTransition("WORK_ORDER", workOrderId,
                currentStatus.getCode(), WorkOrderStatus.CANCELLED.getCode(), "cancel", remark);

        log.info("取消工单成功：workOrderId={}, remark={}", workOrderId, remark);
        return getByIdAsVO(workOrderId);
    }

    // ==================== 自动流转（由工序 Service 调用） ====================

    /**
     * 首道工序开工时，自动将工单状态从 RELEASED 转为 IN_PROGRESS。
     * 此方法由 ProWorkProcessServiceImpl 在工序 start 成功后调用。
     */
    @Transactional(rollbackFor = Exception.class)
    public void onFirstProcessStarted(Long workOrderId) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(workOrderId);
        if (existing == null) return;

        WorkOrderStatus currentStatus = WorkOrderStatus.fromCode(existing.getStatus());
        if (currentStatus == WorkOrderStatus.RELEASED) {
            optimisticUpdateStatus(workOrderId, existing.getVersion(), WorkOrderStatus.IN_PROGRESS.getCode());
            // 记录实际开工时间
            LambdaUpdateWrapper<ProWorkOrder> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(ProWorkOrder::getWorkOrderId, workOrderId)
                   .set(ProWorkOrder::getActualStartTime, LocalDateTime.now());
            proWorkOrderMapper.update(null, wrapper);

            statusTransitionLogService.logTransition("WORK_ORDER", workOrderId,
                    WorkOrderStatus.RELEASED.getCode(), WorkOrderStatus.IN_PROGRESS.getCode(),
                    "start_production", "首道工序开工自动触发");
            log.info("首道工序开工，工单自动进入生产中：workOrderId={}", workOrderId);
        }
    }

    /**
     * 末道工序完成时，自动将工单状态从 IN_PROGRESS 转为 COMPLETED。
     * 此方法由 ProWorkProcessServiceImpl 在最后一道工序完成后调用。
     */
    @Transactional(rollbackFor = Exception.class)
    public void onLastProcessCompleted(Long workOrderId) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(workOrderId);
        if (existing == null) return;

        WorkOrderStatus currentStatus = WorkOrderStatus.fromCode(existing.getStatus());
        if (currentStatus == WorkOrderStatus.IN_PROGRESS) {
            optimisticUpdateStatus(workOrderId, existing.getVersion(), WorkOrderStatus.COMPLETED.getCode());
            // 记录实际完工时间
            LambdaUpdateWrapper<ProWorkOrder> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(ProWorkOrder::getWorkOrderId, workOrderId)
                   .set(ProWorkOrder::getActualEndTime, LocalDateTime.now());
            proWorkOrderMapper.update(null, wrapper);

            statusTransitionLogService.logTransition("WORK_ORDER", workOrderId,
                    WorkOrderStatus.IN_PROGRESS.getCode(), WorkOrderStatus.COMPLETED.getCode(),
                    "complete", "末道工序完成自动触发");
            log.info("末道工序完成，工单自动完工：workOrderId={}", workOrderId);
        }
    }

    // ==================== 私有辅助方法 ====================

    private ProWorkOrder getByIdOrThrow(Long workOrderId) {
        ProWorkOrder entity = proWorkOrderMapper.selectById(workOrderId);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return entity;
    }

    private ProWorkOrderVO getByIdAsVO(Long workOrderId) {
        return toVO(proWorkOrderMapper.selectById(workOrderId));
    }

    /**
     * [答辩重点] 带乐观锁的状态更新。
     * [并发控制] 使用 MyBatis-Plus @Version 乐观锁机制：
     *   updateById 时 MyBatis-Plus 自动在 WHERE 条件中追加 version = #{version}，
     *   如果并发请求中 version 已被其他事务修改，update 影响行数为 0，
     *   此时抛出 StateMachineException("数据已被其他用户修改，请刷新后重试")。
     * [数据库操作] UPDATE pro_work_order SET status = ?, version = version + 1 WHERE work_order_id = ? AND version = ?
     */
    private void optimisticUpdateStatus(Long workOrderId, Integer expectedVersion, String newStatus) {
        ProWorkOrder update = new ProWorkOrder();
        update.setWorkOrderId(workOrderId);
        update.setStatus(newStatus);
        update.setVersion(expectedVersion);

        int rows = proWorkOrderMapper.updateById(update);
        if (rows == 0) {
            throw new StateMachineException(MessageConstant.DATA_CONCURRENT_MODIFIED);
        }
    }

    /**
     * [状态判断] 状态转换校验：调用 StatusTransitionValidator.canTransition 判断转换是否合法。
     * 不合法时抛出 StateMachineException，前端展示"当前状态不允许此操作"。
     */
    static void requireWorkOrderTransition(WorkOrderStatus from, WorkOrderStatus to, Long entityId) {
        if (!StatusTransitionValidator.canTransition(from, to)) {
            throw new StateMachineException(
                    String.format("工单[%d]不允许从[%s]流转到[%s]", entityId, from.getLabel(), to.getLabel()));
        }
    }

    //校验工单号唯一性，新增 / 编辑时防止重复工单号
    private void checkWorkOrderNoUnique(String workOrderNo, Long excludeId) {
        //MyBatis-Plus 条件构造器，用来拼接查询条件
        LambdaQueryWrapper<ProWorkOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProWorkOrder::getWorkOrderNo, workOrderNo);
        //如果是编辑操作，排除当前id
        if (excludeId != null) {
            wrapper.ne(ProWorkOrder::getWorkOrderId, excludeId);
        }
        if (proWorkOrderMapper.selectCount(wrapper) > 0) {
            throw new BaseException("工单号已存在：" + workOrderNo);
        }
    }

    private ProWorkOrder toEntity(ProWorkOrderDTO dto) {
        ProWorkOrder entity = new ProWorkOrder();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private ProWorkOrderVO toVO(ProWorkOrder entity) {
        ProWorkOrderVO vo = new ProWorkOrderVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private void sendWorkOrderMessageSafely(ProWorkOrder entity) {
        try {
            MessageProducerService producer = messageProducerProvider.getIfAvailable();
            if (producer == null) {
                log.debug("RabbitMQ 未启用，跳过工单消息发送：workOrderId={}", entity.getWorkOrderId());
                return;
            }
            WorkOrderMessageDTO message = WorkOrderMessageDTO.builder()
                    .workOrderId(entity.getWorkOrderId())
                    .orderNo(entity.getOrderNo())
                    .itemId(entity.getItemId())
                    .planQty(entity.getPlanQty())
                    .eventType("WORK_ORDER_CREATED")
                    .createTime(entity.getCreateTime())
                    .build();
            producer.sendWorkOrderMessage(message);
        } catch (Exception e) {
            log.warn("工单消息发送失败（不影响主业务）：workOrderId={}, error={}",
                    entity.getWorkOrderId(), e.getMessage(), e);
        }
    }
}
