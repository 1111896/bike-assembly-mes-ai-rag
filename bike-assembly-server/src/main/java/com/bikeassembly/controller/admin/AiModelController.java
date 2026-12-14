package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.OperLog;
import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.exception.ForbiddenException;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.AiLlmSettingsService;
import com.bikeassembly.service.AiModelManagementService;
import com.bikeassembly.service.AiCloudClient;
import com.bikeassembly.service.AiKnowledgeGraphService;
import com.bikeassembly.service.AiDocumentIndexService;
import com.bikeassembly.mapper.AiKnowledgeDocumentMapper;
import com.bikeassembly.entity.AiKnowledgeDocument;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.vo.AiModelStatusVO;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/ai/models")
@RequiredArgsConstructor
public class AiModelController {
    private final AiModelManagementService modelService;
    private final AiCloudClient cloudClient;
    private final AiLlmSettingsService llmSettings;
    private final AiKnowledgeGraphService graphService;
    private final AiDocumentIndexService indexService;
    private final AiKnowledgeDocumentMapper documentMapper;

    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @GetMapping
    public Result<AiModelStatusVO> status() {
        AiModelStatusVO status = modelService.status();
        var graph = graphService.health();
        status.setNeo4jEnabled(graph.enabled());
        status.setNeo4jAvailable(graph.neo4jReachable());
        status.setNeo4jEntityCount(graph.entityCount());
        status.setNeo4jRelationCount(graph.relationCount());
        status.setNeo4jMessage(graph.message());
        var index = indexService.status();
        var docs = documentMapper.selectList(new LambdaQueryWrapper<AiKnowledgeDocument>()
                .eq(AiKnowledgeDocument::getIndexStatus, "INDEXED"));
        status.setPgvectorEnabled(index.vectorStoreEnabled());
        boolean pgvectorReachable = indexService.vectorStoreReachable();
        status.setPgvectorAvailable(index.vectorStoreEnabled() && status.isAvailable() && pgvectorReachable);
        status.setPgvectorDocumentCount(docs.size());
        status.setPgvectorChunkCount(docs.stream().mapToInt(d -> d.getChunkCount() == null ? 0 : d.getChunkCount()).sum());
        status.setPgvectorMessage(!index.vectorStoreEnabled() ? "PGVector 未启用"
                : !status.isAvailable() ? "Embedding 模型不可用"
                : pgvectorReachable ? "PGVector 与 Embedding 服务可访问" : "PGVector 查询连接失败");
        return Result.success(status);
    }

    @GetMapping("/llm-settings")
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    public Result<AiLlmSettingsService.Settings> llmSettings() {
        requireAdministrator();
        try {
            return Result.success(llmSettings.settings());
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/llm-settings")
    @RequirePermission(PermissionConstant.ADMIN_AI_VIEW)
    @OperLog(module = "AI助手", operType = "配置LLM API")
    public Result<AiLlmSettingsService.Settings> saveLlmSettings(@RequestBody LlmSettingsRequest request) {
        requireAdministrator();
        try {
            return Result.success(llmSettings.save(request.getBaseUrl(), request.getModel(), request.getApiKey()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/test-embedding")
    public Result<Integer> testEmbedding() {
        try {
            return Result.success(modelService.testEmbedding());
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/test-local")
    public Result<AiModelStatusVO> testLocalChat() {
        try {
            modelService.testLocalChat();
            return status();
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @RequirePermission(PermissionConstant.ADMIN_AI_KNOWLEDGE_MANAGE)
    @PostMapping("/test-llm")
    public Result<String> testLlm() {
        try {
            return Result.success("LLM API 可用：" + cloudClient.testConnection());
        } catch (Exception e) {
            return Result.error("LLM API 连接失败，请核对地址、Key 和模型配置");
        }
    }

    private void requireAdministrator() {
        var permissions = BaseContext.getCurrentPermissions();
        if (permissions == null || !permissions.contains(PermissionConstant.WILDCARD)) {
            throw new ForbiddenException(MessageConstant.PERMISSION_DENIED);
        }
    }

    @Data
    public static class LlmSettingsRequest {
        private String baseUrl;
        private String model;
        private String apiKey;
    }
}
