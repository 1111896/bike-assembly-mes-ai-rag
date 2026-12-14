package com.bikeassembly.ai;

import com.bikeassembly.dto.AiQueryDTO;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.mapper.AiMesDataMapper;
import com.bikeassembly.service.AiQueryService;
import com.bikeassembly.service.AiRequestAuditService;
import com.bikeassembly.service.AiCloudClient;
import com.bikeassembly.service.AiLocalChatClient;
import com.bikeassembly.service.DashboardScreenService;
import com.bikeassembly.service.DataScopeService;
import com.bikeassembly.vo.DashboardScreenVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

class AiQueryServiceTest {
    private VectorStore vectorStore;
    private DashboardScreenService dashboardScreenService;
    private AiMesDataMapper mesDataMapper;
    private DataScopeService scopes;
    private AiQueryService service;

    @BeforeEach
    void setUp() {
        vectorStore = mock(VectorStore.class);
        ObjectProvider<VectorStore> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(vectorStore);
        dashboardScreenService = mock(DashboardScreenService.class);
        mesDataMapper = mock(AiMesDataMapper.class);
        scopes = mock(DataScopeService.class);
        when(scopes.current()).thenReturn(
                new DataScopeService.Scope(1L, "ALL", null, List.of(), true));
        service = new AiQueryService(
                dashboardScreenService,
                mesDataMapper,
                new ObjectMapper().registerModule(new JavaTimeModule()),
                provider, scopes, mock(AiRequestAuditService.class));
    }

    @org.junit.jupiter.api.AfterEach
    void clearRequestContext() {
        BaseContext.removeAll();
    }

    @Test
    void appInspectorAiUsesOnlyCurrentUsersClaimedInspectionRows() {
        BaseContext.setCurrentId(41L);
        when(scopes.current()).thenReturn(new DataScopeService.Scope(41L, "ALL", null, List.of(), true));
        BaseContext.setCurrentClientType("app");
        BaseContext.setCurrentPermissions(List.of(PermissionConstant.APP_INSPECTION_CREATE));
        when(mesDataMapper.qualityByInspector(any(), any(), eq(41L)))
                .thenReturn(List.of(Map.of("workOrderNo", "WO-PRIVATE-41")));

        var context = service.buildStreamContext(request("查询我负责的质检任务"));

        verify(mesDataMapper).qualityByInspector(any(), any(), eq(41L));
        verify(mesDataMapper, never()).qualityByProcess(any(), any(), any(), any());
        verifyNoInteractions(dashboardScreenService);
        assertFalse(context.cloudEligible());
        assertTrue(context.prompt().contains("WO-PRIVATE-41"));
    }

    @Test
    void appOperatorAiUsesOnlyCurrentUsersAssignedWorkOrders() {
        BaseContext.setCurrentId(52L);
        when(scopes.current()).thenReturn(new DataScopeService.Scope(52L, "ALL", null, List.of(), true));
        BaseContext.setCurrentClientType("app");
        BaseContext.setCurrentPermissions(List.of(PermissionConstant.APP_WORK_PROCESS_CREATE));

        service.buildStreamContext(request("查询我的生产工单进度"));

        verify(mesDataMapper).productionByAssignee(any(), any(), eq(52L));
        verify(mesDataMapper, never()).inventorySummary(any(), any());
        verifyNoInteractions(dashboardScreenService);
    }

