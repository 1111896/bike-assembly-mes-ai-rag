package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.WmsStockDocDTO;
import com.bikeassembly.entity.WmsStockDoc;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.WmsStockDocMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.WmsStockDocService;
import com.bikeassembly.vo.WmsStockDocVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

import java.util.stream.Collectors;

@Service
@Slf4j
public class WmsStockDocServiceImpl extends ServiceImpl<WmsStockDocMapper, WmsStockDoc> implements WmsStockDocService {

    @Autowired
    private WmsStockDocMapper wmsStockDocMapper;

    @Override
    public WmsStockDocVO saveWmsStockDoc(WmsStockDocDTO dto) {
        WmsStockDoc entity = toEntity(dto);
        wmsStockDocMapper.insert(entity);
        log.info("新增库存单据成功：docId={}, docNo={}", entity.getDocId(), entity.getDocNo());

        return toVO(entity);
    }

    @Override
    public WmsStockDocVO updateWmsStockDoc(Long id, WmsStockDocDTO dto) {
        WmsStockDoc existing = wmsStockDocMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        WmsStockDoc entity = toEntity(dto);
        entity.setDocId(id);
        wmsStockDocMapper.updateById(entity);
        log.info("修改库存单据成功：docId={}", id);

        WmsStockDoc updated = wmsStockDocMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public WmsStockDocVO getWmsStockDocById(Long id) {
        WmsStockDoc entity = wmsStockDocMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<WmsStockDocVO> listWmsStockDocs(Long page, Long size) {
        Page<WmsStockDoc> pageParam = new Page<>(page, size);
        IPage<WmsStockDoc> pageResult = wmsStockDocMapper.selectPage(pageParam, null);
        List<WmsStockDocVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteWmsStockDoc(Long id) {
        WmsStockDoc existing = wmsStockDocMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        wmsStockDocMapper.deleteById(id);
        log.info("删除库存单据成功：docId={}", id);
    }

    private WmsStockDoc toEntity(WmsStockDocDTO dto) {
        WmsStockDoc entity = new WmsStockDoc();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private WmsStockDocVO toVO(WmsStockDoc entity) {
        WmsStockDocVO vo = new WmsStockDocVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
