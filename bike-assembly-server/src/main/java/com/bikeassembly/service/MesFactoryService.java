package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.dto.MesFactoryDTO;
import com.bikeassembly.entity.BaseWorkUnit;
import com.bikeassembly.entity.MesFactory;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.mapper.MesFactoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MesFactoryService {
    private final MesFactoryMapper mapper;
    private final BaseWorkUnitMapper workUnitMapper;
    private final OutboxPublisher outboxPublisher;

    @Transactional(readOnly = true)
    public List<MesFactory> list() { return mapper.selectList(new LambdaQueryWrapper<MesFactory>().orderByAsc(MesFactory::getFactoryName)); }

    @Transactional
    public MesFactory save(MesFactoryDTO dto) {
        validate(dto);
        if (mapper.selectCount(new LambdaQueryWrapper<MesFactory>().eq(MesFactory::getFactoryCode, dto.getFactoryCode())) > 0)
            throw new BaseException("厂区编码已存在");
        MesFactory factory = new MesFactory();
        BeanUtils.copyProperties(dto, factory);
        if (factory.getStatus() == null) factory.setStatus("0");
        mapper.insert(factory);
        outboxPublisher.requestGraphRefresh("MES_FACTORY");
        return factory;
    }

    @Transactional
    public MesFactory update(Long id, MesFactoryDTO dto) {
        validate(dto);
        MesFactory factory = mapper.selectById(id);
        if (factory == null) throw new BaseException("厂区不存在");
        if (mapper.selectCount(new LambdaQueryWrapper<MesFactory>().eq(MesFactory::getFactoryCode, dto.getFactoryCode())
                .ne(MesFactory::getFactoryId, id)) > 0) throw new BaseException("厂区编码已存在");
        BeanUtils.copyProperties(dto, factory);
        factory.setFactoryId(id);
        mapper.updateById(factory);
        outboxPublisher.requestGraphRefresh("MES_FACTORY");
        return factory;
    }

    @Transactional
    public void delete(Long id) {
        if (mapper.selectById(id) == null) throw new BaseException("厂区不存在");
        if (workUnitMapper.selectCount(new LambdaQueryWrapper<BaseWorkUnit>().eq(BaseWorkUnit::getFactoryId, id)) > 0)
            throw new BaseException("该厂区仍关联生产单元，请先调整归属");
        mapper.deleteById(id);
    }

    private static void validate(MesFactoryDTO dto) {
        BigDecimal lat = dto.getLatitude(), lon = dto.getLongitude();
        if ((lat == null) != (lon == null)) throw new BaseException("经纬度须同时填写或同时留空");
        if (lat != null && (lat.compareTo(BigDecimal.valueOf(-90)) < 0 || lat.compareTo(BigDecimal.valueOf(90)) > 0
                || lon.compareTo(BigDecimal.valueOf(-180)) < 0 || lon.compareTo(BigDecimal.valueOf(180)) > 0))
            throw new BaseException("经纬度超出范围");
        if (dto.getStatus() == null) dto.setStatus("0");
        if (!"0".equals(dto.getStatus()) && !"1".equals(dto.getStatus())) throw new BaseException("厂区状态无效");
    }
}
