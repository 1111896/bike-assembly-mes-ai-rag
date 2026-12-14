package com.bikeassembly.service;

import com.bikeassembly.AbstractMySqlContainerIntegrationTest;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.*;
import com.bikeassembly.vo.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Real MySQL queue claims, approval locks, optimistic versions and transaction boundaries. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"ai.tasks.initial-delay-ms=600000", "ai.tasks.dispatch-delay-ms=600000"})
@ActiveProfiles("test")
class AiTaskIntegrationTest extends AbstractMySqlContainerIntegrationTest {
    @Autowired AiTaskService tasks;
    @Autowired AiTaskActionService actions;
    @Autowired AiConversationService conversations;
    @Autowired AiTaskAccessService access;
    @Autowired PermissionService permissions;
    @Autowired JdbcTemplate jdbc;
    @Autowired AiPlanService plans;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper json;
    @org.springframework.boot.test.web.server.LocalServerPort int port;
    @MockBean AiQueryService query;
    @MockBean DataScopeService scopes;
    @MockBean(name = "aiTaskExecutor") java.util.concurrent.Executor executor;
    List<Runnable> jobs;

    @BeforeAll static void planSchema() throws Exception {
        executeSql("sql/patch_ai_reliability_v1.sql");
        executeSql("sql/patch_ai_permissions_v1.sql");
        executeSql("sql/patch_ai_tasks.sql");
    }

