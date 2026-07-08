package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.WmsInventoryDTO;
import com.bikeassembly.entity.WmsInventory;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.WmsInventoryMapper;
import com.bikeassembly.service.WmsInventoryService;
import com.bikeassembly.vo.WmsInventoryVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class WmsInventoryServiceImpl extends ServiceImpl<WmsInventoryMapper, WmsInventory> implements WmsInventoryService {

    @Autowired
    private WmsInventoryMapper wmsInventoryMapper;

    @Override
    public WmsInventoryVO saveWmsInventory(WmsInventoryDTO dto) {
        WmsInventory entity = toEntity(dto);
        wmsInventoryMapper.insert(entity);
        log.info("新增库存成功：inventoryId={}", entity.getInventoryId());

        return toVO(entity);
    }

    @Override
    public WmsInventoryVO updateWmsInventory(Long id, WmsInventoryDTO dto) {
        WmsInventory existing = wmsInventoryMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        WmsInventory entity = toEntity(dto);
        entity.setInventoryId(id);
        wmsInventoryMapper.updateById(entity);
        log.info("修改库存成功：inventoryId={}", id);

        WmsInventory updated = wmsInventoryMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public WmsInventoryVO getWmsInventoryById(Long id) {
        WmsInventory entity = wmsInventoryMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public List<WmsInventoryVO> listWmsInventories(String itemCode, String itemName, String warehouseName) {
        boolean hasFilter = (itemCode != null && !itemCode.isBlank())
                || (itemName != null && !itemName.isBlank())
                || (warehouseName != null && !warehouseName.isBlank());
        List<WmsInventory> entities;
        if (hasFilter) {
            entities = wmsInventoryMapper.selectListByCondition(itemCode, itemName, warehouseName);
        } else {
            entities = wmsInventoryMapper.selectList(null);
        }
        return entities.stream().map(this::toVO).toList();
    }

    @Override
    public void deleteWmsInventory(Long id) {
        WmsInventory existing = wmsInventoryMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        wmsInventoryMapper.deleteById(id);
        log.info("删除库存成功：inventoryId={}", id);
    }

    private WmsInventory toEntity(WmsInventoryDTO dto) {
        WmsInventory entity = new WmsInventory();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private WmsInventoryVO toVO(WmsInventory entity) {
        WmsInventoryVO vo = new WmsInventoryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
