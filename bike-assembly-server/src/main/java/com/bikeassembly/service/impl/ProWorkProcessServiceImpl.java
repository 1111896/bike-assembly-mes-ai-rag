package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.ProWorkProcessDTO;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import com.bikeassembly.service.ProWorkProcessService;
import com.bikeassembly.vo.ProWorkProcessVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class ProWorkProcessServiceImpl extends ServiceImpl<ProWorkProcessMapper, ProWorkProcess> implements ProWorkProcessService {

    @Autowired
    private ProWorkProcessMapper proWorkProcessMapper;

    @Override
    public ProWorkProcessVO saveProWorkProcess(ProWorkProcessDTO dto) {
        ProWorkProcess entity = toEntity(dto);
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

        ProWorkProcess entity = toEntity(dto);
        entity.setProcessRecordId(id);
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
    public List<ProWorkProcessVO> listProWorkProcesses() {
        List<ProWorkProcess> entities = proWorkProcessMapper.selectList(null);
        return entities.stream().map(this::toVO).toList();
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