    @BeforeEach void setup() {
        BaseContext.setCurrentId(1L); BaseContext.setCurrentClientType("admin");
        jdbc.update("DELETE FROM ai_task_action"); jdbc.update("DELETE FROM ai_task"); jdbc.update("DELETE FROM ai_workspace");
        jdbc.update("DELETE FROM ai_conversation"); jdbc.update("DELETE FROM pro_work_order");
        permissions.evictAllCache();
        var all = new DataScopeService.Scope(1L, "ALL", null, List.of(), true);
        when(scopes.resolve(1L)).thenReturn(all); when(scopes.current()).thenReturn(all);
        jobs = new ArrayList<>(); doAnswer(call -> { jobs.add(call.getArgument(0)); return null; }).when(executor).execute(any());
        when(query.ask(any(), any(), any())).thenAnswer(call -> {
            Consumer<AiWorkflowRunStepVO> step = call.getArgument(1); Consumer<String> delta = call.getArgument(2);
            step.accept(AiWorkflowRunStepVO.builder().nodeId("rag").stepCode("RAG_RETRIEVE").stepName("检索资料").status("COMPLETED").sourceRefs(List.of("guide.md")).build());
            delta.accept("已核实的分析[来源1]");
            return AiQueryVO.builder().status("COMPLETED").available(true).answer("已核实的分析[来源1]")
                    .sources(List.of("guide.md")).graphNodes(List.of()).graphEdges(List.of()).runSteps(List.of()).build();
        });
    }
    @AfterEach void cleanup() { BaseContext.removeAll(); }
    private AiTaskRequest request() { var r = new AiTaskRequest(); r.setTitle("质量异常分析"); r.setQuestion("分析质量异常并给出依据"); return r; }
    private AiTaskVO complete() {
        var task = tasks.create(1L, UUID.randomUUID().toString(), request()); tasks.dispatch(); assertEquals(1, jobs.size()); jobs.remove(0).run();
        BaseContext.setCurrentId(1L); return tasks.get(1L, task.getTaskId());
    }
    @Test void persistsContextPinsWorkflowAndReplaysExactlyOnce() {
        var space = tasks.saveWorkspace(1L, null, "一号产线", "产品 A；关注返工"); var req = request(); req.setWorkspaceId(space.getWorkspaceId());
        var task = tasks.create(1L, "submission", req);
        tasks.saveWorkspace(1L, space.getWorkspaceId(), "已更新背景", "变更后的目标");
        // A changed context is a changed request, even when a client repeats its key.
        assertThrows(IllegalArgumentException.class, () -> tasks.create(1L, "submission", req));
        assertEquals("产品 A；关注返工", tasks.get(1L, task.getTaskId()).getContextSnapshot());
        var plain = tasks.create(1L, "plain", request());
        assertEquals(plain.getTaskId(), tasks.create(1L, "plain", request()).getTaskId());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM ai_task", Integer.class));
        assertNotNull(conversations.get(1L, task.getConversationId()).getWorkflowVersionId());
        assertThrows(IllegalArgumentException.class, () -> tasks.workspace(2L, space.getWorkspaceId()));
        assertThrows(IllegalArgumentException.class, () -> tasks.get(2L, task.getTaskId()));
    }
    @Test void claimsQueuedTaskOnceAndRestoresProgressArtifactsAndConversation() {
        var task = tasks.create(1L, "claim", request()); tasks.dispatch(); tasks.dispatch(); assertEquals(1, jobs.size());
        assertEquals("RUNNING", tasks.get(1L, task.getTaskId()).getStatus()); jobs.remove(0).run();
        BaseContext.setCurrentId(1L); var restored = tasks.get(1L, task.getTaskId());
        assertEquals("COMPLETED", restored.getStatus()); assertEquals("已核实的分析[来源1]", restored.getContent());
        assertEquals(1, restored.getSteps().size()); assertEquals(2, restored.getArtifacts().size());
        assertEquals(2, conversations.get(1L, task.getConversationId()).getMessages().size());
        assertThrows(IllegalArgumentException.class, () -> conversations.delete(1L, task.getConversationId()));
        assertNull(BaseContext.getIdempotencyKey());
    }
    @Test void cancellationWinsAgainstLateModelCompletionAndRetryKeepsParent() {
        var task = tasks.create(1L, "cancel", request()); tasks.dispatch();
        doAnswer(call -> {
            tasks.cancel(1L, task.getTaskId());
            return AiQueryVO.builder().status("COMPLETED").available(true).answer("迟到结果").sources(List.of("late.md"))
                    .graphNodes(List.of()).graphEdges(List.of()).runSteps(List.of()).build();
        }).when(query).ask(any(), any(), any());
        jobs.remove(0).run(); BaseContext.setCurrentId(1L);
        var cancelled = tasks.get(1L, task.getTaskId()); assertEquals("CANCELLED", cancelled.getStatus()); assertNull(cancelled.getContent()); assertTrue(cancelled.getArtifacts().isEmpty());
        var retried = tasks.retry(1L, task.getTaskId(), "retry"); assertEquals("QUEUED", retried.getStatus()); assertEquals(task.getTaskId(), retried.getParentTaskId());
        assertNotEquals(task.getConversationId(), retried.getConversationId());
        assertEquals(retried.getTaskId(), tasks.retry(1L, task.getTaskId(), "retry").getTaskId());
        assertEquals("CANCELLED", tasks.cancel(1L, retried.getTaskId()).getStatus());
    }
    @Test void rejectsCloudContextAndBlocksHistoryAfterScopeChanges() {
        var space = tasks.saveWorkspace(1L, null, "私有", "生产背景"); var req = request(); req.setWorkspaceId(space.getWorkspaceId()); req.setProvider(AiQueryDTO.Provider.CLOUD);
        assertThrows(IllegalArgumentException.class, () -> tasks.create(1L, "private", req));
        req.setProvider(AiQueryDTO.Provider.LOCAL); var task = tasks.create(1L, "private", req);
        var cloud = new AiQueryDTO(); cloud.setQuestion("继续"); cloud.setProvider(AiQueryDTO.Provider.CLOUD);
        assertThrows(RuntimeException.class, () -> conversations.ask(1L, task.getConversationId(), cloud));
        when(scopes.resolve(1L)).thenReturn(new DataScopeService.Scope(1L, "SELF", null, List.of(), false));
        assertTrue(tasks.list(1L).isEmpty()); assertTrue(conversations.list(1L).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> tasks.get(1L, task.getTaskId()));
        assertThrows(IllegalArgumentException.class, () -> conversations.get(1L, task.getConversationId()));
        tasks.dispatch(); jobs.remove(0).run();
        assertEquals("FAILED", jdbc.queryForObject("SELECT status FROM ai_task WHERE task_id=?", String.class, task.getTaskId()));
    }
    @Test void disabledAccountCannotExecuteQueuedTask() {
        var task = tasks.create(1L, "disabled", request()); tasks.dispatch();
        jdbc.update("UPDATE sys_user SET status='1' WHERE user_id=1");
        try { jobs.remove(0).run(); assertEquals("FAILED", jdbc.queryForObject("SELECT status FROM ai_task WHERE task_id=?", String.class, task.getTaskId())); verifyNoInteractions(query); }
        finally { jdbc.update("UPDATE sys_user SET status='0' WHERE user_id=1"); permissions.evictAllCache(); }
    }
    private long order() {
        jdbc.update("INSERT IGNORE INTO base_item(item_id,item_code,item_name,item_type,unit) VALUES (1,'AI-TEST-ITEM','测试成品','P','台')");
        jdbc.update("INSERT IGNORE INTO base_work_unit(unit_id,unit_code,unit_name,unit_type) VALUES (10,'AI-TEST-LINE','测试产线','L')");
        jdbc.update("INSERT INTO pro_work_order(work_order_no,item_id,plan_qty,unit,status,version,assignee_user_id,work_unit_id) VALUES ('AI-APPROVAL',1,10,'台','1',0,1,10)");
        return jdbc.queryForObject("SELECT work_order_id FROM pro_work_order WHERE work_order_no='AI-APPROVAL'", Long.class);
    }
    @Test void approvalChecksVersionAndDuplicateConfirmationNeverWritesTwice() {
        var task = complete(); long order = order(); BaseContext.setCurrentId(1L);
        var preview = actions.preview(1L, task.getTaskId(), "WORK_ORDER_PAUSE", order, "核对质量报告后暂停待检");
        assertEquals("1", jdbc.queryForObject("SELECT status FROM pro_work_order WHERE work_order_id=?", String.class, order));
        var confirmed = actions.confirm(1L, task.getTaskId(), preview.getActionId()); assertEquals("CONFIRMED", confirmed.getStatus());
        assertEquals(confirmed.getResultJson(), actions.confirm(1L, task.getTaskId(), preview.getActionId()).getResultJson());
        assertEquals("5", jdbc.queryForObject("SELECT status FROM pro_work_order WHERE work_order_id=?", String.class, order));
        assertEquals(1, jdbc.queryForObject("SELECT version FROM pro_work_order WHERE work_order_id=?", Integer.class, order));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM pro_status_transition_log WHERE entity_id=? AND entity_type='WORK_ORDER'", Integer.class, order));
        var resume = actions.preview(1L, task.getTaskId(), "WORK_ORDER_RESUME", order, "已完成复核");
        jdbc.update("UPDATE pro_work_order SET version=version+1 WHERE work_order_id=?", order);
        assertThrows(IllegalStateException.class, () -> actions.confirm(1L, task.getTaskId(), resume.getActionId()));
        assertEquals("5", jdbc.queryForObject("SELECT status FROM pro_work_order WHERE work_order_id=?", String.class, order));
    }
    @Test void scopeIsRevalidatedForEachBusinessTarget() {
        var self = new DataScopeService.Scope(1L, "SELF", null, List.of(), false); when(scopes.resolve(1L)).thenReturn(self); when(scopes.current()).thenReturn(self);
        var task = complete(); long order = order(); BaseContext.setCurrentId(1L);
        var preview = actions.preview(1L, task.getTaskId(), "WORK_ORDER_PAUSE", order, "核查后暂停");
        jdbc.update("UPDATE pro_work_order SET assignee_user_id=2 WHERE work_order_id=?", order);
        assertThrows(IllegalArgumentException.class, () -> actions.confirm(1L, task.getTaskId(), preview.getActionId()));
        assertThrows(IllegalArgumentException.class, () -> actions.preview(1L, task.getTaskId(), "WORK_ORDER_PAUSE", order, "越权操作"));
        assertEquals("1", jdbc.queryForObject("SELECT status FROM pro_work_order WHERE work_order_id=?", String.class, order));
    }

