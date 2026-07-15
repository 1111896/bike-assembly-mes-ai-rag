package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.EqmRepairOrderDTO;
import com.bikeassembly.entity.EqmRepairOrder;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.EqmRepairOrderMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.EqmRepairOrderService;
import com.bikeassembly.vo.EqmRepairOrderVO;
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
public class EqmRepairOrderServiceImpl extends ServiceImpl<EqmRepairOrderMapper, EqmRepairOrder> implements EqmRepairOrderService {

    @Autowired
    private EqmRepairOrderMapper eqmRepairOrderMapper;
    @Autowired
    private BaseEquipmentMapper baseEquipmentMapper;

    /**
     * 维修状态机：
     * 0 = 待受理 → 1 = 维修中 → 2 = 已完成
     */
    private static final String STATUS_PENDING = "0";
    private static final String STATUS_REPAIRING = "1";
    private static final String STATUS_COMPLETED = "2";

    @Override
    public EqmRepairOrderVO saveEqmRepairOrder(EqmRepairOrderDTO dto) {
        checkEquipmentExists(dto.getEquipmentId());

        EqmRepairOrder entity = toEntity(dto);
        eqmRepairOrderMapper.insert(entity);
        log.info("新增设备维修工单成功：repairId={}", entity.getRepairId());

        return toVO(entity);
    }

    @Override
    public EqmRepairOrderVO updateEqmRepairOrder(Long id, EqmRepairOrderDTO dto) {
        EqmRepairOrder existing = eqmRepairOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        // 已完成记录不允许修改
        if (STATUS_COMPLETED.equals(existing.getStatus())) {
            throw new BaseException("已完成的维修单不可修改");
        }

        if (dto.getEquipmentId() != null) {
            checkEquipmentExists(dto.getEquipmentId());
        }

        // 禁止前端传入 user_id 字段
        dto.setReporterUserId(null);
        dto.setHandlerUserId(null);

        EqmRepairOrder entity = toEntity(dto);
        entity.setRepairId(id);
        eqmRepairOrderMapper.updateById(entity);
        log.info("修改设备维修工单成功：repairId={}", id);

        EqmRepairOrder updated = eqmRepairOrderMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EqmRepairOrderVO acceptEqmRepairOrder(Long id) {
        EqmRepairOrder existing = eqmRepairOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从待受理变为维修中
        if (!STATUS_PENDING.equals(existing.getStatus())) {
            if (STATUS_REPAIRING.equals(existing.getStatus())) {
                throw new BaseException("该维修单已被受理，请勿重复操作");
            }
            if (STATUS_COMPLETED.equals(existing.getStatus())) {
                throw new BaseException("已完成的维修单不可再次受理");
            }
            throw new BaseException("当前状态不允许受理操作");
        }

        Long currentUserId = BaseContext.getCurrentId();
        EqmRepairOrder entity = new EqmRepairOrder();
        entity.setRepairId(id);
        entity.setStatus(STATUS_REPAIRING);
        entity.setHandlerUserId(currentUserId);
        eqmRepairOrderMapper.updateById(entity);
        log.info("受理维修单成功：repairId={}, handlerUserId={}", id, currentUserId);

        EqmRepairOrder updated = eqmRepairOrderMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EqmRepairOrderVO completeEqmRepairOrder(Long id) {
        EqmRepairOrder existing = eqmRepairOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从维修中变为已完成
        if (!STATUS_REPAIRING.equals(existing.getStatus())) {
            if (STATUS_COMPLETED.equals(existing.getStatus())) {
                throw new BaseException("该维修单已完成，请勿重复操作");
            }
            if (STATUS_PENDING.equals(existing.getStatus())) {
                throw new BaseException("待受理的维修单请先受理");
            }
            throw new BaseException("当前状态不允许完成操作");
        }

        // 归属校验：只有受理人可以完成
        Long currentUserId = BaseContext.getCurrentId();
        if (existing.getHandlerUserId() != null && !existing.getHandlerUserId().equals(currentUserId)) {
            throw new BaseException("只能完成自己受理的维修单");
        }

        EqmRepairOrder entity = new EqmRepairOrder();
        entity.setRepairId(id);
        entity.setStatus(STATUS_COMPLETED);
        entity.setFinishTime(LocalDateTime.now());
        eqmRepairOrderMapper.updateById(entity);
        log.info("完成维修单成功：repairId={}, userId={}", id, currentUserId);

        EqmRepairOrder updated = eqmRepairOrderMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public EqmRepairOrderVO getEqmRepairOrderById(Long id) {
        EqmRepairOrder entity = eqmRepairOrderMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<EqmRepairOrderVO> listEqmRepairOrders(Long page, Long size, String scope, String relation) {
        Page<EqmRepairOrder> pageParam = new Page<>(page, size);
        IPage<EqmRepairOrder> pageResult;

        Long reporterUserId = null;
        Long handlerUserId = null;
        Boolean isPending = null;

        // dataScope=ALL 的用户（管理员等），mine 等同于 all
        boolean isMine = "mine".equals(scope) && !"ALL".equals(BaseContext.getCurrentDataScope());

        if ("pending".equals(relation)) {
            isPending = true;
        } else if ("handled".equals(relation)) {
            handlerUserId = BaseContext.getCurrentId();
        } else if (isMine) {
            reporterUserId = BaseContext.getCurrentId();
        }

        boolean hasFilter = reporterUserId != null || handlerUserId != null || isPending != null;

        if (hasFilter) {
            pageResult = eqmRepairOrderMapper.selectPageByCondition(pageParam, reporterUserId, handlerUserId, isPending);
        } else {
            pageResult = eqmRepairOrderMapper.selectPage(pageParam, null);
        }

        List<EqmRepairOrderVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteEqmRepairOrder(Long id) {
        EqmRepairOrder existing = eqmRepairOrderMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        eqmRepairOrderMapper.deleteById(id);
        log.info("删除设备维修工单成功：repairId={}", id);
    }

    private void checkEquipmentExists(Long equipmentId) {
        if (baseEquipmentMapper.selectById(equipmentId) == null) {
            throw new BaseException("设备不存在");
        }
    }

    private EqmRepairOrder toEntity(EqmRepairOrderDTO dto) {
        EqmRepairOrder entity = new EqmRepairOrder();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private EqmRepairOrderVO toVO(EqmRepairOrder entity) {
        EqmRepairOrderVO vo = new EqmRepairOrderVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
