package com.bikeassembly.service;

import com.bikeassembly.mapper.AiWorkflowRunStepMapper;
import com.bikeassembly.mapper.AiWorkflowVersionMapper;
import com.bikeassembly.vo.AiWorkflowDefinitionVO;
import com.bikeassembly.vo.AiWorkflowNodeVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class AiWorkflowServiceTest {
    private AiWorkflowService service;

    @BeforeEach
    void setUp() {
        service = new AiWorkflowService(mock(AiWorkflowVersionMapper.class),
                mock(AiWorkflowRunStepMapper.class), new ObjectMapper());
    }

    @Test
    void acceptsPermissionFirstRagFlow() {
        assertTrue(service.validate(flow(List.of("START", "INTENT_ROUTE", "PERMISSION_GUARD", "MES_READ",
                "RAG_RETRIEVE", "LLM_GENERATE", "CITATION_VALIDATE", "END")), "RAG").isEmpty());
    }

    @Test
    void rejectsPermissionBypassBranch() {
        AiWorkflowDefinitionVO definition = flow(List.of("START", "INTENT_ROUTE", "PERMISSION_GUARD", "MES_READ",
                "RAG_RETRIEVE", "LLM_GENERATE", "CITATION_VALIDATE", "END"));
        definition.getEdges().add(List.of("route", "mes"));

        assertTrue(service.validate(definition, "RAG").stream().anyMatch(error -> error.contains("不能被分支绕过")));
    }

    @Test
    void rejectsPermissionGuardAfterRetrieval() {
        AiWorkflowDefinitionVO definition = flow(List.of("START", "INTENT_ROUTE", "MES_READ", "RAG_RETRIEVE",
                "PERMISSION_GUARD", "LLM_GENERATE", "CITATION_VALIDATE", "END"));

        assertTrue(service.validate(definition, "RAG").stream().anyMatch(error -> error.contains("权限校验必须先于")));
    }

    @Test
    void rejectsConfigsThatWouldBeIgnoredAtRuntime() {
        AiWorkflowDefinitionVO definition = flow(List.of("START", "INTENT_ROUTE", "PERMISSION_GUARD", "MES_READ",
                "RAG_RETRIEVE", "LLM_GENERATE", "CITATION_VALIDATE", "END"));
        definition.getNodes().get(3).setConfig(Map.of("table", "user_supplied"));

        assertTrue(service.validate(definition, "RAG").stream().anyMatch(error -> error.contains("不接受自定义执行参数")));
    }

    @Test
    void acceptsActualRetrievalBranchesAndJoins() {
        var graph = AiWorkflowGraph.defaults("FUSED");
        graph.setEdges(List.of(List.of("start", "permission_guard"), List.of("permission_guard", "intent_route"),
                List.of("intent_route", "rag_retrieve"), List.of("intent_route", "graphrag_retrieve"),
                List.of("intent_route", "mes_read"), List.of("mes_read", "llm_generate"),
                List.of("rag_retrieve", "llm_generate"), List.of("graphrag_retrieve", "llm_generate"),
                List.of("llm_generate", "citation_validate"), List.of("citation_validate", "end")));
        assertEquals(List.of(), service.validate(graph, "FUSED"));
        var ordered = AiWorkflowGraph.topological(graph).stream().map(AiWorkflowNodeVO::getType).toList();
        assertTrue(ordered.indexOf("LLM_GENERATE") > ordered.indexOf("GRAPHRAG_RETRIEVE"));
        assertTrue(ordered.indexOf("LLM_GENERATE") > ordered.indexOf("MES_READ"));
    }

    @Test
    void validatesCyclesMissingNodesDeadEndsAndDuplicateTypes() {
        var cycle = AiWorkflowGraph.defaults("RAG");
        cycle.getEdges().add(List.of("rag_retrieve", "mes_read"));
        assertTrue(service.validate(cycle, "RAG").stream().anyMatch(e -> e.contains("循环")));
        for (String required : List.of("START", "END", "PERMISSION_GUARD")) {
            var missing = AiWorkflowGraph.defaults("RAG");
            missing.setNodes(missing.getNodes().stream().filter(n -> !required.equals(n.getType())).toList());
            assertFalse(service.validate(missing, "RAG").isEmpty());
        }
        var dead = AiWorkflowGraph.defaults("RAG");
        dead.getEdges().removeIf(e -> e.get(0).equals("rag_retrieve"));
        assertTrue(service.validate(dead, "RAG").stream().anyMatch(e -> e.contains("不可达") || e.contains("通向结束")));
        var duplicate = AiWorkflowGraph.defaults("RAG");
        duplicate.setNodes(new java.util.ArrayList<>(duplicate.getNodes()));
        var extra = new AiWorkflowNodeVO(); extra.setId("extra"); extra.setType("START"); duplicate.getNodes().add(extra);
        assertTrue(service.validate(duplicate, "RAG").stream().anyMatch(e -> e.contains("只能配置一次")));
    }

    @Test
    void rejectsGenerationAndCitationBypassAndWrongMode() {
        var flow = AiWorkflowGraph.defaults("RAG");
        flow.getEdges().add(List.of("permission_guard", "citation_validate"));
        assertFalse(service.validate(flow, "RAG").isEmpty());
        flow = AiWorkflowGraph.defaults("RAG");
        flow.getEdges().add(List.of("llm_generate", "end"));
        assertFalse(service.validate(flow, "RAG").isEmpty());
        assertFalse(service.validate(AiWorkflowGraph.defaults("RAG"), "FUSED").isEmpty());
    }

    private AiWorkflowDefinitionVO flow(List<String> types) {
        AiWorkflowDefinitionVO definition = new AiWorkflowDefinitionVO();
        definition.setNodes(java.util.stream.IntStream.range(0, types.size()).mapToObj(index -> {
            AiWorkflowNodeVO node = new AiWorkflowNodeVO();
            node.setId(id(types.get(index)));
            node.setType(types.get(index));
            return node;
        }).toList());
        definition.setEdges(new java.util.ArrayList<>(java.util.stream.IntStream.range(0, types.size() - 1)
                .mapToObj(index -> List.of(id(types.get(index)), id(types.get(index + 1)))).toList()));
        return definition;
    }

    private String id(String type) {
        return switch (type) {
            case "START" -> "start";
            case "INTENT_ROUTE" -> "route";
            case "PERMISSION_GUARD" -> "guard";
            case "MES_READ" -> "mes";
            case "RAG_RETRIEVE" -> "rag";
            case "GRAPHRAG_RETRIEVE" -> "graph";
            case "LLM_GENERATE" -> "llm";
            case "CITATION_VALIDATE" -> "cite";
            case "END" -> "end";
            default -> type.toLowerCase();
        };
    }
}
