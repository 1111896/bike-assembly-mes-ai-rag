package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.BaseBomDTO;
import com.bikeassembly.entity.BaseBom;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseBomMapper;
import com.bikeassembly.service.BaseBomService;
import com.bikeassembly.vo.BaseBomVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class BaseBomServiceImpl extends ServiceImpl<BaseBomMapper, BaseBom> implements BaseBomService {

    @Autowired
    private BaseBomMapper baseBomMapper;

    @Override
    public BaseBomVO saveBom(BaseBomDTO dto) {
        BaseBom entity = toEntity(dto);
        baseBomMapper.insert(entity);
        log.info("新增BOM成功：bomId={}, bomCode={}", entity.getBomId(), entity.getBomCode());

        return toVO(entity);
    }

    @Override
    public BaseBomVO updateBom(Long id, BaseBomDTO dto) {
        BaseBom existing = baseBomMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        BaseBom entity = toEntity(dto);
        entity.setBomId(id);
        baseBomMapper.updateById(entity);
        log.info("修改BOM成功：bomId={}", id);

        BaseBom updated = baseBomMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public BaseBomVO getBomById(Long id) {
        BaseBom entity = baseBomMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public List<BaseBomVO> listBoms() {
        List<BaseBom> entities = baseBomMapper.selectList(null);
        return entities.stream().map(this::toVO).toList();
    }

    @Override
    public void deleteBom(Long id) {
        BaseBom existing = baseBomMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        baseBomMapper.deleteById(id);
        log.info("删除BOM成功：bomId={}", id);
    }

    private BaseBom toEntity(BaseBomDTO dto) {
        BaseBom entity = new BaseBom();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private BaseBomVO toVO(BaseBom entity) {
        BaseBomVO vo = new BaseBomVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