    @Test void planIsStoredAtomicallyAndExplicitAdoptionDoesNotModifyOrders() {
        var req = request(); req.setTaskType("PLAN"); req.setProvider(AiQueryDTO.Provider.CLOUD);
        long order = order();
        var task = tasks.create(1L, "plan", req); tasks.dispatch(); jobs.remove(0).run(); BaseContext.setCurrentId(1L);
        var ready = tasks.get(1L, task.getTaskId()); assertEquals("NEEDS_REVIEW", ready.getStatus()); assertNotNull(ready.getPlan());
        assertEquals("PENDING_CONFIRMATION", ready.getPlan().getStatus());
        assertEquals("NEEDS_REVIEW", tasks.cancel(1L, task.getTaskId()).getStatus());
        var preview = actions.preview(1L, task.getTaskId(), "PLAN_CONFIRM", null, "已核对工单与约束，仅采纳建议");
        assertTrue(preview.getImpact().contains("不自动调整"));
        actions.confirm(1L, task.getTaskId(), preview.getActionId());
        assertEquals("COMPLETED", tasks.get(1L, task.getTaskId()).getStatus());
        assertEquals("CONFIRMED_NO_AUTO_EXECUTION", tasks.get(1L, task.getTaskId()).getPlan().getStatus());
        assertEquals("1", jdbc.queryForObject("SELECT status FROM pro_work_order WHERE work_order_id=?", String.class, order));
        when(scopes.resolve(1L)).thenReturn(new DataScopeService.Scope(1L, "SELF", null, List.of(), false));
        assertThrows(IllegalArgumentException.class, () -> plans.get(ready.getPlan().getPlanId()));
    }

