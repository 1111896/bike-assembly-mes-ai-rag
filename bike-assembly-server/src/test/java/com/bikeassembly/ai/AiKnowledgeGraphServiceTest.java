package com.bikeassembly.ai;

import com.bikeassembly.service.AiKnowledgeGraphService;
import com.bikeassembly.service.DataScopeService;
import com.bikeassembly.service.AiCloudClient;
import com.bikeassembly.service.AiLocalChatClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Result;
import org.neo4j.driver.Session;
import org.neo4j.driver.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

class AiKnowledgeGraphServiceTest {
    @Test
    void publicDocumentExtractionUsesTheAdminConfiguredLlm() throws Exception {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(cloud.complete(anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn("{\"entities\":[{\"name\":\"车轮安装\",\"type\":\"PROCESS\"}],\"relations\":[]}");
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, cloud, new ObjectMapper());

        JsonNode result = ReflectionTestUtils.invokeMethod(service, "extract", "公开工艺文档", "PUBLIC");

        assertEquals("车轮安装", result.path("entities").get(0).path("name").asText());
        verify(cloud).complete(anyString(), org.mockito.ArgumentMatchers.eq("公开工艺文档"),
                org.mockito.ArgumentMatchers.eq(300));
    }

    @Test
    void privateDocumentExtractionNeverFallsBackToCloud() throws Exception {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        AiCloudClient cloud = mock(AiCloudClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, cloud, new ObjectMapper());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "extract", "个人工艺文档", "PRIVATE"));

