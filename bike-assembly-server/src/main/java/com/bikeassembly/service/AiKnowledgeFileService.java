package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.entity.AiKnowledgeDocument;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.AiKnowledgeDocumentMapper;
import com.bikeassembly.vo.AiKnowledgeFileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 私有/公共知识文件的所有权和生命周期边界。
 */
@Service
@RequiredArgsConstructor
public class AiKnowledgeFileService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final List<String> ALLOWED_EXTENSIONS =
            List.of("md", "txt", "pdf", "docx", "xlsx", "pptx");

    private final AiKnowledgeDocumentMapper documentMapper;
    private final AiDocumentIndexService indexService;

    @Autowired(required = false)
    private AiKnowledgeTaskService taskService;

    @Value("${ai.knowledge.public-upload-path:${AI_PUBLIC_KNOWLEDGE_UPLOAD_PATH:data/ai/public-uploads}}")
    private String publicUploadPath;
    @Value("${ai.knowledge.private-path:${AI_PRIVATE_KNOWLEDGE_PATH:data/ai/private}}")
    private String privatePath;
    @Value("${ai.knowledge.max-file-bytes:52428800}")
    private long maxFileBytes;

    public List<AiKnowledgeFileVO> list(Long userId, String scope) {
        String requested = scope == null || scope.isBlank() ? null : normalizeScope(scope);
        List<AiKnowledgeDocument> documents = documentMapper.selectList(
                new LambdaQueryWrapper<AiKnowledgeDocument>()
                        .and(wrapper -> wrapper.eq(AiKnowledgeDocument::getScope, "PUBLIC")
                                .or(inner -> inner.eq(AiKnowledgeDocument::getScope, "PRIVATE")
                                        .eq(AiKnowledgeDocument::getOwnerId, userId)))
                        .eq(requested != null, AiKnowledgeDocument::getScope, requested)
                        .orderByDesc(AiKnowledgeDocument::getUpdatedAt)
                        .orderByDesc(AiKnowledgeDocument::getDocumentId));
        return documents.stream().map(this::toVO).toList();
    }

    public AiKnowledgeFileVO upload(Long userId, MultipartFile file, String scope,
                                    boolean canManagePublic) {
        return upload(userId, file, scope, canManagePublic, null);
    }

    public AiKnowledgeFileVO upload(Long userId, MultipartFile file, String scope,
                                    boolean canManagePublic, String idempotencyKey) {
        String normalizedScope = normalizeScope(scope);
        if ("PUBLIC".equals(normalizedScope) && !canManagePublic) {
            throw new BaseException("只有知识库管理员可以上传公共资料");
        }
        if ("PRIVATE".equals(normalizedScope) && userId == null) {
            throw new BaseException("未获取当前用户");
        }
        AiKnowledgeFileVO duplicate = findDuplicate(idempotencyKey,
                "PRIVATE".equals(normalizedScope) ? userId : null);
        if (duplicate != null) return duplicate;
        validateFile(file);
        String originalName = cleanName(file.getOriginalFilename());
        String extension = extension(originalName);
        String generatedName = UUID.randomUUID() + "." + extension;
        Path root = "PUBLIC".equals(normalizedScope)
                ? Path.of(publicUploadPath).toAbsolutePath().normalize()
                : Path.of(privatePath).toAbsolutePath().normalize().resolve(String.valueOf(userId));
        ensureDirectory(root);
        Path target = root.resolve(generatedName).normalize();
        if (!target.startsWith(root)) throw new BaseException("非法文件名");
        try {
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
            AiKnowledgeDocument document = new AiKnowledgeDocument();
            document.setSource(("PUBLIC".equals(normalizedScope) ? "uploads/" : "private/" + userId + "/")
                    + generatedName);
            document.setScope(normalizedScope);
            document.setOwnerId("PRIVATE".equals(normalizedScope) ? userId : null);
            document.setOriginalName(originalName);
            document.setMimeType(file.getContentType());
            document.setFileSize(file.getSize());
            document.setStoragePath(target.toString());
            document.setContentHash("");
            document.setChunkCount(0);
            document.setIndexStatus("PENDING");
            document.setCreatedAt(LocalDateTime.now(ZONE));
            document.setUpdatedAt(LocalDateTime.now(ZONE));
            try {
                documentMapper.insert(document);
            } catch (RuntimeException e) {
                deleteQuietly(target);
                throw e;
            }
            submitIndex("UPLOAD", document, null, idempotencyKey);
            return toVO(document);
        } catch (IOException e) {
            deleteQuietly(target);
            throw new BaseException("保存知识文件失败");
        }
    }

    public AiKnowledgeFileVO replace(Long userId, Long documentId, MultipartFile file,
                                     boolean canManagePublic) {
        return replace(userId, documentId, file, canManagePublic, null);
    }

    public AiKnowledgeFileVO replace(Long userId, Long documentId, MultipartFile file,
                                     boolean canManagePublic, String idempotencyKey) {
        AiKnowledgeDocument existing = requireAccessible(userId, documentId, true, canManagePublic);
        AiKnowledgeFileVO duplicate = findDuplicate(idempotencyKey, existing.getOwnerId());
        if (duplicate != null) return duplicate;
        validateFile(file);
        Path oldStorage = existing.getStoragePath() == null ? null : storedPath(existing);
        String originalName = cleanName(file.getOriginalFilename());
        String extension = extension(originalName);
        Path root = "PUBLIC".equals(existing.getScope())
                ? Path.of(publicUploadPath).toAbsolutePath().normalize()
                : Path.of(privatePath).toAbsolutePath().normalize().resolve(String.valueOf(userId));
        ensureDirectory(root);
        Path target = root.resolve(UUID.randomUUID() + "." + extension).normalize();
        try {
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
            AiKnowledgeDocument candidate = new AiKnowledgeDocument();
            candidate.setSource(("PUBLIC".equals(existing.getScope()) ? "uploads/" : "private/" + userId + "/")
                    + UUID.randomUUID() + "." + extension);
            candidate.setScope(existing.getScope());
            candidate.setOwnerId(existing.getOwnerId());
            candidate.setOriginalName(originalName);
            candidate.setMimeType(file.getContentType());
            candidate.setFileSize(file.getSize());
            candidate.setStoragePath(target.toString());
            candidate.setContentHash("");
            candidate.setChunkCount(0);
            candidate.setIndexStatus("PENDING");
            candidate.setReplacementOf(existing.getDocumentId());
            candidate.setCreatedAt(LocalDateTime.now(ZONE));
            candidate.setUpdatedAt(LocalDateTime.now(ZONE));
            documentMapper.insert(candidate);
            submitIndex("REPLACE", candidate, existing, idempotencyKey);
            return toVO(candidate);
        } catch (IOException e) {
            deleteQuietly(target);
            throw new BaseException("更新知识文件失败");
        }
    }

    public AiKnowledgeFileVO retry(Long userId, Long documentId, boolean canManagePublic) {
        AiKnowledgeDocument document = requireAccessible(userId, documentId, true, canManagePublic);
        if (!"FAILED".equals(document.getIndexStatus())) throw new BaseException("只能重试失败的文件索引");
        AiKnowledgeDocument previous = document.getReplacementOf() == null
                ? null : documentMapper.selectById(document.getReplacementOf());
        submitIndex(previous == null ? "UPLOAD" : "REPLACE", document, previous, null);
        return toVO(document);
    }

    private AiKnowledgeFileVO findDuplicate(String idempotencyKey, Long userId) {
        if (taskService == null || idempotencyKey == null || idempotencyKey.isBlank()) return null;
        var task = taskService.findByIdempotencyKey(idempotencyKey, userId);
        if (task == null || task.getDocumentId() == null) return null;
        AiKnowledgeDocument document = documentMapper.selectById(task.getDocumentId());
        return document == null ? null : toVO(document);
    }

    private void submitIndex(String operation, AiKnowledgeDocument candidate, AiKnowledgeDocument previous,
                             String idempotencyKey) {
        if (taskService == null) {
            candidate.setIndexStatus("FAILED");
            candidate.setErrorMessage("知识索引任务服务不可用");
            documentMapper.updateById(candidate);
            return;
        }
        Path oldStorage = previous == null || previous.getStoragePath() == null ? null : storedPath(previous);
        Long previousId = previous == null ? null : previous.getDocumentId();
        try {
            taskService.submitDocumentOperation(operation, candidate, previousId, idempotencyKey, success -> {
            AiKnowledgeDocument current = documentMapper.selectById(candidate.getDocumentId());
            if (current == null) return;
            if (!success) {
                current.setActiveTaskId(null);
                current.setUpdatedAt(LocalDateTime.now(ZONE));
                documentMapper.updateById(current);
                return;
            }
            if (previous != null) {
                indexService.deleteDocumentIndex(previous.getSource());
                documentMapper.deleteById(previous.getDocumentId());
                if (oldStorage != null && !oldStorage.equals(Path.of(current.getStoragePath()))) deleteQuietly(oldStorage);
                current.setReplacementOf(null);
            }
            current.setActiveTaskId(null);
            current.setUpdatedAt(LocalDateTime.now(ZONE));
            documentMapper.updateById(current);
            });
        } catch (RuntimeException e) {
            candidate.setActiveTaskId(null);
            candidate.setIndexStatus("FAILED");
            candidate.setErrorMessage("索引任务提交失败，请稍后重试");
            candidate.setUpdatedAt(LocalDateTime.now(ZONE));
            documentMapper.updateById(candidate);
        }
    }

    public void delete(Long userId, Long documentId, boolean canManagePublic) {
        AiKnowledgeDocument document = requireAccessible(userId, documentId, true, canManagePublic);
        indexService.deleteDocumentIndex(document.getSource());
        deleteStorage(document);
        documentMapper.deleteById(documentId);
        if (taskService != null) {
            taskService.recordDocumentOperation("DELETE", document, true, null, 0);
        }
    }

    public DownloadedFile download(Long userId, Long documentId) {
        AiKnowledgeDocument document = requireAccessible(userId, documentId, false, false);
        try {
            Path path = storedPath(document);
            if (!Files.isRegularFile(path)) throw new BaseException("文件不存在");
            Resource resource = new UrlResource(path.toUri());
            return new DownloadedFile(resource, document.getOriginalName(), document.getMimeType());
        } catch (IOException e) {
            throw new BaseException("读取知识文件失败");
        }
    }

    private AiKnowledgeDocument requireAccessible(Long userId, Long documentId,
                                                   boolean mutate, boolean canManagePublic) {
        AiKnowledgeDocument document = documentMapper.selectById(documentId);
        if (document == null) throw new BaseException("知识文件不存在");
        boolean publicFile = "PUBLIC".equalsIgnoreCase(document.getScope());
        boolean owner = "PRIVATE".equalsIgnoreCase(document.getScope())
                && userId != null && userId.equals(document.getOwnerId());
        if (publicFile && mutate && !canManagePublic) throw new BaseException("无权管理公共资料");
        if (!publicFile && !owner) throw new BaseException("无权访问该私有资料");
        return document;
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BaseException("文件不能为空");
        if (file.getSize() > maxFileBytes) throw new BaseException("文件超过大小限制");
        String name = cleanName(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension(name))) {
            throw new BaseException("仅支持 MD/TXT/PDF/DOCX/XLSX/PPTX");
        }
    }

    private String normalizeScope(String scope) {
        if (scope == null || scope.isBlank()) return "PRIVATE";
        String normalized = scope.trim().toUpperCase(Locale.ROOT);
        if (!"PUBLIC".equals(normalized) && !"PRIVATE".equals(normalized)) {
            throw new BaseException("scope 只能为 PUBLIC 或 PRIVATE");
        }
        return normalized;
    }

    private String cleanName(String value) {
        String name = StringUtils.cleanPath(value == null ? "upload" : value);
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        return name.length() > 180 ? name.substring(name.length() - 180) : name;
    }

    private String extension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 1 || dot == name.length() - 1) throw new BaseException("文件必须包含受支持的扩展名");
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private void ensureDirectory(Path path) {
        try {
            Files.createDirectories(path);
        } catch (IOException e) {
            throw new BaseException("无法创建知识库目录");
        }
    }

    private void deleteStorage(AiKnowledgeDocument document) {
        if (document.getStoragePath() != null) {
            try {
                deleteQuietly(storedPath(document));
            } catch (BaseException ignored) {
                // Never delete a path outside the configured knowledge storage roots.
            }
        }
    }

    private Path storedPath(AiKnowledgeDocument document) {
        if (document.getStoragePath() == null || document.getStoragePath().isBlank()) {
            throw new BaseException("该知识条目没有可下载的上传文件");
        }
        Path root = "PUBLIC".equalsIgnoreCase(document.getScope())
                ? Path.of(publicUploadPath).toAbsolutePath().normalize()
                : Path.of(privatePath).toAbsolutePath().normalize()
                        .resolve(String.valueOf(document.getOwnerId()));
        Path path = Path.of(document.getStoragePath()).toAbsolutePath().normalize();
        if (!path.startsWith(root)) throw new BaseException("知识文件存储路径无效");
        return path;
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private AiKnowledgeFileVO toVO(AiKnowledgeDocument document) {
        return AiKnowledgeFileVO.builder()
                .documentId(document.getDocumentId())
                .name(document.getOriginalName() == null ? document.getSource() : document.getOriginalName())
                .scope(document.getScope())
                .mimeType(document.getMimeType())
                .size(document.getFileSize())
                .chunkCount(document.getChunkCount())
                .indexStatus(document.getIndexStatus())
                .indexedAt(document.getIndexedAt())
                .errorMessage(document.getErrorMessage())
                .taskId(document.getActiveTaskId())
                .build();
    }

    public record DownloadedFile(Resource resource, String fileName, String contentType) {
    }
}