    @Test void cancelledPlanCannotPublishOrPersistLateSuggestion() {
        var req = request(); req.setTaskType("PLAN"); req.setProvider(AiQueryDTO.Provider.CLOUD);
        var task = tasks.create(1L, "cancel-plan", req); tasks.dispatch();
        doAnswer(call -> {
            tasks.cancel(1L, task.getTaskId());
            return AiQueryVO.builder().status("COMPLETED").available(true).answer("迟到建议").sources(List.of("late.md"))
                    .graphNodes(List.of()).graphEdges(List.of()).runSteps(List.of()).build();
        }).when(query).ask(any(), any(), any());
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM ai_plan_suggestion", Integer.class);
        jobs.remove(0).run(); BaseContext.setCurrentId(1L);
        assertEquals("CANCELLED", tasks.get(1L, task.getTaskId()).getStatus());
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM ai_plan_suggestion", Integer.class));
    }

    @Test void twoConcurrentConfirmationsProduceOneTransition() throws Exception {
        var task = complete(); long order = order(); BaseContext.setCurrentId(1L);
        var preview = actions.preview(1L, task.getTaskId(), "WORK_ORDER_PAUSE", order, "并发确认同一预览");
        var pool = Executors.newFixedThreadPool(2); var start = new CountDownLatch(1);
        Callable<String> confirm = () -> {
            start.await(); BaseContext.setCurrentId(1L); BaseContext.setCurrentClientType("admin");
            try { return actions.confirm(1L, task.getTaskId(), preview.getActionId()).getStatus(); }
            finally { BaseContext.removeAll(); }
        };
        try {
            var one = pool.submit(confirm); var two = pool.submit(confirm); start.countDown();
            assertEquals("CONFIRMED", one.get(20, TimeUnit.SECONDS)); assertEquals("CONFIRMED", two.get(20, TimeUnit.SECONDS));
            assertEquals(1, jdbc.queryForObject("SELECT version FROM pro_work_order WHERE work_order_id=?", Integer.class, order));
        } finally { pool.shutdownNow(); }
    }

    @Test void revokedBusinessPermissionRejectsConfirmationWithoutChangingOrder() {
        // A planner owns a task. Keep AI view, revoke only the business permission before confirmation.
        var scope = new DataScopeService.Scope(2L, "ALL", null, List.of(), true); when(scopes.resolve(2L)).thenReturn(scope);
        BaseContext.setCurrentId(2L); var task = tasks.create(2L, "planner", request());
        jdbc.update("UPDATE ai_task SET status='COMPLETED' WHERE task_id=?", task.getTaskId()); long order = order();
        var preview = actions.preview(2L, task.getTaskId(), "WORK_ORDER_PAUSE", order, "计划员核查");
        Long menu = jdbc.queryForObject("SELECT menu_id FROM sys_menu WHERE perms='admin:work-order:pause' LIMIT 1", Long.class);
        jdbc.update("DELETE FROM sys_role_menu WHERE role_id=2 AND menu_id=?", menu);
        try {
            assertThrows(IllegalArgumentException.class, () -> actions.confirm(2L, task.getTaskId(), preview.getActionId()));
            assertEquals("1", jdbc.queryForObject("SELECT status FROM pro_work_order WHERE work_order_id=?", String.class, order));
        } finally { jdbc.update("INSERT IGNORE INTO sys_role_menu(role_id,menu_id) VALUES (2,?)", menu); permissions.evictAllCache(); }
    }

    @Test void authenticatedHttpTaskSseReturnsDurableSnapshotAndUnknownTaskIsDenied() throws Exception {
        var client = java.net.http.HttpClient.newHttpClient();
        var login = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/admin/user/login"))
                .header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofString("{\"username\":\"admin\",\"password\":\"Demo@123456\"}")).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        String token = json.readTree(login.body()).path("data").path("token").asText();
        if (token.isBlank()) token = json.readTree(login.body()).path("data").path("accessToken").asText();
        assertFalse(token.isBlank(), login.body()); var task = complete();
        var response = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/admin/ai/tasks/" + task.getTaskId() + "/events"))
                .header("token", token).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode()); assertTrue(response.body().contains("event:snapshot")); assertTrue(response.body().contains(task.getTaskId()));
        assertTrue(response.body().contains("COMPLETED"));
        var denied = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/admin/ai/tasks/unknown/artifacts"))
                .header("token", token).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertFalse(json.readTree(denied.body()).path("code").asInt() == 1);
    }
}