        verify(cloud, never()).complete(anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void privateDocumentExtractionUsesOnlyTheConfiguredLocalModel() throws Exception {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        AiCloudClient cloud = mock(AiCloudClient.class);
        AiLocalChatClient local = mock(AiLocalChatClient.class);
        when(cloud.isConfigured()).thenReturn(true);
        when(local.isConfigured()).thenReturn(true);
        when(local.complete(anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn("{\"entities\":[{\"name\":\"车架装配\",\"type\":\"PROCESS\"}],\"relations\":[]}");
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, cloud, local, new ObjectMapper());

        JsonNode result = ReflectionTestUtils.invokeMethod(service, "extract", "个人工艺文档", "PRIVATE");

        assertEquals("车架装配", result.path("entities").get(0).path("name").asText());
        verify(local).complete(anyString(), org.mockito.ArgumentMatchers.eq("个人工艺文档"),
                org.mockito.ArgumentMatchers.eq(500));
        verify(cloud, never()).complete(anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void searchUsesParameterizedQueryAndCurrentOwnerScope() {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        Driver driver = mock(Driver.class);
        Session session = mock(Session.class);
        Result result = mock(Result.class);
        when(driverProvider.getIfAvailable()).thenReturn(driver);
        when(driver.session()).thenReturn(session);
        when(session.run(anyString(), any(Value.class))).thenReturn(result);
        when(result.hasNext()).thenReturn(false);

        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, mock(com.bikeassembly.service.AiCloudClient.class), new ObjectMapper());
        ReflectionTestUtils.setField(service, "enabled", true);

        var context = service.search("装配工艺流程", 42L);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Value> parameters = ArgumentCaptor.forClass(Value.class);
        verify(session).run(query.capture(), parameters.capture());
        assertEquals("EMPTY", context.status());
        assertTrue(query.getValue().contains("a.ownerId = $ownerId"));
        assertTrue(query.getValue().contains("b.ownerId = $ownerId"));
        assertTrue(query.getValue().contains("r.ownerId = $ownerId"));
        assertTrue(query.getValue().contains("$scope = 'ALL'"));
        assertFalse(query.getValue().contains("42"));
        assertEquals(42L, parameters.getValue().get("ownerId").asLong());
        assertEquals("ALL", parameters.getValue().get("scope").asString());
        assertFalse(parameters.getValue().get("terms").asList(Value::asString).isEmpty());
    }

    @Test
    void disabledGraphSearchIsReportedAsUnavailableInsteadOfNoMatches() {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, mock(com.bikeassembly.service.AiCloudClient.class), new ObjectMapper());

        var context = service.search("装配工艺流程", 42L);

        assertEquals("DISABLED", context.status());
        assertTrue(context.message().contains("未启用"));
        assertTrue(context.nodes().isEmpty());
    }

    @Test
    void neo4jSearchFailureIsReportedSeparatelyFromAnEmptyResult() {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        Driver driver = mock(Driver.class);
        Session session = mock(Session.class);
        when(driverProvider.getIfAvailable()).thenReturn(driver);
        when(driver.session()).thenReturn(session);
        when(session.run(anyString(), any(Value.class))).thenThrow(new IllegalStateException("offline"));
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, mock(com.bikeassembly.service.AiCloudClient.class), new ObjectMapper());
        ReflectionTestUtils.setField(service, "enabled", true);

        var context = service.search("装配工艺流程", 42L);

        assertEquals("ERROR", context.status());
        assertTrue(context.message().contains("Neo4j 查询失败"));
        assertTrue(context.nodes().isEmpty());
    }

    @Test
    void unavailableReviewQueueIsNotReportedAsEmpty() {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, mock(com.bikeassembly.service.AiCloudClient.class), new ObjectMapper());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> service.pending(42L));
    }

    @Test
    void enabledGraphCleanupFailsWhenNeo4jDriverIsMissing() {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, mock(com.bikeassembly.service.AiCloudClient.class), new ObjectMapper());
        ReflectionTestUtils.setField(service, "enabled", true);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> service.deleteSource("docs/guide.md"));
    }

    @Test
    void graphSearchNormalizesInvalidScopeToAll() {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        Driver driver = mock(Driver.class);
        Session session = mock(Session.class);
        Result result = mock(Result.class);
        when(driverProvider.getIfAvailable()).thenReturn(driver);
        when(driver.session()).thenReturn(session);
        when(session.run(anyString(), any(Value.class))).thenReturn(result);
        when(result.hasNext()).thenReturn(false);
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, mock(com.bikeassembly.service.AiCloudClient.class), new ObjectMapper());
        ReflectionTestUtils.setField(service, "enabled", true);

        service.search("工序设备", 42L, "not-valid");

        ArgumentCaptor<Value> parameters = ArgumentCaptor.forClass(Value.class);
        verify(session).run(anyString(), parameters.capture());
        assertEquals("ALL", parameters.getValue().get("scope").asString());
    }

    @Test
    void liveMesRelationsUseCurrentDepartmentDataScope() {
        ObjectProvider<Driver> driverProvider = mock(ObjectProvider.class);
        Driver driver = mock(Driver.class);
        Session session = mock(Session.class);
        Result result = mock(Result.class);
        DataScopeService scopes = mock(DataScopeService.class);
        when(driverProvider.getIfAvailable()).thenReturn(driver);
        when(driver.session()).thenReturn(session);
        when(session.run(anyString(), any(Value.class))).thenReturn(result);
        when(result.hasNext()).thenReturn(false);
        when(scopes.resolve(42L)).thenReturn(
                new DataScopeService.Scope(42L, "DEPT", 7L, List.of(7L, 8L), false));
        AiKnowledgeGraphService service = new AiKnowledgeGraphService(
                driverProvider, mock(com.bikeassembly.service.AiCloudClient.class), new ObjectMapper());
        ReflectionTestUtils.setField(service, "enabled", true);
        ReflectionTestUtils.setField(service, "dataScopeService", scopes);

        service.search("工单路线", 42L);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Value> parameters = ArgumentCaptor.forClass(Value.class);
        verify(session).run(query.capture(), parameters.capture());
        assertTrue(query.getValue().contains("r.workUnitId IN $unitIds"));
        assertTrue(query.getValue().contains("r.assigneeUserId = $dataUserId"));
        assertEquals("DEPT", parameters.getValue().get("dataScopeName").asString());
        assertEquals(List.of(7L, 8L), parameters.getValue().get("unitIds").asList(Value::asLong));
        assertEquals(42L, parameters.getValue().get("dataUserId").asLong());
    }
}
