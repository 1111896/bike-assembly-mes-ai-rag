package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.BaseRouteDTO;
import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.entity.BaseProcess;
import com.bikeassembly.entity.BaseRoute;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.BaseProcessMapper;
import com.bikeassembly.mapper.BaseRouteMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.BaseRouteService;
import com.bikeassembly.vo.BaseRouteVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class BaseRouteServiceImpl extends ServiceImpl<BaseRouteMapper, BaseRoute> implements BaseRouteService {

    @Autowired
    private BaseRouteMapper baseRouteMapper;

    @Autowired
    private BaseItemMapper baseItemMapper;

    @Autowired
    private BaseProcessMapper baseProcessMapper;

    private static final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public BaseRouteVO saveRoute(BaseRouteDTO dto) {
        checkItemExists(dto.getItemId());
        checkRouteCodeUnique(dto.getRouteCode(), dto.getVersion(), null);

        // V3.5: 校验并标准化 stepsJson，再保存
        dto.setStepsJson(validateAndNormalizeStepsJson(dto.getStepsJson()));

        BaseRoute entity = toEntity(dto);
        baseRouteMapper.insert(entity);
        log.info("新增工艺路线成功：routeId={}, routeCode={}", entity.getRouteId(), entity.getRouteCode());

        return toVO(entity);
    }

    @Override
    public BaseRouteVO updateRoute(Long id, BaseRouteDTO dto) {
        BaseRoute existing = baseRouteMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        if (dto.getItemId() != null) {
            checkItemExists(dto.getItemId());
        }
        if (dto.getRouteCode() != null) {
            String versionToCheck = dto.getVersion() != null ? dto.getVersion() : existing.getVersion();
            checkRouteCodeUnique(dto.getRouteCode(), versionToCheck, id);
        }

        // V3.5: 仅当传入了 stepsJson 时才重新校验并标准化；未传入时保留原值
        if (dto.getStepsJson() != null && !dto.getStepsJson().isBlank()) {
            dto.setStepsJson(validateAndNormalizeStepsJson(dto.getStepsJson()));
        }

        BaseRoute entity = toEntity(dto);
        entity.setRouteId(id);

        // 没有传入 stepsJson 时，保留数据库中已有的 stepsJson，避免被 BeanUtils 的 null 覆盖
        if (dto.getStepsJson() == null || dto.getStepsJson().isBlank()) {
            entity.setStepsJson(existing.getStepsJson());
        }

        baseRouteMapper.updateById(entity);
        log.info("修改工艺路线成功：routeId={}", id);

        BaseRoute updated = baseRouteMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public BaseRouteVO getRouteById(Long id) {
        BaseRoute entity = baseRouteMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<BaseRouteVO> listRoutes(Long page, Long size) {
        Page<BaseRoute> pageParam = new Page<>(page, size);
        IPage<BaseRoute> pageResult = baseRouteMapper.selectPage(pageParam, null);
        List<BaseRouteVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteRoute(Long id) {
        BaseRoute existing = baseRouteMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        int refCount = baseRouteMapper.countReferences(id);
        if (refCount > 0) {
            throw new BaseException("该工艺路线被 " + refCount + " 条业务数据引用，无法删除");
        }

        baseRouteMapper.deleteById(id);
        log.info("删除工艺路线成功：routeId={}", id);
    }

    private void checkItemExists(Long itemId) {
        if (baseItemMapper.selectById(itemId) == null) {
            throw new BaseException("物料不存在");
        }
    }

    /**
     * 校验路线编码 + 版本联合唯一。
     * 允许同一编码存在多个版本（如 ASM-001 V1.0 / ASM-001 V2.0）。
     */
    private void checkRouteCodeUnique(String routeCode, String version, Long excludeId) {
        LambdaQueryWrapper<BaseRoute> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BaseRoute::getRouteCode, routeCode)
               .eq(BaseRoute::getVersion, version);
        if (excludeId != null) {
            wrapper.ne(BaseRoute::getRouteId, excludeId);
        }
        if (baseRouteMapper.selectCount(wrapper) > 0) {
            throw new BaseException("工艺路线编码+版本已存在：" + routeCode + " " + version);
        }
    }

    private BaseRoute toEntity(BaseRouteDTO dto) {
        BaseRoute entity = new BaseRoute();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private BaseRouteVO toVO(BaseRoute entity) {
        BaseRouteVO vo = new BaseRouteVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    // ==================== V3.5 stepsJson 校验与标准化 ====================

    /**
     * 校验并标准化工艺路线的 stepsJson。
     *
     * <p>职责：
     * <ol>
     *   <li>基础格式校验：非空、合法 JSON、根节点为非空数组、每步为对象、每步有有效 processId</li>
     *   <li>顺序号规则：兼容 stepSeq / seq 两种输入，强制全填或全不填，校验连续不重复</li>
     *   <li>标准化输出：删除 seq 等临时字段，仅保留 processId + stepSeq，按 stepSeq 升序排列</li>
     * </ol>
     *
     * @param stepsJson 原始 stepsJson 字符串
     * @return 标准化后的 stepsJson 字符串
     * @throws BaseException 校验不通过时抛出
     */
    private String validateAndNormalizeStepsJson(String stepsJson) {
        // 1. 非空校验
        if (stepsJson == null || stepsJson.isBlank()) {
            throw new BaseException("工艺路线步骤不能为空");
        }

        // 2. JSON 格式校验
        JsonNode root;
        try {
            root = objectMapper.readTree(stepsJson);
        } catch (Exception e) {
            throw new BaseException("工艺路线步骤JSON格式错误");
        }

        // 3. 根节点必须是非空数组
        if (!root.isArray() || root.size() == 0) {
            throw new BaseException("工艺路线步骤不能为空");
        }

        // 4-9. 逐步骤校验
        List<StepEntry> entries = new ArrayList<>();

        for (int i = 0; i < root.size(); i++) {
            JsonNode step = root.get(i);

            // 4. 每个元素必须是对象
            if (!step.isObject()) {
                throw new BaseException("工艺路线步骤必须为对象（第" + (i + 1) + "步）");
            }

            // 5-6. 提取并校验 processId
            Long processId = extractProcessId(step);
            if (processId == null || processId <= 0) {
                throw new BaseException("工艺路线第" + (i + 1) + "步缺少有效的processId");
            }

            // 7-8. 工序必须存在
            BaseProcess process = baseProcessMapper.selectById(processId);
            if (process == null) {
                throw new BaseException("基础工序不存在：processId=" + processId);
            }

            // 9. 工序已禁用（项目约定 status="0" 为启用，其他为禁用）
            if (!"0".equals(process.getStatus())) {
                throw new BaseException("基础工序已禁用：" + process.getProcessName()
                        + "（processId=" + processId + "）");
            }

            // 二. 提取顺序号（兼容 stepSeq / seq）
            Integer stepSeq = extractStepSeq(step);
            entries.add(new StepEntry(processId, stepSeq));
        }

        // 二. 顺序号规则：禁止混合填写
        long countWithSeq = entries.stream().filter(e -> e.stepSeq != null).count();
        long countWithoutSeq = entries.size() - countWithSeq;

        if (countWithSeq > 0 && countWithoutSeq > 0) {
            throw new BaseException("工序顺序号不能混合填写：要么全部填写，要么全部不填写");
        }

        // 方式一：全部未填写 → 按数组顺序自动生成 1,2,3...
        if (countWithoutSeq == entries.size()) {
            for (int i = 0; i < entries.size(); i++) {
                entries.get(i).stepSeq = i + 1;
            }
        }

        // 方式二：全部填写 → 校验顺序号规则
        if (countWithSeq == entries.size()) {
            Set<Integer> seqSet = new HashSet<>();
            int maxSeq = 0;
            for (StepEntry e : entries) {
                if (e.stepSeq <= 0) {
                    throw new BaseException("工序顺序号必须大于0：stepSeq=" + e.stepSeq);
                }
                if (!seqSet.add(e.stepSeq)) {
                    throw new BaseException("工序顺序号重复：stepSeq=" + e.stepSeq);
                }
                if (e.stepSeq > maxSeq) {
                    maxSeq = e.stepSeq;
                }
            }
            // 从 1 开始连续排列，不允许缺号
            if (maxSeq != entries.size()) {
                throw new BaseException("工序顺序号不连续：共" + entries.size()
                        + "道工序，最大序号为" + maxSeq + "，存在缺号");
            }
        }

        // 三. 按 stepSeq 升序排序
        entries.sort(Comparator.comparingInt(e -> e.stepSeq));

        // 四. 生成标准化 JSON：仅保留 processId 和 stepSeq
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (StepEntry e : entries) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("processId", e.processId);
            item.put("stepSeq", e.stepSeq);
            normalized.add(item);
        }

        try {
            return objectMapper.writeValueAsString(normalized);
        } catch (Exception e) {
            throw new BaseException("工艺路线步骤序列化失败");
        }
    }

    /**
     * 从步骤节点中提取 processId（仅支持数字形式的 processId 字段）。
     */
    private Long extractProcessId(JsonNode step) {
        if (step.has("processId")) {
            JsonNode pidNode = step.get("processId");
            if (pidNode.isNumber()) {
                return pidNode.asLong();
            }
            if (pidNode.isTextual()) {
                try {
                    return Long.parseLong(pidNode.asText());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    /**
     * 从步骤节点中提取顺序号（兼容 stepSeq / seq）。
     *
     * @return 顺序号；未填写时返回 null
     */
    private Integer extractStepSeq(JsonNode step) {
        if (step.has("stepSeq")) {
            JsonNode node = step.get("stepSeq");
            if (node.isNumber()) {
                return node.asInt();
            }
        }
        if (step.has("seq")) {
            JsonNode node = step.get("seq");
            if (node.isNumber()) {
                return node.asInt();
            }
        }
        return null;
    }

    /**
     * 步骤条目（用于校验期间的中间表示）。
     */
    private static class StepEntry {
        final Long processId;
        Integer stepSeq;

        StepEntry(Long processId, Integer stepSeq) {
            this.processId = processId;
            this.stepSeq = stepSeq;
        }
    }
}
