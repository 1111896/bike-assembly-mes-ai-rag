package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.SysConfigDTO;
import com.bikeassembly.entity.SysConfig;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.mapper.SysConfigMapper;
import com.bikeassembly.service.SysConfigService;
import com.bikeassembly.vo.SysConfigVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;


@Service
@Slf4j
public class SysConfigServiceImpl extends ServiceImpl<SysConfigMapper, SysConfig> implements SysConfigService {

    @Autowired
    private SysConfigMapper sysConfigMapper;

    @Override
    public SysConfigVO saveConfig(SysConfigDTO dto) {
        checkConfigKeyUnique(dto.getConfigKey(), null);

        SysConfig entity = toEntity(dto);
        sysConfigMapper.insert(entity);
        log.info("新增系统配置成功：configId={}, configKey={}", entity.getConfigId(), entity.getConfigKey());

        return toVO(entity);
    }

    @Override
    public SysConfigVO updateConfig(Long id, SysConfigDTO dto) {
        SysConfig existing = sysConfigMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        checkConfigKeyUnique(dto.getConfigKey(), id);

        SysConfig entity = toEntity(dto);
        entity.setConfigId(id);
        sysConfigMapper.updateById(entity);
        log.info("修改系统配置成功：configId={}", id);

        SysConfig updated = sysConfigMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public SysConfigVO getConfigById(Long id) {
        SysConfig entity = sysConfigMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<SysConfigVO> listConfigs(Long page, Long size, String configKey, String configName) {
        LambdaQueryWrapper<SysConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(configKey != null && !configKey.isBlank(), SysConfig::getConfigKey, configKey)
               .like(configName != null && !configName.isBlank(), SysConfig::getConfigName, configName);
        Page<SysConfig> pageParam = new Page<>(page, size);
        IPage<SysConfig> pageResult = sysConfigMapper.selectPage(pageParam, wrapper);
        List<SysConfigVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteConfig(Long id) {
        SysConfig existing = sysConfigMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        sysConfigMapper.deleteById(id);
        log.info("删除系统配置成功：configId={}", id);
    }

    private void checkConfigKeyUnique(String configKey, Long excludeId) {
        LambdaQueryWrapper<SysConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysConfig::getConfigKey, configKey);
        if (excludeId != null) {
            wrapper.ne(SysConfig::getConfigId, excludeId);
        }
        if (sysConfigMapper.selectCount(wrapper) > 0) {
            throw new BaseException("配置键已存在：" + configKey);
        }
    }

    private SysConfig toEntity(SysConfigDTO dto) {
        SysConfig entity = new SysConfig();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private SysConfigVO toVO(SysConfig entity) {
        SysConfigVO vo = new SysConfigVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
