package com.bikeassembly.service;

import com.bikeassembly.AbstractMySqlContainerIntegrationTest;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.AiQueryDTO;
import com.bikeassembly.vo.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.document.Document;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Real MySQL transactions and execution; model/vector/graph boundaries are controlled fixtures. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AiWorkbenchIntegrationTest extends AbstractMySqlContainerIntegrationTest {
    @Autowired AiConversationService conversations;
    @Autowired AiWorkflowService workflows;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper json;
    @org.springframework.boot.test.web.server.LocalServerPort int port;
    @MockBean VectorStore vectors;
    @MockBean AiLocalChatClient local;
    @MockBean AiKnowledgeGraphService graph;
    @MockBean AiRequestAuditService audit;
    @MockBean DataScopeService scopes;

    @BeforeAll
    static void schema() throws Exception {
        executeSql("sql/patch_ai_workbench.sql");
        executeSql("sql/patch_ai_workbench_v2.sql");
        executeSql("sql/patch_ai_workbench_v2.sql");
    }
    @BeforeEach
    void fixtures() throws Exception {
        jdbc.update("DELETE FROM ai_conversation");
        jdbc.update("DELETE FROM ai_workflow_version WHERE version > 1");
        jdbc.update("UPDATE ai_workflow_version SET status='PUBLISHED' WHERE version=1");
        when(scopes.current()).thenReturn(new DataScopeService.Scope(1L, "ALL", null, List.of(), true));
        when(vectors.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("PRIVATE_RETRIEVED_BODY_SENTINEL", Map.of("source", "process-guide.md", "scope", "PUBLIC", "embeddingModel", "bge-m3:1024"))));
        when(graph.search(anyString(), anyLong())).thenReturn(AiKnowledgeGraphService.GraphContext.noMatch("未匹配已审核关系"));
        when(local.isConfigured()).thenReturn(true);
        when(local.model()).thenReturn("fixture-local");
        doAnswer(call -> { Consumer<String> sink = call.getArgument(3); sink.accept("应再次质检"); sink.accept("，见[来源1]。"); return null; })
                .when(local).stream(anyString(), anyString(), anyInt(), any());
    }
    @AfterEach void clearContext() { BaseContext.removeAll(); }

    @Test
    void persistsAllModesAndIsolatesOwnersAndCascadesDeletion() throws Exception {
        for (String mode : List.of("RAG", "GRAPHRAG", "FUSED")) {
            var created = conversations.create(1L, mode);
            var loaded = conversations.get(1L, created.getConversationId());
            assertEquals(mode, loaded.getRetrievalMode());
            assertNotNull(loaded.getWorkflowDefinition());
            assertThrows(IllegalArgumentException.class, () -> conversations.get(2L, created.getConversationId()));
            assertThrows(IllegalArgumentException.class, () -> conversations.rename(2L, created.getConversationId(), "other"));
            assertThrows(IllegalArgumentException.class, () -> conversations.delete(2L, created.getConversationId()));
        }
        assertEquals(3, conversations.list(1L).size());
        assertTrue(conversations.list(2L).isEmpty());
        var id = conversations.list(1L).stream().filter(c -> "RAG".equals(c.getRetrievalMode())).findFirst().orElseThrow().getConversationId();
        var result = ask(id, "cascade", null, null);
        assertFalse(result.getRunSteps().isEmpty());
        conversations.rename(1L, id, "返工复检知识");
        assertEquals("返工复检知识", conversations.get(1L, id).getTitle());
        conversations.delete(1L, id);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ai_conversation_message WHERE conversation_id=?", Integer.class, id));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ai_workflow_run_step WHERE conversation_id=?", Integer.class, id));
    }

    @Test
    void streamsActualStepsAndDeltasThenPersistsOnlyReferencesWithoutMesWrites() throws Exception {
        var id = conversations.create(1L, "RAG").getConversationId();
        Map<String, Long> before = businessCounts();
        List<AiWorkflowRunStepVO> events = new ArrayList<>(); List<String> deltas = new ArrayList<>();
        var result = ask(id, "stream", events::add, deltas::add);
        assertEquals("COMPLETED", result.getStatus());
        assertEquals("应再次质检，见[来源1]。", result.getContent());
        assertEquals(2, deltas.size());
        var retrieval = result.getRunSteps().stream().filter(s -> "RAG_RETRIEVE".equals(s.getStepCode())).findFirst().orElseThrow();
        assertEquals(1, retrieval.getResultCount()); assertNotNull(retrieval.getStartedAt()); assertNotNull(retrieval.getFinishedAt());
        assertTrue(retrieval.getDurationMs() >= 0); assertTrue(retrieval.getSourceRefs().get(0).contains("process-guide.md"));
        assertEquals(result.getRunSteps().size() * 2, events.size());
        assertEquals("RUNNING", events.get(0).getStatus()); assertEquals("COMPLETED", events.get(1).getStatus());
        var restored = conversations.get(1L, id).getMessages();
        assertEquals(2, restored.size()); assertEquals(result.getContent(), restored.get(1).getContent());
        assertEquals(result.getRunSteps().size(), restored.get(1).getRunSteps().size());
        assertFalse(jdbc.queryForObject("SELECT CONCAT(COALESCE(sources_json,''),COALESCE(graph_json,'')) FROM ai_conversation_message WHERE message_id=?", String.class, result.getMessageId()).contains("PRIVATE_RETRIEVED_BODY_SENTINEL"));
        assertEquals(before, businessCounts());
    }

    @Test
    void idempotencyReplaysSavedAnswerAndRejectsChangedQuestion() throws Exception {
        var id = conversations.create(1L, "RAG").getConversationId();
        var first = ask(id, "same", null, null); var second = ask(id, "same", null, null);
        assertEquals(first.getMessageId(), second.getMessageId());
        assertEquals(2, conversations.get(1L, id).getMessages().size());
        verify(local, times(1)).complete(anyString(), anyString(), anyInt());
        var changed = request(); changed.setQuestion("不同的问题");
        assertThrows(IllegalArgumentException.class, () -> conversations.ask(1L, id, "same", changed, null, null, null));
    }

    @Test
    void draftIsolationPublicationRollbackAndActualConnections() throws Exception {
        var old = conversations.create(1L, "FUSED");
        var definition = AiWorkflowGraph.defaults("FUSED");
        // Reverse the two retrieval stages using edges; array order is intentionally unchanged.
        definition.setEdges(List.of(List.of("start","permission_guard"),List.of("permission_guard","intent_route"),
                List.of("intent_route","mes_read"),List.of("mes_read","graphrag_retrieve"),List.of("graphrag_retrieve","rag_retrieve"),
                List.of("rag_retrieve","llm_generate"),List.of("llm_generate","citation_validate"),List.of("citation_validate","end")));
        var draft = workflows.saveDraft("融合分析", "FUSED", definition, 1L);
        assertEquals(old.getWorkflowVersionId(), workflows.getPublished("FUSED").getWorkflowVersionId());
        assertThrows(IllegalArgumentException.class, () -> workflows.executionPlan(draft.getWorkflowVersionId(), "FUSED"));
        var published = workflows.publish(draft.getWorkflowVersionId());
        var fresh = conversations.create(1L, "FUSED"); assertEquals(published.getWorkflowVersionId(), fresh.getWorkflowVersionId());
        assertEquals(old.getWorkflowVersionId(), conversations.get(1L, old.getConversationId()).getWorkflowVersionId());
        var answer = ask(fresh.getConversationId(), "order", null, null);
        var stages = answer.getRunSteps().stream().map(AiWorkflowRunStepVO::getStepCode).toList();
        assertTrue(stages.indexOf("GRAPHRAG_RETRIEVE") < stages.indexOf("RAG_RETRIEVE"));
        var prior = workflows.executionPlan(old.getWorkflowVersionId(), "FUSED").stream().map(AiWorkflowNodeVO::getType).toList();
        assertTrue(prior.indexOf("RAG_RETRIEVE") < prior.indexOf("GRAPHRAG_RETRIEVE"));
        var restored = workflows.restore(old.getWorkflowVersionId(), 1L); assertEquals("DRAFT", restored.getStatus());
        assertEquals(published.getWorkflowVersionId(), workflows.getPublished("FUSED").getWorkflowVersionId());
        workflows.publish(restored.getWorkflowVersionId());
        assertEquals(prior, workflows.executionPlan(restored.getWorkflowVersionId(), "FUSED").stream().map(AiWorkflowNodeVO::getType).toList());
    }

    @Test
    void migrationRepairsAnAlreadyPublishedPermissionBypassWithoutEditingItInPlace() throws Exception {
        jdbc.update("UPDATE ai_workflow_version SET definition_json=JSON_SET(definition_json,'$.edges',"
                + "JSON_ARRAY(JSON_ARRAY('start','route'),JSON_ARRAY('route','guard'),JSON_ARRAY('guard','mes'),"
                + "JSON_ARRAY('mes','rag'),JSON_ARRAY('rag','llm'),JSON_ARRAY('llm','cite'),JSON_ARRAY('cite','end'))) "
                + "WHERE retrieval_mode='RAG' AND version=1");
        long originalId = jdbc.queryForObject("SELECT workflow_version_id FROM ai_workflow_version WHERE retrieval_mode='RAG' AND version=1", Long.class);
        executeSql("sql/patch_ai_workbench_v2.sql");
        var repaired = workflows.getPublished("RAG");
        assertEquals(2, repaired.getVersion());
        var ordered = workflows.executionPlan(repaired.getWorkflowVersionId(), "RAG").stream().map(AiWorkflowNodeVO::getType).toList();
        assertTrue(ordered.indexOf("PERMISSION_GUARD") < ordered.indexOf("INTENT_ROUTE"));
        assertEquals("ARCHIVED", jdbc.queryForObject("SELECT status FROM ai_workflow_version WHERE workflow_version_id=?", String.class, originalId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ai_workflow_version WHERE retrieval_mode='RAG' AND version=2 AND status='PUBLISHED'", Integer.class));
    }

    @Test
    void unavailableGraphAndNoMatchesAreVisibleAndNeverCallModel() throws Exception {
        var id = conversations.create(1L, "GRAPHRAG").getConversationId();
        when(graph.search(anyString(), anyLong())).thenReturn(AiKnowledgeGraphService.GraphContext.unavailable("UNAVAILABLE", "Neo4j 暂不可用"));
        var unavailable = ask(id, "unavailable", null, null);
        assertEquals("FAILED", unavailable.getStatus());
        assertTrue(unavailable.getRunSteps().stream().anyMatch(s -> s.getStatus().equals("UNAVAILABLE")));
        when(graph.search(anyString(), anyLong())).thenReturn(AiKnowledgeGraphService.GraphContext.noMatch("未匹配已审核关系"));
        var empty = ask(id, "empty", null, null); assertEquals("NO_EVIDENCE", empty.getStatus());
        verify(local, never()).stream(anyString(), anyString(), anyInt(), any());
        assertEquals(4, conversations.get(1L, id).getMessages().size());
    }

    @Test
    void authenticatedHttpStreamDeliversAndPersistsCompletion() throws Exception {
        var client = java.net.http.HttpClient.newHttpClient();
        var login = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/admin/user/login"))
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"admin\",\"password\":\"Demo@123456\"}")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        var loginJson = json.readTree(login.body()); assertEquals(1, loginJson.path("code").asInt(), login.body());
        String token = loginJson.path("data").path("accessToken").asText();
        var id = conversations.create(1L, "RAG").getConversationId();
        var response = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/admin/ai/conversations/" + id + "/messages/stream"))
                .header("token", token).header("Content-Type", "application/json").header("Idempotency-Key", "http-stream")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(json.writeValueAsString(request()))).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.body().contains("event:accepted"), response.body());
        assertTrue(response.body().contains("event:step"), response.body());
        assertTrue(response.body().contains("event:delta"), response.body());
        assertTrue(response.body().contains("event:completed"), response.body());
        assertEquals(2, conversations.get(1L, id).getMessages().size());
        assertEquals("COMPLETED", conversations.get(1L, id).getMessages().get(1).getStatus());
    }

    @Test
    void rejectsConcurrentQuestionsWhileFirstGenerationIsRunning() throws Exception {
        var id = conversations.create(1L, "RAG").getConversationId();
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        doAnswer(call -> { entered.countDown(); assertTrue(release.await(10, TimeUnit.SECONDS)); Consumer<String> sink = call.getArgument(3); sink.accept("回答[来源1]"); return null; })
                .when(local).stream(anyString(), anyString(), anyInt(), any());
        var executor = Executors.newSingleThreadExecutor();
        try {
            var first = executor.submit(() -> ask(id, "concurrent-1", null, ignored -> {}));
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            assertThrows(IllegalStateException.class, () -> ask(id, "concurrent-2", null, null));
            assertThrows(IllegalStateException.class, () -> ask(id, "concurrent-1", null, null));
            release.countDown(); assertEquals("COMPLETED", first.get(10, TimeUnit.SECONDS).getStatus());
            assertEquals(2, conversations.get(1L, id).getMessages().size());
        } finally { release.countDown(); executor.shutdownNow(); }
    }

    private AiConversationMessageVO ask(Long id, String key, Consumer<AiWorkflowRunStepVO> steps, Consumer<String> deltas) {
        return conversations.ask(1L, id, key, request(), steps, deltas, null);
    }
    private AiQueryDTO request() {
        var request = new AiQueryDTO(); request.setQuestion("请依据知识库说明返工复检流程"); request.setProvider(AiQueryDTO.Provider.LOCAL); return request;
    }
    private Map<String, Long> businessCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String table : List.of("pro_work_order", "pro_work_process", "qms_inspection", "wms_inventory", "eqm_repair_order", "andon_alert"))
            counts.put(table, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class));
        return counts;
    }
}
