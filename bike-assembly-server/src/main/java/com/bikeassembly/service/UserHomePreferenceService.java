package com.bikeassembly.service;

import com.bikeassembly.dto.HomePreferenceDTO;
import com.bikeassembly.entity.UserHomePreference;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.UserHomePreferenceMapper;
import com.bikeassembly.vo.HomePreferenceVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserHomePreferenceService {
    private static final Set<String> ALLOWED_KEYS = Set.of(
            "workOrder", "workProcess", "inspection", "andon", "repair", "inventory", "aiAssistant");

    private final UserHomePreferenceMapper mapper;
    private final ObjectMapper objectMapper;

    public UserHomePreferenceService(UserHomePreferenceMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    public HomePreferenceVO get(Long userId) {
        UserHomePreference preference = mapper.findByUserId(userId);
        return HomePreferenceVO.builder()
                .shortcutKeys(preference == null ? List.of() : decode(preference.getShortcutKeys()))
                .build();
    }

    public HomePreferenceVO save(Long userId, HomePreferenceDTO dto) {
        List<String> keys = dto.getShortcutKeys();
        if (keys.size() > ALLOWED_KEYS.size() || keys.stream().anyMatch(key -> key == null || !ALLOWED_KEYS.contains(key))) {
            throw new BaseException("包含不支持的快捷功能");
        }
        List<String> normalized = new ArrayList<>(new LinkedHashSet<>(keys));
        if (normalized.size() != keys.size()) {
            throw new BaseException("快捷功能不能重复");
        }
        try {
            UserHomePreference preference = new UserHomePreference();
            preference.setUserId(userId);
            preference.setShortcutKeys(objectMapper.writeValueAsString(normalized));
            mapper.savePreference(preference);
            return HomePreferenceVO.builder().shortcutKeys(normalized).build();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("保存工作台配置失败", e);
        }
    }

    private List<String> decode(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<String> keys = objectMapper.readValue(json, new TypeReference<>() {});
            return keys.stream().filter(key -> key != null && ALLOWED_KEYS.contains(key)).distinct().toList();
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
