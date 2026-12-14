package com.bikeassembly.service;

import com.bikeassembly.entity.AiKnowledgeIndexTask;
import com.bikeassembly.entity.AiKnowledgeDocument;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.mapper.AiKnowledgeIndexTaskMapper;
import com.bikeassembly.utils.RedisService;
import com.bikeassembly.vo.AiKnowledgeTaskVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import com.bikeassembly.mapper.AiKnowledgeDocumentMapper;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class AiKnowledgeTaskService {
    private static final String LOCK_KEY = "ai:knowledge:index:lock";
    private static final String REINDEX = "REINDEX";
    private static final String PUBLIC = "PUBLIC";
    private static final String PRIVATE = "PRIVATE";

    private final AiDocumentIndexService indexService;
    private final AiKnowledgeIndexTaskMapper taskMapper;
    private final RedisService redisService;
    private final ObjectMapper objectMapper;
    private final Executor executor;
    private final AtomicBoolean localRunning = new AtomicBoolean();
    @Autowired(required = false)
    private AiKnowledgeDocumentMapper documentMapper;
    @Value("${spring.ai.openai.embedding.options.model:bge-m3}")
    private String embeddingModel;
    @Value("${ai.pgvector.dimensions:1024}")
    private int embeddingDimensions;

    public AiKnowledgeTaskService(AiDocumentIndexService indexService,
                                  AiKnowledgeIndexTaskMapper taskMapper,
                                  RedisService redisService,
                                  ObjectMapper objectMapper,
                                  @Qualifier("aiKnowledgeExecutor") Executor executor) {
        this.indexService = indexService;
        this.taskMapper = taskMapper;
        this.redisService = redisService;
        this.objectMapper = objectMapper;
        this.executor = executor;
    }

    public AiKnowledgeTaskVO submit(int maxChars, int overlapChars) {
        return submit(maxChars, overlapChars, null);
    }

    private AiKnowledgeTaskVO submit(int maxChars, int overlapChars, String retryOf) {
        boolean redisAvailable = redisService.isAvailable();
        boolean locked = redisService.setIfAbsent(LOCK_KEY, UUID.randomUUID().toString(), Duration.ofMinutes(30));
        if (redisAvailable && !locked) {
            throw new IllegalStateException("知识库索引任务正在执行");
        }
        if (!redisAvailable && !localRunning.compareAndSet(false, true)) {
            throw new IllegalStateException("知识库索引任务正在执行");
        }
        String taskId = UUID.randomUUID().toString();
        AiKnowledgeIndexTask task = new AiKnowledgeIndexTask();
        task.setTaskId(taskId);
        task.setStatus("QUEUED");
        task.setOperation(REINDEX);
        task.setScope(PUBLIC);
        task.setEmbeddingModel(activeEmbeddingModel());
        task.setRetryOf(retryOf);
        task.setMaxChars(maxChars);
        task.setOverlapChars(overlapChars);
        task.setScannedFiles(0);
        task.setFilesChanged(0);
        task.setFilesSkipped(0);
        task.setFilesDeleted(0);
        task.setChunksIndexed(0);
        task.setChunksTotal(0);
        task.setFailuresJson("[]");
        task.setCreatedAt(LocalDateTime.now());
        try {
            taskMapper.insert(task);
        } catch (RuntimeException e) {
            release(redisAvailable && locked);
            throw e;
        }
        try {
            executor.execute(() -> run(taskId, maxChars, overlapChars, redisAvailable && locked));
        } catch (RuntimeException e) {
            task.setStatus("FAILED");
            task.setMessage("任务提交失败");
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            release(redisAvailable && locked);
            throw e;
        }
        return toVO(task);
    }

    public AiKnowledgeTaskVO get(String taskId, Long userId) {
        AiKnowledgeIndexTask task = taskMapper.selectById(taskId);
        return isVisible(task, userId) ? toVO(task) : null;
    }

    public AiKnowledgeTaskVO findByIdempotencyKey(String key, Long userId) {
        if (key == null || key.isBlank()) return null;
        LambdaQueryWrapper<AiKnowledgeIndexTask> query = new LambdaQueryWrapper<AiKnowledgeIndexTask>()
                .eq(AiKnowledgeIndexTask::getIdempotencyKey, key);
        if (userId == null) query.isNull(AiKnowledgeIndexTask::getOwnerId);
        else query.eq(AiKnowledgeIndexTask::getOwnerId, userId);
        AiKnowledgeIndexTask task = taskMapper.selectOne(query.orderByDesc(AiKnowledgeIndexTask::getCreatedAt).last("LIMIT 1"));
        return task == null ? null : toVO(task);
    }

    public AiKnowledgeTaskVO latest() {
        AiKnowledgeIndexTask task = taskMapper.selectOne(new LambdaQueryWrapper<AiKnowledgeIndexTask>()
                .eq(AiKnowledgeIndexTask::getOperation, REINDEX)
                .eq(AiKnowledgeIndexTask::getScope, PUBLIC)
                .orderByDesc(AiKnowledgeIndexTask::getCreatedAt)
                .last("LIMIT 1"));
        return task == null ? null : toVO(task);
    }

    public AiKnowledgeTaskVO retry(String taskId) {
        AiKnowledgeIndexTask previous = taskMapper.selectById(taskId);
        if (!isVisible(previous, null) || !REINDEX.equals(previous.getOperation())) {
            throw new IllegalArgumentException("全库索引任务不存在");
        }
        if (!"FAILED".equals(previous.getStatus())) throw new IllegalStateException("只能重试失败的全库索引任务");
        int maxChars = previous.getMaxChars() == null ? 1200 : previous.getMaxChars();
        int overlapChars = previous.getOverlapChars() == null ? 160 : previous.getOverlapChars();
        return submit(maxChars, overlapChars, taskId);
    }

    public void recordDocumentOperation(String operation, AiKnowledgeDocument document,
                                        boolean success, String error, int chunks) {
        AiKnowledgeIndexTask task = new AiKnowledgeIndexTask();
        task.setTaskId(UUID.randomUUID().toString());
        task.setStatus(success ? "COMPLETED" : "FAILED");
        task.setOperation(operation);
        task.setDocumentId(document.getDocumentId());
        task.setScope(document.getScope());
        task.setOwnerId(document.getOwnerId());
        task.setSource(document.getSource());
        task.setDocumentVersion(document.getContentHash());
        task.setEmbeddingModel("DELETE".equals(operation) ? document.getEmbeddingModel() : activeEmbeddingModel());
        task.setMaxChars(1200);
        task.setOverlapChars(160);
        task.setScannedFiles(1);
        task.setFilesChanged(success && !"DELETE".equals(operation) ? 1 : 0);
        task.setFilesSkipped(0);
        task.setFilesDeleted("DELETE".equals(operation) && success ? 1 : 0);
        task.setChunksIndexed(Math.max(0, chunks));
        task.setChunksTotal(Math.max(0, chunks));
        task.setFailuresJson(success ? "[]" : "[\"" + escape(error) + "\"]");
        task.setMessage(success ? "文档索引操作已完成" : "文档索引失败");
        LocalDateTime now = LocalDateTime.now();
        task.setCreatedAt(now);
        task.setStartedAt(now);
        task.setFinishedAt(now);
        taskMapper.insert(task);
    }

    public AiKnowledgeTaskVO submitDocumentOperation(String operation, AiKnowledgeDocument candidate,
                                                     Long previousDocumentId, String idempotencyKey,
                                                     Consumer<Boolean> completion) {
        if (documentMapper != null && idempotencyKey != null && !idempotencyKey.isBlank()) {
            AiKnowledgeIndexTask existing = taskMapper.selectOne(new LambdaQueryWrapper<AiKnowledgeIndexTask>()
                    .eq(AiKnowledgeIndexTask::getIdempotencyKey, idempotencyKey)
                    .eq(AiKnowledgeIndexTask::getOwnerId, candidate.getOwnerId())
                    .last("LIMIT 1"));
            if (existing != null) return toVO(existing);
        }
        AiKnowledgeIndexTask task = new AiKnowledgeIndexTask();
        task.setTaskId(UUID.randomUUID().toString());
        task.setStatus("QUEUED");
        task.setOperation(operation);
        task.setDocumentId(candidate.getDocumentId());
        task.setPreviousDocumentId(previousDocumentId);
        task.setScope(candidate.getScope());
        task.setOwnerId(candidate.getOwnerId());
        task.setSource(candidate.getSource());
        task.setIdempotencyKey(idempotencyKey);
        task.setEmbeddingModel(activeEmbeddingModel());
        task.setMaxChars(1200);
        task.setOverlapChars(160);
        task.setScannedFiles(1);
        task.setFilesChanged(0);
        task.setFilesSkipped(0);
        task.setFilesDeleted(0);
        task.setChunksIndexed(0);
        task.setChunksTotal(0);
        task.setFailuresJson("[]");
        task.setMessage("文档已排队，等待索引");
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);
        candidate.setActiveTaskId(task.getTaskId());
        candidate.setIndexStatus("PENDING");
        documentMapper.updateById(candidate);
        try {
            executor.execute(() -> runDocument(task.getTaskId(), candidate.getDocumentId(), completion));
        } catch (RuntimeException e) {
            candidate.setActiveTaskId(null);
            candidate.setIndexStatus("FAILED");
            candidate.setErrorMessage("索引任务提交失败");
            documentMapper.updateById(candidate);
            task.setStatus("FAILED");
            task.setFailuresJson("[\"索引任务提交失败\"]");
            task.setMessage("索引任务提交失败");
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
        }
        return toVO(task);
    }

    private void runDocument(String taskId, Long documentId, Consumer<Boolean> completion) {
        AiKnowledgeIndexTask task = taskMapper.selectById(taskId);
        if (task == null) return;
        task.setStatus("RUNNING");
        task.setStartedAt(LocalDateTime.now());
        task.setMessage("正在解析、向量化并抽取图谱");
        taskMapper.updateById(task);
        boolean success = false;
        String error = null;
        int chunks = 0;
        try {
            AiKnowledgeDocument document = documentMapper.selectById(documentId);
            if (document == null || !taskId.equals(document.getActiveTaskId())) {
                throw new IllegalStateException("文档任务已被更新或取消");
            }
            var result = indexService.indexStoredDocument(document);
            if (!result.indexed()) throw new IllegalStateException(result.error());
            chunks = result.chunks();
            success = true;
        } catch (Exception e) {
            error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
        try {
            completion.accept(success);
        } catch (Exception e) {
            success = false;
            error = "完成文档切换失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        task.setStatus(success ? "INDEXED" : "FAILED");
        task.setChunksIndexed(chunks);
        task.setChunksTotal(chunks);
        task.setFilesChanged(success ? 1 : 0);
        task.setFailuresJson(success ? "[]" : "[\"" + escape(error) + "\"]");
        task.setMessage(success ? "文档索引完成" : "文档索引失败：" + error);
        task.setFinishedAt(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    private void run(String taskId, int maxChars, int overlapChars, boolean locked) {
        AiKnowledgeIndexTask task = taskMapper.selectById(taskId);
        if (task == null) {
            release(locked);
            return;
        }
        task.setStatus("RUNNING");
        task.setStartedAt(LocalDateTime.now());
        taskMapper.updateById(task);
        try {
            AiDocumentIndexService.IndexResult result = indexService.indexKnowledge(maxChars, overlapChars);
            task.setStatus(result.failures().isEmpty() ? "COMPLETED" : "FAILED");
            task.setScannedFiles(result.scannedFiles());
            task.setFilesChanged(result.filesChanged());
            task.setFilesSkipped(result.filesSkipped());
            task.setFilesDeleted(result.filesDeleted());
            task.setChunksIndexed(result.chunksIndexed());
            task.setChunksTotal(result.chunksTotal());
            task.setFailuresJson(objectMapper.writeValueAsString(result.failures()));
            task.setMessage(result.message());
        } catch (Exception e) {
            task.setStatus("FAILED");
            task.setFailuresJson("[\"" + escape(e.getMessage()) + "\"]");
            task.setMessage("索引任务失败");
        } finally {
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            release(locked);
        }
    }

    private void release(boolean redisLocked) {
        if (redisLocked) redisService.delete(LOCK_KEY);
        localRunning.set(false);
    }

    private AiKnowledgeTaskVO toVO(AiKnowledgeIndexTask task) {
        List<String> failures;
        try {
            failures = objectMapper.readValue(task.getFailuresJson() == null ? "[]" : task.getFailuresJson(),
                    new TypeReference<>() {});
        } catch (Exception e) {
            failures = List.of(task.getFailuresJson());
        }
        return AiKnowledgeTaskVO.builder()
                .taskId(task.getTaskId())
                .status(task.getStatus())
                .operation(task.getOperation())
                .documentId(task.getDocumentId())
                .previousDocumentId(task.getPreviousDocumentId())
                .scope(task.getScope())
                .source(task.getSource())
                .documentVersion(task.getDocumentVersion())
                .embeddingModel(task.getEmbeddingModel())
                .retryOf(task.getRetryOf())
                .idempotencyKey(task.getIdempotencyKey())
                .scannedFiles(value(task.getScannedFiles()))
                .filesChanged(value(task.getFilesChanged()))
                .filesSkipped(value(task.getFilesSkipped()))
                .filesDeleted(value(task.getFilesDeleted()))
                .chunksIndexed(value(task.getChunksIndexed()))
                .chunksTotal(value(task.getChunksTotal()))
                .failures(failures)
                .message(task.getMessage())
                .createdAt(task.getCreatedAt())
                .startedAt(task.getStartedAt())
                .finishedAt(task.getFinishedAt())
                .build();
    }

    private boolean isVisible(AiKnowledgeIndexTask task, Long userId) {
        return task != null && task.getOperation() != null && (PUBLIC.equals(task.getScope())
                || (PRIVATE.equals(task.getScope()) && userId != null && userId.equals(task.getOwnerId())));
    }

    private String activeEmbeddingModel() {
        return embeddingModel + ":" + embeddingDimensions;
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private String escape(String value) {
        if (value == null) return "unknown";
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
