package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.entity.AiWorkflowVersion;
import com.bikeassembly.entity.AiWorkflowRunStep;
import com.bikeassembly.mapper.AiWorkflowVersionMapper;
import com.bikeassembly.mapper.AiWorkflowRunStepMapper;
import com.bikeassembly.vo.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AiWorkflowService {
    private final AiWorkflowVersionMapper mapper;
    private final AiWorkflowRunStepMapper stepMapper;
    private final ObjectMapper objectMapper;

    public List<AiWorkflowVersionVO> list(boolean all) {
        return mapper.selectList(new LambdaQueryWrapper<AiWorkflowVersion>()
                .in(AiWorkflowVersion::getStatus, all ? List.of("DRAFT", "PUBLISHED", "ARCHIVED") : List.of("PUBLISHED"))
                .orderByAsc(AiWorkflowVersion::getRetrievalMode).orderByDesc(AiWorkflowVersion::getVersion))
                .stream().map(this::toVO).toList();
    }

    public AiWorkflowVersionVO getPublished(String mode) {
        AiWorkflowVersion selected = mapper.selectOne(new LambdaQueryWrapper<AiWorkflowVersion>()
                .eq(AiWorkflowVersion::getRetrievalMode, AiWorkflowGraph.mode(mode))
                .eq(AiWorkflowVersion::getStatus, "PUBLISHED").orderByDesc(AiWorkflowVersion::getVersion).last("LIMIT 1"));
        if (selected == null) throw new IllegalStateException("该模式尚无已发布工作流，请先执行 AI 工作台数据库升级");
        requireValid(readDefinition(selected.getDefinitionJson()), selected.getRetrievalMode());
        return toVO(selected);
    }

    public AiWorkflowVersionVO get(Long id) { return toVO(require(id)); }

    public List<AiWorkflowNodeVO> executionPlan(Long id, String mode) {
        AiWorkflowDefinitionVO definition;
        if (id == null) definition = AiWorkflowGraph.defaults(mode);
        else {
            AiWorkflowVersion version = require(id);
            if (!Set.of("PUBLISHED", "ARCHIVED").contains(version.getStatus())) throw new IllegalArgumentException("草稿工作流不能用于问答");
            if (!AiWorkflowGraph.mode(mode).equals(version.getRetrievalMode())) throw new IllegalArgumentException("工作流版本与检索模式不一致");
            definition = readDefinition(version.getDefinitionJson());
        }
        requireValid(definition, mode);
        return AiWorkflowGraph.topological(definition);
    }

    public AiWorkflowDefinitionVO executionDefinition(Long id, String mode) {
        if (id == null) return AiWorkflowGraph.defaults(mode);
        AiWorkflowVersion version = require(id);
        if (!Set.of("PUBLISHED", "ARCHIVED").contains(version.getStatus())
                || !AiWorkflowGraph.mode(mode).equals(version.getRetrievalMode()))
            throw new IllegalArgumentException("对话绑定的工作流版本不可用");
        AiWorkflowDefinitionVO definition = readDefinition(version.getDefinitionJson());
        requireValid(definition, mode);
        return definition;
    }

    @Transactional
    public AiWorkflowVersionVO saveDraft(String name, String mode, AiWorkflowDefinitionVO definition, Long userId) {
        mode = AiWorkflowGraph.mode(mode); requireValid(definition, mode);
        List<AiWorkflowVersion> versions = mapper.lockMode(mode);
        AiWorkflowVersion draft = versions.stream().filter(v -> "DRAFT".equals(v.getStatus()))
                .max(Comparator.comparing(AiWorkflowVersion::getVersion)).orElse(null);
        if (draft == null) {
            draft = new AiWorkflowVersion(); draft.setRetrievalMode(mode);
            draft.setVersion(versions.stream().mapToInt(AiWorkflowVersion::getVersion).max().orElse(0) + 1);
            draft.setStatus("DRAFT"); draft.setCreatedBy(userId); draft.setCreatedAt(LocalDateTime.now());
        }
        draft.setName(cleanName(name, mode)); draft.setDefinitionJson(writeJson(definition));
        if (draft.getWorkflowVersionId() == null) mapper.insert(draft); else mapper.updateById(draft);
        return toVO(draft);
    }

    @Transactional
    public AiWorkflowVersionVO publish(Long id) {
        AiWorkflowVersion beforeLock = require(id);
        List<AiWorkflowVersion> versions = mapper.lockMode(beforeLock.getRetrievalMode());
        AiWorkflowVersion draft = require(id);
        if (!"DRAFT".equals(draft.getStatus())) throw new IllegalStateException("只能发布草稿版本");
        requireValid(readDefinition(draft.getDefinitionJson()), draft.getRetrievalMode());
        versions.stream().filter(v -> "PUBLISHED".equals(v.getStatus())).forEach(current -> {
            current.setStatus("ARCHIVED"); mapper.updateById(current);
        });
        draft.setStatus("PUBLISHED"); draft.setPublishedAt(LocalDateTime.now()); mapper.updateById(draft);
        return toVO(draft);
    }

    @Transactional
    public AiWorkflowVersionVO restore(Long id, Long userId) {
        AiWorkflowVersion source = require(id);
        if ("DRAFT".equals(source.getStatus())) throw new IllegalArgumentException("只能恢复已发布的历史版本");
        List<AiWorkflowVersion> versions = mapper.lockMode(source.getRetrievalMode());
        if (versions.stream().anyMatch(v -> "DRAFT".equals(v.getStatus()))) throw new IllegalStateException("已有草稿，请先完成草稿的编辑或发布");
        AiWorkflowVersion draft = new AiWorkflowVersion();
        draft.setName(source.getName()); draft.setRetrievalMode(source.getRetrievalMode());
        draft.setVersion(versions.stream().mapToInt(AiWorkflowVersion::getVersion).max().orElse(0) + 1);
        draft.setStatus("DRAFT"); draft.setDefinitionJson(source.getDefinitionJson());
        draft.setCreatedBy(userId); draft.setCreatedAt(LocalDateTime.now()); mapper.insert(draft);
        return toVO(draft);
    }

    public List<String> validate(AiWorkflowDefinitionVO flow, String mode) { return AiWorkflowGraph.validate(flow, mode); }
    private void requireValid(AiWorkflowDefinitionVO flow, String mode) {
        List<String> errors = validate(flow, mode);
        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("；", errors));
    }

    public void recordExecution(Long owner, Long conversation, Long message, Long version, AiQueryVO answer) {
        if (answer.getRunSteps() == null) return;
        for (AiWorkflowRunStepVO recorded : answer.getRunSteps()) {
            AiWorkflowRunStep step = new AiWorkflowRunStep();
            step.setOwnerId(owner); step.setConversationId(conversation); step.setMessageId(message); step.setWorkflowVersionId(version);
            step.setNodeId(recorded.getNodeId()); step.setStepCode(recorded.getStepCode()); step.setStepName(recorded.getStepName());
            step.setStatus(recorded.getStatus()); step.setResultCount(recorded.getResultCount()); step.setDetail(recorded.getDetail());
            step.setStartedAt(recorded.getStartedAt()); step.setFinishedAt(recorded.getFinishedAt()); step.setDurationMs(recorded.getDurationMs());
            step.setSourceRefsJson(writeJson(recorded.getSourceRefs() == null ? List.of() : recorded.getSourceRefs())); stepMapper.insert(step);
        }
    }

    private AiWorkflowVersion require(Long id) {
        AiWorkflowVersion value = mapper.selectById(id);
        if (value == null) throw new IllegalArgumentException("工作流版本不存在"); return value;
    }
    private String cleanName(String name, String mode) {
        String value = name == null ? "" : name.trim(); if (value.isBlank()) value = "MES " + mode + " 问答";
        return value.substring(0, Math.min(value.length(), 100));
    }
    private String writeJson(Object value) {
        try { return objectMapper.writeValueAsString(value); } catch (JsonProcessingException e) { throw new IllegalArgumentException("无法序列化工作流数据", e); }
    }
    private AiWorkflowDefinitionVO readDefinition(String json) {
        try { return objectMapper.readValue(json, AiWorkflowDefinitionVO.class); } catch (JsonProcessingException e) { throw new IllegalStateException("工作流定义损坏", e); }
    }
    private AiWorkflowVersionVO toVO(AiWorkflowVersion v) {
        return AiWorkflowVersionVO.builder().workflowVersionId(v.getWorkflowVersionId()).name(v.getName())
                .retrievalMode(v.getRetrievalMode()).version(v.getVersion()).status(v.getStatus())
                .definition(readDefinition(v.getDefinitionJson())).createdAt(v.getCreatedAt()).publishedAt(v.getPublishedAt()).build();
    }
}
