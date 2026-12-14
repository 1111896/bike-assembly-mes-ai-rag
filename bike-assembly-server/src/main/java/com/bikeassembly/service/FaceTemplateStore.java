package com.bikeassembly.service;

import com.bikeassembly.entity.UserFaceTemplate;
import com.bikeassembly.entity.FaceVectorSyncTask;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.mapper.UserFaceTemplateMapper;
import com.bikeassembly.mapper.FaceVectorSyncTaskMapper;
import com.bikeassembly.vo.FaceTemplateDetailVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.UUID;

/** MySQL is authoritative. A tombstone invalidates an old PG vector immediately. */
@Service
@RequiredArgsConstructor
public class FaceTemplateStore {
    private final UserFaceTemplateMapper templates;
    private final FaceVectorSyncTaskMapper tasks;
    private final FaceTemplateCrypto crypto;
    private final FaceEventService events;

    @Transactional
    public void save(Long userId, double[] embedding, String source) {
        boolean existing = templates.versionByUserId(userId) != null;
        UserFaceTemplate row = new UserFaceTemplate();
        row.setUserId(userId);
        row.setTemplateVersion(UUID.randomUUID().toString());
        row.setEmbeddingCiphertext(crypto.encrypt(embedding));
        row.setEnrollmentSource(source);
        row.setIndexStatus("PENDING");
        row.setConsentedAt(LocalDateTime.now());
        row.setUpdatedAt(LocalDateTime.now());
        templates.upsertTemplate(row);
        tasks.enqueue(userId, row.getTemplateVersion(), "UPSERT");
        events.success(userId, BaseContext.getCurrentId(), existing ? "UPDATE" : "ENROLL", row.getTemplateVersion());
    }

    @Transactional
    public void revoke(Long userId) {
        String version = UUID.randomUUID().toString();
        templates.revokeTemplate(userId, version);
        tasks.enqueue(userId, version, "DELETE");
        events.success(userId, BaseContext.getCurrentId(), "REVOKE", version);
    }

    public FaceTemplateDetailVO detail(Long userId) {
        UserFaceTemplate row = templates.selectById(userId);
        if (row == null) {
            FaceVectorSyncTask task = tasks.findByUserId(userId);
            return FaceTemplateDetailVO.builder().registered(false).usable(false).indexStatus("NONE")
                    .cleanupStatus(task != null && "DELETE".equals(task.getOperation()) ? task.getAttempts() > 0 ? "ERROR" : "PENDING" : "NOT_REQUIRED").build();
        }
        return FaceTemplateDetailVO.builder().registered(!row.isRevoked())
                .usable(!row.isRevoked() && "READY".equals(row.getIndexStatus()))
                .indexStatus(row.getIndexStatus()).cleanupStatus(!row.isRevoked() ? "NOT_REQUIRED" : "REVOKED".equals(row.getIndexStatus()) ? "COMPLETED" : "ERROR".equals(row.getIndexStatus()) ? "ERROR" : "PENDING")
                .enrollmentSource(row.getEnrollmentSource())
                .consentedAt(row.getConsentedAt()).updatedAt(row.getUpdatedAt()).build();
    }
}