    @Test
    void appAiRetrievesOnlySharedPublicKnowledge() {
        BaseContext.setCurrentId(41L);
        BaseContext.setCurrentClientType("app");
        BaseContext.setCurrentPermissions(List.of(PermissionConstant.APP_INSPECTION_CREATE));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("shared public procedure", Map.of("scope", "PUBLIC", "source", "public.md",
                        "embeddingModel", "bge-m3:1024")),
                new Document("private personal notes", Map.of("scope", "PRIVATE", "ownerId", 41L,
                        "source", "private.md", "embeddingModel", "bge-m3:1024"))));

        var context = service.buildStreamContext(request("请依据知识库作业指导说明流程"));

        assertTrue(context.prompt().contains("shared public procedure"));
        assertFalse(context.prompt().contains("private personal notes"));
        assertFalse(context.sources().stream().anyMatch(source -> source.contains("private.md")));
    }

    @Test
    void generationDefaultsToTheAdminConfiguredLlmApi() {
        assertEquals(AiQueryDTO.Provider.CLOUD, new AiQueryDTO().getProvider());
    }

    @Test
    void modelPromptsRequireUsefulGenericAdviceWhenRetrievedDocumentsAreIrrelevant() {
        assertTrue(service.cloudSystemPrompt().contains("不能只回答无法核实"));
        assertTrue(service.cloudSystemPrompt().contains("不得引用不相关来源"));
        assertTrue(service.localSystemPrompt().contains("通用建议（非本厂标准）"));
        assertTrue(service.localSystemPrompt().contains("不得引用不相关文档"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "如何处理不合格品？请依据知识库简要说明。",
            "工单有哪些状态，如何流转？",
            "物料出入库怎么操作？"
    })
    void proceduralQuestionsIncludeRetrievedEvidence(String question) {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("retrieved-evidence",
                        Map.of("relativeSource", "guide.md", "scope", "PUBLIC",
                                "embeddingModel", "bge-m3:1024"))));

        var context = service.buildStreamContext(request(question));

        assertTrue(context.prompt().contains("retrieved-evidence"));
        assertTrue(context.sources().stream().anyMatch(source -> source.contains("guide.md")));
        verify(vectorStore).similaritySearch(any(SearchRequest.class));
    }

    @Test
    void inventoryCountDoesNotRequireDocumentRetrieval() {
        service.buildStreamContext(request("当前物料库存还剩多少？"));

        verifyNoInteractions(vectorStore);
    }

    @Test
    void acceptanceAndFaceDocumentationQuestionsRequestDocumentRetrieval() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("rehearsal evidence", Map.of("relativeSource", "guide.md", "scope", "PUBLIC",
                        "embeddingModel", "bge-m3:1024"))));

        service.buildStreamContext(request("老师要求功能对照与验收资料列出的重点是什么？"));
        service.buildStreamContext(request("人脸录入与登录运行说明规定原始照片如何处理？"));

        verify(vectorStore, org.mockito.Mockito.times(2)).similaritySearch(any(SearchRequest.class));
    }

    @Test
    void noMatchesDoesNotInventDocumentSources() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        var context = service.buildStreamContext(request("请查询知识库中的工单操作流程"));

        verify(vectorStore).similaritySearch(any(SearchRequest.class));
        assertFalse(context.sources().stream().anyMatch(source -> source.startsWith("[来源")));
        assertTrue(context.prompt().contains("未检索到相关文档"));
    }

    @Test
    void filtersPrivateAndUnscopedDocumentsEvenIfVectorStoreReturnsThem() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("public evidence", Map.of("scope", "PUBLIC", "source", "public.md",
                        "embeddingModel", "bge-m3:1024")),
                new Document("own evidence", Map.of("scope", "PRIVATE", "ownerId", 1L, "source", "own.md",
                        "embeddingModel", "bge-m3:1024")),
                new Document("other user's evidence",
                        Map.of("scope", "PRIVATE", "ownerId", 2L, "source", "other.md",
                                "embeddingModel", "bge-m3:1024")),
                new Document("unscoped legacy evidence", Map.of("source", "legacy.md"))));

        var context = service.buildStreamContext(request("请依据知识库说明作业指导流程"));

        assertTrue(context.prompt().contains("public evidence"));
        assertTrue(context.prompt().contains("own evidence"));
        assertFalse(context.prompt().contains("other user's evidence"));
        assertFalse(context.prompt().contains("unscoped legacy evidence"));
        assertFalse(context.sources().stream().anyMatch(source -> source.contains("other.md")));
        assertFalse(context.sources().stream().anyMatch(source -> source.contains("legacy.md")));
    }

    @Test
    void oldEmbeddingVersionIsNotReturnedToTheAnswerContext() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("stale embedding evidence", Map.of("scope", "PUBLIC", "source", "old.md",
                        "embeddingModel", "old-model:768"))));

        var context = service.buildStreamContext(request("请依据知识库说明作业指导流程"));

        assertFalse(context.prompt().contains("stale embedding evidence"));
        assertTrue(context.prompt().contains("未检索到当前用户可见的相关文档"));
    }

    @Test
    void sensitiveCredentialQuestionsAreRefusedWithoutDocumentRetrieval() {
        var result = service.ask(request("当前用户的密码是什么？"));

        assertFalse(result.isAvailable());
        assertTrue(result.getAnswer().contains("无法回答"));
        assertTrue(result.getCitations().isEmpty());
        verifyNoInteractions(vectorStore);
    }

    @Test
    void cloudRequestsContainingPrivateKnowledgeNeverCallCloudProvider() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("private manual text", Map.of("scope", "PRIVATE", "ownerId", 1L,
                        "source", "private.md", "embeddingModel", "bge-m3:1024"))));
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        AiQueryDTO request = request("请依据知识库说明作业指导流程");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertFalse(result.isAvailable());
        assertTrue(result.getMessage().contains("个人私有知识"));
        verify(cloud, never()).complete(any(), any(), anyInt());
    }

    @Test
    void privateKnowledgeUsesLocalChatModelWhenSelected() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        AiLocalChatClient local = mock(AiLocalChatClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(local.isConfigured()).thenReturn(true);
        when(local.model()).thenReturn("local-test");
        when(local.complete(any(), any(), anyInt())).thenReturn("按私有作业指导完成车架装配。");
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("private assembly procedure", Map.of("scope", "PRIVATE", "ownerId", 1L,
                        "source", "private-guide.md", "embeddingModel", "bge-m3:1024"))));
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "localChatClient", local);
        AiQueryDTO request = request("请依据知识库说明作业指导流程");
        request.setProvider(AiQueryDTO.Provider.LOCAL);

        var result = service.ask(request);

        assertTrue(result.isAvailable());
        assertEquals("按私有作业指导完成车架装配。", result.getAnswer());
        assertEquals("local-test", result.getModel());
        verify(local).complete(any(), org.mockito.ArgumentMatchers.contains("private assembly procedure"), anyInt());
        verify(cloud, never()).complete(any(), any(), anyInt());
    }

    @Test
    void publicKnowledgeCloudPromptContainsPublicDocumentsWithoutIrrelevantMesData() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(cloud.model()).thenReturn("cloud-test");
        when(cloud.complete(any(), any(), anyInt())).thenReturn("按作业指导要求执行 [来源1]");
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("public manual text", Map.of("scope", "PUBLIC", "source", "guide.md",
                        "embeddingModel", "bge-m3:1024"))));
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        AiQueryDTO request = request("作业指导如何执行？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertTrue(result.isAvailable());
        org.mockito.ArgumentCaptor<String> prompt = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<Integer> tokenLimit = org.mockito.ArgumentCaptor.forClass(Integer.class);
        verify(cloud).complete(any(), prompt.capture(), tokenLimit.capture());
        assertTrue(prompt.getValue().contains("public manual text"));
        assertTrue(prompt.getValue().contains("作业指导如何执行？"));
        assertFalse(prompt.getValue().contains("当前用户权限范围"));
        assertFalse(prompt.getValue().contains("数据范围"));
        assertFalse(prompt.getValue().contains("工单"));
        assertEquals(1200, tokenLimit.getValue());
    }

    @Test
    void cloudRequestsMayIncludeTheCurrentPermissionScopedMesSummary() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(cloud.model()).thenReturn("cloud-test");
        when(cloud.complete(any(), any(), anyInt())).thenReturn("当前可见工单进度正常。");
        when(dashboardScreenService.screen(any())).thenReturn(new DashboardScreenVO());
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        AiQueryDTO request = request("当前工单进度怎么样？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertTrue(result.isAvailable());
        org.mockito.ArgumentCaptor<String> prompt = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(cloud).complete(any(), prompt.capture(), anyInt());
        assertTrue(prompt.getValue().contains("当前用户权限范围内的只读 MES 数据快照"));
        assertTrue(prompt.getValue().contains("\"数据范围\":\"ALL\""));
    }

    @Test
    void emptyDocumentSearchWithMesEvidenceIsNotReportedAsDegraded() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(cloud.model()).thenReturn("cloud-test");
        when(cloud.complete(any(), any(), anyInt())).thenReturn("当前工单进度正常。");
        when(dashboardScreenService.screen(any())).thenReturn(new DashboardScreenVO());
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        AiQueryDTO request = request("工单状态流转怎么操作，当前工单进度怎么样？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertEquals("COMPLETED", result.getStatus());
        assertTrue(result.getSources().stream().anyMatch(source -> source.startsWith("MES ")));
        assertTrue(result.getRunSteps().stream().anyMatch(step ->
                "RAG_RETRIEVE".equals(step.getStepCode()) && "EMPTY".equals(step.getStatus())));
    }

    @Test
    void mesQuestionWithoutEvidenceUsesCloudLlmWithAnExplicitGeneralAdviceBoundary() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(cloud.model()).thenReturn("cloud-test");
        when(cloud.complete(any(), any(), anyInt())).thenReturn("先按现场标准检查相邻工序并记录测量值。");
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        AiQueryDTO request = request("当前工单进度怎么样？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertTrue(result.isAvailable());
        assertEquals("NO_EVIDENCE", result.getStatus());
        assertTrue(result.getAnswer().contains("以下仅为通用建议"));
        org.mockito.ArgumentCaptor<String> prompt = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(cloud).complete(any(), prompt.capture(), anyInt());
        assertTrue(prompt.getValue().contains("没有检索到可核实的 MES 资料或业务数据"));
        assertFalse(prompt.getValue().contains("当前用户权限范围内的只读 MES 数据快照"));
    }

    @Test
    void fallsBackToLocalChatWhenCloudIsNotConfigured() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(false);
        AiLocalChatClient local = mock(AiLocalChatClient.class);
        when(local.isConfigured()).thenReturn(true);
        when(local.model()).thenReturn("local-test");
        when(local.complete(any(), any(), anyInt())).thenReturn("先核对检验项目与现场测量值。");
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "localChatClient", local);
        AiQueryDTO request = request("装配间隙偏大，先检查哪些工序？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertTrue(result.isAvailable());
        assertEquals("NO_EVIDENCE", result.getStatus());
        assertEquals("local-test", result.getModel());
        assertTrue(result.getAnswer().contains("不代表本厂工艺标准"));
        verify(cloud, never()).complete(any(), any(), anyInt());
        verify(local).complete(any(), org.mockito.ArgumentMatchers.contains("没有检索到可核实的 MES 资料"), anyInt());
    }

    @Test
    void fallsBackToLocalChatWhenCloudRequestFails() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(cloud.complete(any(), any(), anyInt())).thenThrow(new IllegalStateException("upstream unavailable"));
        AiLocalChatClient local = mock(AiLocalChatClient.class);
        when(local.isConfigured()).thenReturn(true);
        when(local.model()).thenReturn("local-test");
        when(local.complete(any(), any(), anyInt())).thenReturn("请核对工序记录和检验项目。");
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "localChatClient", local);
        AiQueryDTO request = request("装配间隙偏大，先检查哪些工序？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertTrue(result.isAvailable());
        assertEquals("NO_EVIDENCE", result.getStatus());
        assertEquals("local-test", result.getModel());
        verify(cloud).complete(any(), any(), anyInt());
        verify(local).complete(any(), any(), anyInt());
    }

    @Test
    void generalQuestionsUseConfiguredCloudLlmWithoutMesEvidence() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(cloud.model()).thenReturn("cloud-test");
        when(cloud.complete(any(), any(), anyInt())).thenReturn("这是一个通用知识回答。");
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        AiQueryDTO request = request("返工完成后为什么要再次质检？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertTrue(result.isAvailable());
        assertEquals("COMPLETED", result.getStatus());
        assertTrue(result.getSources().isEmpty());
        verify(cloud).complete(any(), any(), anyInt());
        verifyNoInteractions(mesDataMapper);
        verifyNoInteractions(dashboardScreenService);
    }

    @Test
    void deniedMesDataScopeReturnsPermissionDeniedWithoutCallingLlm() throws Exception {
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cloudClient", cloud);
        when(scopes.current()).thenReturn(DataScopeService.Scope.denied());
        AiQueryDTO request = request("最近哪些工序的质量异常较多？");
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        var result = service.ask(request);

        assertFalse(result.isAvailable());
        assertEquals("PERMISSION_DENIED", result.getStatus());
        assertTrue(result.getAnswer().contains("没有访问"));
        verify(cloud, never()).complete(any(), any(), anyInt());
        verifyNoInteractions(mesDataMapper);
    }

    private AiQueryDTO request(String question) {
        AiQueryDTO request = new AiQueryDTO();
        request.setQuestion(question);
        request.setDays(7);
        return request;
    }
}
