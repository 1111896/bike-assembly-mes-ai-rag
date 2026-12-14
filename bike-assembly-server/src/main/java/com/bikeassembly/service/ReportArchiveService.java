package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.entity.MesReportArchive;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.exception.ForbiddenException;
import com.bikeassembly.mapper.MesReportArchiveMapper;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.service.PermissionService;
import com.bikeassembly.vo.MesReportArchiveVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReportArchiveService {
    private static final String MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private final MesReportArchiveMapper mapper;
    private final ObjectProvider<TrainingS3Client> clientProvider;
    private final PermissionService permissionService;
    private final SysUserMapper sysUserMapper;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    @Value("${training.object-storage.enabled:false}") private boolean enabled;
    @Value("${training.object-storage.bucket:mes-report-archive}") private String bucket;
    @Value("${training.object-storage.retention-days:30}") private long retentionDays;
    @Value("${training.object-storage.cleanup-enabled:true}") private boolean cleanupEnabled;

    public void archive(String type, String fileName, Object filters, byte[] content) {
        if (!enabled || content == null || content.length == 0) return;
        Long userId = BaseContext.getCurrentId();
        if (userId == null) throw new ForbiddenException("报表归档需要登录用户");
        TrainingS3Client client = clientProvider.getIfAvailable();
        if (client == null) throw new IllegalStateException("MinIO 已启用但客户端未配置");
        String scope = normalizedScope(BaseContext.getCurrentDataScope());
        String key = userId + "/" + LocalDateTime.now() + "-" + UUID.randomUUID() + ".xlsx";
        try {
            String filterJson = filters == null ? "{}" : objectMapper.writeValueAsString(filters);
            String sha256 = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(content));
            client.put(key, content, MIME);
            MesReportArchive record = new MesReportArchive();
            record.setOwnerUserId(userId);
            record.setReportType(type);
            record.setFileName(fileName);
            record.setObjectKey(key);
            record.setFilterJson(filterJson);
            record.setDataScope(scope);
            record.setFileSize((long) content.length);
            record.setSha256(sha256);
            record.setExpiresAt(LocalDateTime.now().plusDays(Math.max(1, retentionDays)));
            try {
                mapper.insert(record);
            } catch (Exception dbError) {
                client.delete(key);
                throw dbError;
            }
            log.info("报表已归档：archiveId={}, type={}, bytes={}, sha256={}", record.getArchiveId(), type, content.length, sha256);
        } catch (Exception e) {
            throw new IllegalStateException("报表归档到私有 MinIO 失败", e);
        }
    }

    @Transactional(readOnly = true)
    public List<MesReportArchiveVO> listMine() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) throw new ForbiddenException("请先登录");
        return mapper.selectOwned(userId, LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public Download download(Long archiveId) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null || !permissionService.hasPermission(userId,
                com.bikeassembly.constant.PermissionConstant.ADMIN_REPORT_EXPORT))
            throw new ForbiddenException("没有报表导出权限");
        MesReportArchive record = mapper.selectById(archiveId);
        if (record == null || !userId.equals(record.getOwnerUserId()) || record.getExpiresAt() == null
                || !record.getExpiresAt().isAfter(LocalDateTime.now()))
            throw new BaseException("报表不存在或已过期");
        String currentScope = normalizedScope(permissionService.getUserDataScope(userId));
        if ("ALL".equals(record.getDataScope()) && !"ALL".equals(currentScope))
            throw new ForbiddenException("当前数据范围不足以下载该归档报表");
        if ("DEPT".equals(record.getDataScope()) && !"DEPT".equals(currentScope) && !"ALL".equals(currentScope))
            throw new ForbiddenException("当前数据范围不足以下载该归档报表");
        if ("DEPT".equals(record.getDataScope()) && "DEPT".equals(currentScope)) {
            Long currentRoot = sysUserMapper.selectDepartmentRootUnitId(userId);
            Long archivedRoot;
            try {
                var filters = objectMapper.readTree(record.getFilterJson());
                archivedRoot = filters.hasNonNull("rootUnitId") ? filters.get("rootUnitId").asLong() : null;
            } catch (Exception invalidArchiveScope) {
                throw new ForbiddenException("归档报表缺少有效的部门范围，已拒绝下载");
            }
            if (currentRoot == null || archivedRoot == null || !currentRoot.equals(archivedRoot))
                throw new ForbiddenException("当前部门范围与报表导出时不同，已拒绝下载");
        }
        TrainingS3Client client = clientProvider.getIfAvailable();
        if (client == null) throw new IllegalStateException("MinIO 未配置");
        try {
            byte[] content = client.get(record.getObjectKey());
            String sha256 = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(content));
            if (!sha256.equalsIgnoreCase(record.getSha256())) throw new IllegalStateException("归档报表校验失败");
            return new Download(record.getFileName(), content);
        } catch (Exception e) {
            throw new IllegalStateException("读取归档报表失败", e);
        }
    }

    @Scheduled(cron = "0 17 3 * * *")
    public void removeExpired() {
        if (!enabled || !cleanupEnabled) return;
        TrainingS3Client client = clientProvider.getIfAvailable();
        if (client == null) return;
        LocalDateTime now = LocalDateTime.now();
        for (MesReportArchive record : mapper.selectExpired(now, 200)) {
            try {
                client.delete(record.getObjectKey());
                mapper.deleteById(record.getArchiveId());
            } catch (Exception e) {
                log.warn("过期报表清理失败：archiveId={}, error={}", record.getArchiveId(), e.toString());
            }
        }
    }

    private static String normalizedScope(String scope) {
        return switch (scope == null ? "SELF" : scope) {
            case "ALL", "DEPT" -> scope;
            default -> "SELF";
        };
    }

    public record Download(String fileName, byte[] content) { }
}
