package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.ProWorkOrderDTO;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.service.ProWorkOrderService;
import com.bikeassembly.vo.ProWorkOrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class ProWorkOrderServiceImpl extends ServiceImpl<ProWorkOrderMapper, ProWorkOrder> implements ProWorkOrderService {

    @Autowired
    private ProWorkOrderMapper proWorkOrderMapper;
    @Autowired
    private BaseItemMapper baseItemMapper;
    @Autowired
    private BaseWorkUnitMapper baseWorkUnitMapper;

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
    public List<ProWorkOrderVO> listProWorkOrders(String orderNo, String productName) {
        boolean hasFilter = (orderNo != null && !orderNo.isBlank())
                || (productName != null && !productName.isBlank());
        List<ProWorkOrder> entities;
        if (hasFilter) {
            entities = proWorkOrderMapper.selectListByCondition(orderNo, productName);
        } else {
            entities = proWorkOrderMapper.selectList(null);
        }
        return entities.stream().map(this::toVO).toList();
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
}
