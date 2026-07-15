package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.dto.message.WorkOrderMessageDTO;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.mapper.SysRoleMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.MessageProducerService;
import com.bikeassembly.service.ProWorkOrderService;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.entity.SysRole;
import com.bikeassembly.vo.ProWorkOrderVO;
import com.bikeassembly.vo.SimpleUserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    /** 工单状态常量 */
    private static final String ORDER_CLOSED = "2";

    @Override
    public ProWorkOrderVO saveProWorkOrder(ProWorkOrderDTO dto) {
        checkWorkOrderNoUnique(dto.getWorkOrderNo(), null);

        // FK 预校验：物料
        if (dto.getItemId() != null
                && baseItemMapper.selectById(dto.getItemId()) == null) {
            throw new BaseException("物料不存在");
        }
        // FK 预校验：工作单元
        if (dto.getWorkUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getWorkUnitId()) == null) {
            throw new BaseException("工作单元不存在");
        }

        ProWorkOrder entity = toEntity(dto);
        proWorkOrderMapper.insert(entity);
        log.info("新增生产工单成功：workOrderId={}, workOrderNo={}", entity.getWorkOrderId(), entity.getWorkOrderNo());

        // 发送 RabbitMQ 工单消息（RabbitMQ 未启用时优雅降级）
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

        // FK 预校验：物料
        if (dto.getItemId() != null
                && baseItemMapper.selectById(dto.getItemId()) == null) {
            throw new BaseException("物料不存在");
        }
        // FK 预校验：工作单元
        if (dto.getWorkUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getWorkUnitId()) == null) {
            throw new BaseException("工作单元不存在");
        }

        ProWorkOrder entity = toEntity(dto);
        entity.setWorkOrderId(id);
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

    @Override
    public PageResult<ProWorkOrderVO> listProWorkOrders(Long page, Long size, String orderNo, String productName, String scope) {
        // dataScope=ALL 的用户（管理员等），mine 等同于 all
        boolean isMine = "mine".equals(scope) && !"ALL".equals(BaseContext.getCurrentDataScope());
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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProWorkOrderVO assignAssignee(Long workOrderId, Long userId) {
        ProWorkOrder existing = proWorkOrderMapper.selectById(workOrderId);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        // 已关闭工单不能重新指派
        if (ORDER_CLOSED.equals(existing.getStatus())) {
            throw new BaseException("已关闭的工单不可指派执行人");
        }
        if (existing.getAssigneeUserId() != null) {
            throw new BaseException("该工单已指派执行人，请使用更换操作");
        }

        // 校验目标用户是否可用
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
        if (ORDER_CLOSED.equals(existing.getStatus())) {
            throw new BaseException("已关闭的工单不可更换执行人");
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
        proWorkOrderMapper.updateById(entity);
        log.info("更换执行人成功：workOrderId={}, oldAssigneeUserId={}, newAssigneeUserId={}", workOrderId, oldAssigneeUserId, userId);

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
        if (ORDER_CLOSED.equals(existing.getStatus())) {
            throw new BaseException("已关闭的工单不可取消指派");
        }

        ProWorkOrder entity = new ProWorkOrder();
        entity.setWorkOrderId(workOrderId);
        entity.setAssigneeUserId(null);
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

    private void checkWorkOrderNoUnique(String workOrderNo, Long excludeId) {
        LambdaQueryWrapper<ProWorkOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProWorkOrder::getWorkOrderNo, workOrderNo);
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

    /**
     * 安全发送工单创建消息。
     * <p>
     * 当 RabbitMQ 未启用（{@code app.rabbitmq.enabled=false}）时，
     * {@code MessageProducerService} Bean 不存在，通过 {@code ObjectProvider} 优雅降级。
     * 发送失败不影响主业务创建结果。
     */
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
