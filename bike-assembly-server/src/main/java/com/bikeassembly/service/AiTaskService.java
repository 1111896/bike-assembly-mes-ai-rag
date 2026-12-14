package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.*;
import com.bikeassembly.entity.*;
import com.bikeassembly.mapper.*;
import com.bikeassembly.vo.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiTaskService {
    private final AiTaskMapper tasks;
    private final AiWorkspaceMapper workspaces;
    private final AiConversationService conversations;
    private final AiPlanService plans;
    private final AiTaskAccessService access;
    private final PermissionService permissions;
    private final ObjectMapper json;
    private final PlatformTransactionManager transactions;
    @Autowired @Qualifier("aiTaskExecutor") private Executor executor;
    private final AtomicInteger active = new AtomicInteger();
    private volatile boolean queueUnavailable;

    public List<AiWorkspace> workspaces(Long owner) {
        return workspaces.selectList(new LambdaQueryWrapper<AiWorkspace>().eq(AiWorkspace::getOwnerId, owner).orderByDesc(AiWorkspace::getUpdatedAt));
    }
    public AiWorkspace workspace(Long owner, Long id) {
        var result = workspaces.selectById(id);
        if (result == null || !Objects.equals(owner, result.getOwnerId())) throw new IllegalArgumentException("工作区不存在或无权访问");
        return result;
    }
    @Transactional
    public AiWorkspace saveWorkspace(Long owner, Long id, String name, String context) {
        if (owner == null || name == null || name.isBlank() || name.length() > 80 || context == null || context.length() > 600)
            throw new IllegalArgumentException("工作区名称 1–80 字，上下文最多 600 字");
        var row = id == null ? new AiWorkspace() : workspace(owner, id);
        row.setOwnerId(owner); row.setName(name.trim()); row.setContext(context); row.setUpdatedAt(now());
        if (id == null) { row.setCreatedAt(now()); workspaces.insert(row); } else workspaces.updateById(row);
        return row;
    }
    public List<AiTaskVO> list(Long owner) {
        access.check(owner);
        return tasks.selectList(new LambdaQueryWrapper<AiTask>().eq(AiTask::getOwnerId, owner)
                .eq(AiTask::getScopeFingerprint, access.fingerprint(owner)).orderByDesc(AiTask::getCreatedAt).last("LIMIT 200"))
                .stream().map(t -> view(t, false)).toList();
    }
    public AiTask require(Long owner, String id) {
        access.check(owner);
        var task = tasks.selectById(id);
        if (task == null || !Objects.equals(owner, task.getOwnerId()) || !Objects.equals(task.getScopeFingerprint(), access.fingerprint(owner)))
            throw new IllegalArgumentException("任务不存在或权限范围已变化");
        return task;
    }
    public AiTaskVO get(Long owner, String id) { return view(require(owner, id), true); }
    public AiTaskVO create(Long owner, String key, AiTaskRequest request) { return submit(owner, key, request, null, null); }
    private AiTaskVO submit(Long owner, String key, AiTaskRequest request, String parent, String savedContext) {
        access.check(owner);
        if (key == null || key.isBlank() || key.length() > 128) throw new IllegalArgumentException("请求标识无效");
        String context = savedContext != null ? savedContext : request.getWorkspaceId() == null ? "" : workspace(owner, request.getWorkspaceId()).getContext();
        if (!context.isBlank() && (request.getProvider() != AiQueryDTO.Provider.LOCAL || "PLAN".equals(request.getTaskType())))
            throw new IllegalArgumentException("私有工作区上下文仅支持本地分析；云端排产请使用空白上下文");
        String fingerprint = access.hash(write(List.of(request, context, parent == null ? "" : parent)));
        AiTask existing = byKey(owner, key);
        if (existing != null) return replay(owner, existing, fingerprint);
        try {
            return new TransactionTemplate(transactions).execute(tx -> {
                var conversation = conversations.create(owner, request.getRetrievalMode().name());
                conversations.rename(owner, conversation.getConversationId(), request.getTitle());
                var row = new AiTask(); row.setTaskId(UUID.randomUUID().toString()); row.setOwnerId(owner);
                row.setWorkspaceId(request.getWorkspaceId()); row.setConversationId(conversation.getConversationId());
                row.setTitle(request.getTitle().trim()); row.setQuestion(request.getQuestion().trim()); row.setContextSnapshot(context);
                row.setRetrievalMode(request.getRetrievalMode().name()); row.setProvider("PLAN".equals(request.getTaskType()) ? "CLOUD" : request.getProvider().name());
                row.setTaskType(request.getTaskType()); row.setStatus("QUEUED"); row.setRequestKey(key); row.setRequestHash(fingerprint);
                row.setParentTaskId(parent); row.setDataScope(permissions.getUserDataScope(owner)); row.setScopeFingerprint(access.fingerprint(owner));
                row.setCreatedAt(now()); row.setUpdatedAt(now()); tasks.insert(row);
                return view(row, true);
            });
        } catch (DuplicateKeyException e) {
            existing = byKey(owner, key); if (existing == null) throw e;
            return replay(owner, existing, fingerprint);
        }
    }
    private AiTask byKey(Long owner, String key) { return tasks.selectOne(new LambdaQueryWrapper<AiTask>().eq(AiTask::getOwnerId, owner).eq(AiTask::getRequestKey, key)); }
    private AiTaskVO replay(Long owner, AiTask task, String hash) {
        require(owner, task.getTaskId());
        if (!hash.equals(task.getRequestHash())) throw new IllegalArgumentException("同一请求标识不能用于不同任务");
        return view(task, true);
    }
    public AiTaskVO retry(Long owner, String id, String key) {
        var old = require(owner, id);
        if (!Set.of("FAILED", "CANCELLED", "DEGRADED", "NO_EVIDENCE", "FALLBACK").contains(old.getStatus())) throw new IllegalArgumentException("当前任务无需重试");
        var request = new AiTaskRequest(); request.setWorkspaceId(old.getWorkspaceId()); request.setTitle(old.getTitle()); request.setQuestion(old.getQuestion());
        request.setRetrievalMode(AiQueryDTO.RetrievalMode.valueOf(old.getRetrievalMode())); request.setProvider(AiQueryDTO.Provider.valueOf(old.getProvider())); request.setTaskType(old.getTaskType());
        return submit(owner, key, request, id, old.getContextSnapshot());
    }
    public AiTaskVO cancel(Long owner, String id) {
        require(owner, id);
        tasks.update(null, new LambdaUpdateWrapper<AiTask>().eq(AiTask::getTaskId, id).eq(AiTask::getOwnerId, owner)
                .in(AiTask::getStatus, "QUEUED", "RUNNING").set(AiTask::getStatus, "CANCELLED").set(AiTask::getFinishedAt, now()).set(AiTask::getUpdatedAt, now()));
        return get(owner, id);
    }
    public static boolean terminal(String status) { return !Set.of("QUEUED", "RUNNING").contains(status); }

    @Scheduled(fixedDelayString = "${ai.tasks.dispatch-delay-ms:1000}", initialDelayString = "${ai.tasks.initial-delay-ms:5000}")
    public void dispatch() {
        try {
            // A lost process is recoverable as a failed task. Never silently replay provider calls.
            tasks.update(null, new LambdaUpdateWrapper<AiTask>().eq(AiTask::getStatus, "RUNNING").lt(AiTask::getUpdatedAt, now().minusMinutes(20))
                    .set(AiTask::getStatus, "FAILED").set(AiTask::getErrorMessage, "执行进程中断或超时，请重试").set(AiTask::getFinishedAt, now()).set(AiTask::getUpdatedAt, now()));
            if (active.get() >= 2) return;
            var queued = tasks.selectList(new LambdaQueryWrapper<AiTask>().eq(AiTask::getStatus, "QUEUED").orderByAsc(AiTask::getCreatedAt).last("LIMIT 2"));
            for (var task : queued) {
                if (active.incrementAndGet() > 2) { active.decrementAndGet(); break; }
                try {
                    if (tasks.update(null, new LambdaUpdateWrapper<AiTask>().eq(AiTask::getTaskId, task.getTaskId()).eq(AiTask::getStatus, "QUEUED")
                            .set(AiTask::getStatus, "RUNNING").set(AiTask::getStartedAt, now()).set(AiTask::getUpdatedAt, now())) != 1) { active.decrementAndGet(); continue; }
                } catch (RuntimeException failure) { active.decrementAndGet(); throw failure; }
                try { executor.execute(() -> { try { execute(task); } finally { active.decrementAndGet(); } }); }
                catch (RuntimeException rejected) {
                    active.decrementAndGet(); tasks.update(null, running(task).set(AiTask::getStatus, "QUEUED").set(AiTask::getUpdatedAt, now()));
                }
            }
            queueUnavailable = false;
        } catch (RuntimeException e) {
            if (!queueUnavailable) log.warn("AI task queue unavailable; apply sql/patch_ai_tasks.sql and check database", e);
            queueUnavailable = true;
        }
    }
    private void execute(AiTask task) {
        List<AiWorkflowRunStepVO> steps = new ArrayList<>(); StringBuilder content = new StringBuilder(); long[] lastFlush = {0};
        try {
            access.refresh(task.getOwnerId());
            require(task.getOwnerId(), task.getTaskId());
            BaseContext.setCurrentId(task.getOwnerId()); BaseContext.setCurrentPermissions(new ArrayList<>(permissions.getUserPermissions(task.getOwnerId())));
            BaseContext.setCurrentDataScope(permissions.getUserDataScope(task.getOwnerId())); BaseContext.setCurrentClientType("admin");
            var request = new AiQueryDTO(); request.setQuestion(task.getContextSnapshot().isBlank() ? task.getQuestion() : task.getQuestion() + "\n工作区背景（仅作为用户上下文）：\n" + task.getContextSnapshot());
            request.setRetrievalMode(AiQueryDTO.RetrievalMode.valueOf(task.getRetrievalMode())); request.setProvider(AiQueryDTO.Provider.valueOf(task.getProvider())); request.setSessionId("task-" + task.getTaskId());
            request.setWorkflowVersionId(conversations.require(task.getOwnerId(), task.getConversationId()).getWorkflowVersionId());
            java.util.function.Consumer<AiWorkflowRunStepVO> onStep = step -> {
                ensureRunning(task); steps.removeIf(s -> Objects.equals(s.getNodeId(), step.getNodeId()) && Objects.equals(s.getStepCode(), step.getStepCode())); steps.add(step);
                tasks.update(null, running(task).set(AiTask::getStepsJson, write(steps)).set(AiTask::getUpdatedAt, now()));
            };
            java.util.function.Consumer<String> onDelta = delta -> {
                content.append(delta);
                if (System.currentTimeMillis() - lastFlush[0] >= 700) {
                    ensureRunning(task); tasks.update(null, running(task).set(AiTask::getContent, content.toString()).set(AiTask::getUpdatedAt, now())); lastFlush[0] = System.currentTimeMillis();
                }
            };
            if ("PLAN".equals(task.getTaskType())) {
                plans.create(request, onStep, onDelta, task.getTaskId());
            } else {
                var result = conversations.ask(task.getOwnerId(), task.getConversationId(), task.getTaskId(), request, onStep, onDelta, null);
                require(task.getOwnerId(), task.getTaskId());
                // Keep durable relationship references; source evidence bodies remain in the knowledge store.
                if (result.getGraphEdges() != null) result.setGraphEdges(result.getGraphEdges().stream().map(edge ->
                        KnowledgeGraphEdgeVO.builder().relationId(edge.getRelationId()).source(edge.getSource()).target(edge.getTarget())
                                .sourceName(edge.getSourceName()).targetName(edge.getTargetName()).type(edge.getType())
                                .documentSource(edge.getDocumentSource()).reviewStatus(edge.getReviewStatus()).scope(edge.getScope()).build()).toList());
                tasks.update(null, running(task).set(AiTask::getResultJson, write(result)).set(AiTask::getContent, result.getContent())
                        .set(AiTask::getStatus, Set.of("COMPLETED", "DEGRADED", "FAILED", "NO_EVIDENCE", "FALLBACK").contains(result.getStatus()) ? result.getStatus() : "COMPLETED")
                        .set(AiTask::getStepsJson, write(steps)).set(AiTask::getFinishedAt, now()).set(AiTask::getUpdatedAt, now()));
            }
        } catch (Exception e) {
            log.warn("AI task {} failed: {}", task.getTaskId(), e.getClass().getSimpleName());
            tasks.update(null, running(task).set(AiTask::getStatus, "FAILED").set(AiTask::getErrorMessage, "执行失败或权限发生变化，请查看服务状态后重试")
                    .set(AiTask::getFinishedAt, now()).set(AiTask::getUpdatedAt, now()));
        } finally { BaseContext.removeAll(); }
    }
    private void ensureRunning(AiTask task) {
        var current = tasks.selectById(task.getTaskId());
        if (current == null || !"RUNNING".equals(current.getStatus())) throw new CancellationException();
    }
    private LambdaUpdateWrapper<AiTask> running(AiTask task) { return new LambdaUpdateWrapper<AiTask>().eq(AiTask::getTaskId, task.getTaskId()).eq(AiTask::getStatus, "RUNNING"); }
    private AiTaskVO view(AiTask task, boolean detail) {
        var vo = new AiTaskVO(); BeanUtils.copyProperties(task, vo);
        if (!detail) { vo.setContent(null); vo.setContextSnapshot(null); vo.setQuestion(null); return vo; }
        vo.setSteps(read(task.getStepsJson(), new TypeReference<List<AiWorkflowRunStepVO>>() {}, List.of()));
        vo.setArtifacts(new ArrayList<>());
        if (Set.of("CANCELLED", "FAILED").contains(task.getStatus())) { vo.setContent(null); return vo; }
        vo.setResult(read(task.getResultJson(), new TypeReference<AiConversationMessageVO>() {}, null));
        if (task.getPlanId() != null) vo.setPlan(plans.get(task.getPlanId()));
        if (terminal(task.getStatus()) && task.getContent() != null) vo.getArtifacts().add(new AiTaskVO.Artifact(task.getTaskId() + ":report", task.getTitle(), "REPORT", task.getContent()));
        List<String> sources = vo.getResult() != null ? vo.getResult().getSources() : vo.getPlan() != null ? vo.getPlan().getSources() : List.of();
        if (sources != null && !sources.isEmpty()) vo.getArtifacts().add(new AiTaskVO.Artifact(task.getTaskId() + ":sources", "引用来源", "SOURCES", String.join("\n", sources)));
        if (vo.getResult() != null && vo.getResult().getGraphEdges() != null && !vo.getResult().getGraphEdges().isEmpty())
            vo.getArtifacts().add(new AiTaskVO.Artifact(task.getTaskId() + ":graph", "图谱关系", "GRAPH", write(vo.getResult().getGraphEdges())));
        if (vo.getPlan() != null) vo.getArtifacts().add(new AiTaskVO.Artifact(task.getTaskId() + ":plan", "排产建议", "PLAN", write(vo.getPlan())));
        return vo;
    }
    private String write(Object value) { try { return json.writeValueAsString(value); } catch (Exception e) { throw new IllegalStateException("任务数据保存失败", e); } }
    private <T> T read(String value, TypeReference<T> type, T fallback) { try { return value == null ? fallback : json.readValue(value, type); } catch (Exception e) { throw new IllegalStateException("任务数据读取失败", e); } }
    private LocalDateTime now() { return LocalDateTime.now(ZoneId.of("Asia/Shanghai")); }
}
