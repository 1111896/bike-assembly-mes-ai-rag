package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.dto.AiQueryDTO;
import com.bikeassembly.entity.*;
import com.bikeassembly.mapper.*;
import com.bikeassembly.vo.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class AiConversationService {
    private final AiConversationMapper conversationMapper;
    private final AiConversationMessageMapper messageMapper;
    private final AiWorkflowRunStepMapper stepMapper;
    private final AiWorkflowService workflowService;
    private final AiQueryService queryService;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager transactionManager;
    private final AiTaskMapper taskMapper;
    private final AiTaskAccessService taskAccess;

    public List<AiConversationVO> list(Long owner) {
        return conversationMapper.selectList(new LambdaQueryWrapper<AiConversation>().eq(AiConversation::getOwnerId, owner)
                .orderByDesc(AiConversation::getUpdatedAt).orderByDesc(AiConversation::getConversationId)).stream()
                .filter(c -> taskVisible(owner, c.getConversationId())).map(this::toVO).toList();
    }
    public AiConversationVO get(Long owner, Long id) {
        AiConversationVO result = toVO(require(owner, id));
        // The ID belongs to this owner-checked conversation, so this safely renders its pinned archived workflow.
        result.setWorkflowDefinition(workflowService.executionDefinition(result.getWorkflowVersionId(), result.getRetrievalMode()));
        result.setMessages(messageMapper.selectList(new LambdaQueryWrapper<AiConversationMessage>()
                .eq(AiConversationMessage::getConversationId, id).eq(AiConversationMessage::getOwnerId, owner)
                .orderByAsc(AiConversationMessage::getMessageId)).stream().map(this::toMessageVO).toList()); return result;
    }
    @Transactional
    public AiConversationVO create(Long owner, String mode) {
        if (owner == null) throw new IllegalArgumentException("请先登录");
        var workflow = workflowService.getPublished(mode);
        AiConversation conversation = new AiConversation();
        conversation.setOwnerId(owner); conversation.setTitle("新建对话"); conversation.setRetrievalMode(workflow.getRetrievalMode());
        conversation.setWorkflowVersionId(workflow.getWorkflowVersionId()); conversation.setCreatedAt(now()); conversation.setUpdatedAt(now());
        conversationMapper.insert(conversation); return toVO(conversation);
    }
    public AiConversation require(Long owner, Long id) {
        AiConversation conversation = conversationMapper.selectById(id);
        if (conversation == null || owner == null || !owner.equals(conversation.getOwnerId())) throw new IllegalArgumentException("对话不存在或无权访问");
        if (!taskVisible(owner, id)) throw new IllegalArgumentException("关联任务权限范围已变化");
        return conversation;
    }
    @Transactional
    public void rename(Long owner, Long id, String title) {
        AiConversation conversation = require(owner, id); String value = title == null ? "" : title.trim();
        if (value.isBlank()) throw new IllegalArgumentException("对话标题不能为空");
        conversation.setTitle(value.substring(0, Math.min(value.length(), 180))); conversation.setUpdatedAt(now()); conversationMapper.updateById(conversation);
    }
    @Transactional
    public void delete(Long owner, Long id) {
        require(owner, id);
        if (linkedTask(id) != null) throw new IllegalArgumentException("任务关联对话需保留，用于追溯结果和审批记录");
        conversationMapper.deleteById(id);
    }

    private AiTask linkedTask(Long id) {
        return taskMapper.selectOne(new LambdaQueryWrapper<AiTask>().eq(AiTask::getConversationId, id));
    }
    private boolean taskVisible(Long owner, Long id) {
        var task = linkedTask(id);
        if (task == null) return true;
        taskAccess.check(owner);
        return Objects.equals(task.getScopeFingerprint(), taskAccess.fingerprint(owner));
    }

    public AiConversationMessageVO ask(Long owner, Long id, AiQueryDTO request) {
        return ask(owner, id, UUID.randomUUID().toString(), request, null, null, null);
    }

    public AiConversationMessageVO ask(Long owner, Long id, String requestKey, AiQueryDTO request,
                                     Consumer<AiWorkflowRunStepVO> onStep, Consumer<String> onDelta, Consumer<AiConversationMessageVO> onAccepted) {
        AiConversation conversation = require(owner, id);
        var linked = linkedTask(id);
        if (linked != null) {
            if (!AiTaskService.terminal(linked.getStatus()) && !linked.getTaskId().equals(requestKey)) throw new IllegalStateException("任务正在执行，请先等待任务结束");
            if (!linked.getContextSnapshot().isBlank() && request.getProvider() != AiQueryDTO.Provider.LOCAL) throw new IllegalArgumentException("私有工作区任务对话仅支持本地模型");
        }
        if (request.getQuestion() == null || request.getQuestion().isBlank() || request.getQuestion().length() > 2000) throw new IllegalArgumentException("问题长度必须为 1–2000 个字符");
        if (requestKey == null || requestKey.isBlank() || requestKey.length() > 128) throw new IllegalArgumentException("请求标识无效");
        request.setConversationId(id); request.setSessionId("conversation-" + id);
        request.setRetrievalMode(AiQueryDTO.RetrievalMode.valueOf(conversation.getRetrievalMode())); request.setWorkflowVersionId(conversation.getWorkflowVersionId());
        AiConversationMessage pending = new TransactionTemplate(transactionManager).execute(status -> begin(owner, id, requestKey, request));
        if (!"RUNNING".equals(pending.getStatus())) return toMessageVO(pending);
        if (onAccepted != null) onAccepted.accept(toMessageVO(pending));
        AiQueryVO execution;
        try { execution = queryService.ask(request, onStep, onDelta); }
        catch (RuntimeException e) {
            execution = AiQueryVO.builder().status("FAILED").available(false).fallback(true)
                    .answer("工作流执行失败，请检查绑定的工作流版本后重试。").sources(List.of()).citations(List.of())
                    .graphNodes(List.of()).graphEdges(List.of()).runSteps(List.of()).build();
        }
        AiQueryVO answer = execution;
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            AiConversation locked = conversationMapper.lockOwned(id, owner);
            if (locked == null) throw new IllegalArgumentException("对话已删除");
            var task = taskMapper.lockByConversation(id, owner);
            if (task != null && task.getTaskId().equals(requestKey) && !"RUNNING".equals(task.getStatus())) {
                pending.setStatus("CANCELLED".equals(task.getStatus()) ? "CANCELLED" : "FAILED");
                pending.setContent("任务已取消或中断，未保存迟到的分析结果。");
                messageMapper.updateById(pending); return;
            }
            pending.setContent(answer.getAnswer() == null ? "未返回回答" : answer.getAnswer());
            pending.setStatus(answer.getStatus()); pending.setSourcesJson(writeJson(answer.getSources()));
            // Relation identifiers and endpoint labels are durable. Retrieved evidence stays in Neo4j.
            List<KnowledgeGraphEdgeVO> refs = answer.getGraphEdges() == null ? List.of() : answer.getGraphEdges().stream().map(edge ->
                    KnowledgeGraphEdgeVO.builder().relationId(edge.getRelationId()).source(edge.getSource()).target(edge.getTarget())
                            .sourceName(edge.getSourceName()).targetName(edge.getTargetName()).type(edge.getType())
                            .documentSource(edge.getDocumentSource()).reviewStatus(edge.getReviewStatus()).scope(edge.getScope()).build()).toList();
            pending.setGraphJson(writeJson(new GraphSnapshot(answer.getGraphNodes(), refs))); messageMapper.updateById(pending);
            workflowService.recordExecution(owner, id, pending.getMessageId(), conversation.getWorkflowVersionId(), answer);
            locked.setUpdatedAt(now()); conversationMapper.updateById(locked);
        });
        AiConversationMessageVO result = toMessageVO(pending);
        if ("CANCELLED".equals(pending.getStatus())) return result;
        result.setGraphEdges(answer.getGraphEdges()); return result;
    }

    private AiConversationMessage begin(Long owner, Long id, String key, AiQueryDTO request) {
        AiConversation conversation = conversationMapper.lockOwned(id, owner);
        if (conversation == null) throw new IllegalArgumentException("对话不存在或无权访问");
        String hash = fingerprint(request);
        AiConversationMessage previous = messageMapper.selectOne(new LambdaQueryWrapper<AiConversationMessage>()
                .eq(AiConversationMessage::getConversationId, id).eq(AiConversationMessage::getOwnerId, owner)
                .eq(AiConversationMessage::getRequestKey, key).eq(AiConversationMessage::getRole, "ASSISTANT"));
        if (previous != null) {
            if (!hash.equals(previous.getRequestHash())) throw new IllegalArgumentException("请求标识已用于不同的问题或模型设置");
            if ("RUNNING".equals(previous.getStatus())) throw new IllegalStateException("该请求仍在处理中，请稍后刷新历史");
            return previous;
        }
        for (AiConversationMessage running : messageMapper.selectList(new LambdaQueryWrapper<AiConversationMessage>()
                .eq(AiConversationMessage::getConversationId, id).eq(AiConversationMessage::getStatus, "RUNNING"))) {
            if (running.getCreatedAt().isAfter(now().minusMinutes(10))) throw new IllegalStateException("当前对话已有问题正在处理中");
            running.setStatus("FAILED"); running.setContent("上次请求执行中断，请重新提问。"); messageMapper.updateById(running);
        }
        AiConversationMessage question = message(conversation, "USER", request.getQuestion(), "COMPLETED"); messageMapper.insert(question);
        AiConversationMessage pending = message(conversation, "ASSISTANT", "", "RUNNING");
        pending.setReplyToMessageId(question.getMessageId()); pending.setRequestKey(key); pending.setRequestHash(hash); messageMapper.insert(pending);
        if ("新建对话".equals(conversation.getTitle())) conversation.setTitle(request.getQuestion().substring(0, Math.min(48, request.getQuestion().length())));
        conversation.setUpdatedAt(now()); conversationMapper.updateById(conversation); return pending;
    }
    private AiConversationMessage message(AiConversation conversation, String role, String content, String status) {
        AiConversationMessage message = new AiConversationMessage(); message.setConversationId(conversation.getConversationId());
        message.setOwnerId(conversation.getOwnerId()); message.setRole(role); message.setContent(content);
        message.setRetrievalMode(conversation.getRetrievalMode()); message.setWorkflowVersionId(conversation.getWorkflowVersionId());
        message.setStatus(status); message.setCreatedAt(now()); return message;
    }
    private AiConversationVO toVO(AiConversation conversation) {
        return AiConversationVO.builder().conversationId(conversation.getConversationId()).title(conversation.getTitle())
                .retrievalMode(conversation.getRetrievalMode()).workflowVersionId(conversation.getWorkflowVersionId())
                .workflowVersion(workflowService.get(conversation.getWorkflowVersionId()).getVersion())
                .createdAt(conversation.getCreatedAt()).updatedAt(conversation.getUpdatedAt()).build();
    }
    private AiConversationMessageVO toMessageVO(AiConversationMessage message) {
        GraphSnapshot graph = readJson(message.getGraphJson(), GraphSnapshot.class, new GraphSnapshot(List.of(), List.of()));
        List<AiWorkflowRunStepVO> steps = stepMapper.selectList(new LambdaQueryWrapper<AiWorkflowRunStep>()
                        .eq(AiWorkflowRunStep::getMessageId, message.getMessageId()).eq(AiWorkflowRunStep::getOwnerId, message.getOwnerId()).orderByAsc(AiWorkflowRunStep::getRunStepId))
                .stream().map(step -> AiWorkflowRunStepVO.builder().nodeId(step.getNodeId()).stepCode(step.getStepCode()).stepName(step.getStepName())
                        .status(step.getStatus()).resultCount(step.getResultCount()).detail(step.getDetail()).durationMs(step.getDurationMs())
                        .startedAt(step.getStartedAt()).finishedAt(step.getFinishedAt())
                        .sourceRefs(readJson(step.getSourceRefsJson(), new TypeReference<List<String>>() {}, List.of())).build()).toList();
        return AiConversationMessageVO.builder().messageId(message.getMessageId()).role(message.getRole()).content(message.getContent())
                .retrievalMode(message.getRetrievalMode()).workflowVersionId(message.getWorkflowVersionId()).status(message.getStatus())
                .sources(readJson(message.getSourcesJson(), new TypeReference<List<String>>() {}, List.of())).graphNodes(graph.nodes())
                .graphEdges(graph.edges()).runSteps(steps).createdAt(message.getCreatedAt()).build();
    }
    private String fingerprint(AiQueryDTO request) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                writeJson(List.of(request.getQuestion(), request.getProvider() == null ? "CLOUD" : request.getProvider().name(),
                        request.getDays() == null ? 7 : request.getDays(), request.getMaxTokens() == null ? 1200 : request.getMaxTokens()))
                        .getBytes(StandardCharsets.UTF_8))); } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private String writeJson(Object value) {
        try { return objectMapper.writeValueAsString(value); } catch (Exception e) { throw new IllegalStateException("会话数据保存失败", e); }
    }
    private <T> T readJson(String value, Class<T> type, T fallback) {
        try { return value == null ? fallback : objectMapper.readValue(value, type); } catch (Exception e) { return fallback; }
    }
    private <T> T readJson(String value, TypeReference<T> type, T fallback) {
        try { return value == null ? fallback : objectMapper.readValue(value, type); } catch (Exception e) { return fallback; }
    }
    private LocalDateTime now() { return LocalDateTime.now(ZoneId.of("Asia/Shanghai")); }
    private record GraphSnapshot(List<KnowledgeGraphNodeVO> nodes, List<KnowledgeGraphEdgeVO> edges) {}
}
