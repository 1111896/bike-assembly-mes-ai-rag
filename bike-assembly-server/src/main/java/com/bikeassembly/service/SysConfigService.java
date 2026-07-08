package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.SysConfigDTO;
import com.bikeassembly.entity.SysConfig;
import com.bikeassembly.vo.SysConfigVO;

import java.util.List;

public interface SysConfigService extends IService<SysConfig> {

    SysConfigVO saveConfig(SysConfigDTO dto);

    SysConfigVO updateConfig(Long id, SysConfigDTO dto);

    SysConfigVO getConfigById(Long id);

    List<SysConfigVO> listConfigs(String configKey, String configName);

    void deleteConfig(Long id);
}
