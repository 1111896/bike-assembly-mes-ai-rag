package com.bikeassembly.service;

import com.bikeassembly.entity.FaceVectorSyncTask;
import com.bikeassembly.entity.UserFaceTemplate;
import com.bikeassembly.mapper.FaceVectorSyncTaskMapper;
import com.bikeassembly.mapper.UserFaceTemplateMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.Objects;

@Service
@ConditionalOnProperty(prefix = "ai.face", name = "vector-enabled", havingValue = "true")
@Slf4j
public class FaceVectorSyncService {
    private final UserFaceTemplateMapper templates;
    private final FaceVectorSyncTaskMapper tasks;
    private final FaceVectorRepository vectors;
    private final FaceTemplateCrypto crypto;
    private final TransactionTemplate transaction;
    private final FaceEventService events;

    public FaceVectorSyncService(UserFaceTemplateMapper templates, FaceVectorSyncTaskMapper tasks,
                                 FaceVectorRepository vectors, FaceTemplateCrypto crypto,
                                 PlatformTransactionManager manager, FaceEventService events) {
        this.templates = templates; this.tasks = tasks; this.vectors = vectors; this.crypto = crypto;
        this.transaction = new TransactionTemplate(manager);
        this.events = events;
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(prefix = "ai.face", name = "vector-enabled", havingValue = "true")
    static class Scheduling { }

    @Scheduled(fixedDelayString = "${ai.face.sync-delay-ms:3000}", initialDelayString = "${ai.face.sync-delay-ms:3000}")
    public void synchronize() {
        try {
            for (FaceVectorSyncTask task : tasks.dueTasks()) synchronizeUser(task.getUserId());
        } catch (Exception ignored) {
            // Never log driver exceptions: their SQL/bindings may contain biometric vectors.
            log.warn("人脸向量同步暂不可用，请检查数据库和人脸迁移状态");
        }
    }

    public void synchronizeUser(Long userId) {
        transaction.executeWithoutResult(status -> {
            // Both mutations and workers lock template first, then task. This serializes per user
            // across application instances and prevents an older job overwriting a newer vector.
            UserFaceTemplate row = templates.lockByUserId(userId);
            FaceVectorSyncTask task = tasks.lockByUserId(userId);
            if (task == null) return;
            if (row != null && !Objects.equals(row.getTemplateVersion(), task.getTemplateVersion())) {
                tasks.reconcile(userId, row.getTemplateVersion(), row.isRevoked() ? "DELETE" : "UPSERT");
                return;
            }
            boolean deleting = row == null || row.isRevoked() || "DELETE".equals(task.getOperation());
            try {
                if (deleting) vectors.delete(userId);
                else vectors.upsert(userId, row.getTemplateVersion(), crypto.decrypt(row.getEmbeddingCiphertext()));
            } catch (Exception ignored) {
                if (row != null) templates.updateIndexStatus(userId, task.getTemplateVersion(), "ERROR");
                tasks.retry(userId, task.getTemplateVersion(), Math.min(60, 3 * (1 << Math.min(task.getAttempts(), 4))));
                events.syncFailure(userId, deleting ? "CLEANUP" : "SYNC", task.getTemplateVersion());
                return;
            }
            // Commit status, outbox completion and audit together. A MySQL/audit failure
            // rolls back this transaction; the idempotent PG write is retried next time.
            if (row != null) templates.updateIndexStatus(userId, task.getTemplateVersion(), row.isRevoked() ? "REVOKED" : "READY");
            events.success(userId, null, deleting ? "CLEANUP" : "SYNC", task.getTemplateVersion());
            tasks.complete(userId, task.getTemplateVersion());
        });
    }
}
