package com.bikeassembly.service;

import com.bikeassembly.vo.AiWorkflowDefinitionVO;
import com.bikeassembly.vo.AiWorkflowNodeVO;
import java.util.*;

/** Bounded DAG: branches execute in stable topological order, joins wait for every predecessor. */
public final class AiWorkflowGraph {
    private AiWorkflowGraph() {}
    public static final Set<String> TYPES = Set.of("START", "PERMISSION_GUARD", "INTENT_ROUTE",
            "MES_READ", "RAG_RETRIEVE", "GRAPHRAG_RETRIEVE", "LLM_GENERATE", "CITATION_VALIDATE", "END");
    private static final Set<String> READS = Set.of("MES_READ", "RAG_RETRIEVE", "GRAPHRAG_RETRIEVE");

    public static String mode(String value) {
        String mode = value == null ? "RAG" : value.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("RAG", "GRAPHRAG", "FUSED").contains(mode)) throw new IllegalArgumentException("不支持的检索模式");
        return mode;
    }

    public static List<String> validate(AiWorkflowDefinitionVO flow, String selectedMode) {
        List<String> errors = new ArrayList<>();
        String mode;
        try { mode = mode(selectedMode); } catch (IllegalArgumentException e) { return List.of(e.getMessage()); }
        if (flow == null || flow.getNodes() == null || flow.getEdges() == null) return List.of("流程节点和连线不能为空");
        if (flow.getNodes().size() > 12 || flow.getEdges().size() > 32) return List.of("流程最多 12 个节点、32 条连线");
        Map<String, AiWorkflowNodeVO> nodes = new LinkedHashMap<>();
        Set<String> types = new HashSet<>();
        for (AiWorkflowNodeVO node : flow.getNodes()) {
            if (node == null || node.getId() == null || !node.getId().matches("[A-Za-z0-9_-]{1,64}")) {
                errors.add("节点 ID 必须由 1–64 个字母、数字、短横线或下划线组成"); continue;
            }
            if (nodes.putIfAbsent(node.getId(), node) != null) errors.add("节点 ID 重复：" + node.getId());
            if (node.getType() == null || !TYPES.contains(node.getType())) errors.add("不支持的节点类型：" + node.getType());
            else if (!types.add(node.getType())) errors.add("每种节点类型只能配置一次：" + node.getType());
            if (node.getConfig() != null && !node.getConfig().isEmpty()) errors.add("当前节点不接受自定义执行参数：" + node.getId());
            if (node.getPosition() != null && (node.getPosition().size() != 2
                    || !node.getPosition().keySet().equals(Set.of("x", "y"))
                    || node.getPosition().values().stream().anyMatch(v -> v == null || !Double.isFinite(v) || v < 0 || v > 6000))) {
                errors.add("画布坐标必须是 0–6000 范围内的 x、y");
            }
        }
        for (String type : List.of("START", "PERMISSION_GUARD", "LLM_GENERATE", "CITATION_VALIDATE", "END")) {
            if (!types.contains(type)) errors.add("缺少必需节点：" + type);
        }
        if (!"GRAPHRAG".equals(mode) && !types.contains("RAG_RETRIEVE")) errors.add("该模式必须包含 RAG 检索节点");
        if (!"RAG".equals(mode) && !types.contains("GRAPHRAG_RETRIEVE")) errors.add("该模式必须包含 GraphRAG 检索节点");
        if ("RAG".equals(mode) && types.contains("GRAPHRAG_RETRIEVE")) errors.add("RAG 模式不能包含图谱检索");
        if ("GRAPHRAG".equals(mode) && types.contains("RAG_RETRIEVE")) errors.add("GraphRAG 模式不能包含文档检索");
        Map<String, List<String>> next = new LinkedHashMap<>();
        Map<String, Integer> incoming = new HashMap<>();
        Set<List<String>> unique = new HashSet<>();
        for (List<String> edge : flow.getEdges()) {
            if (edge == null || edge.size() != 2 || !nodes.containsKey(edge.get(0)) || !nodes.containsKey(edge.get(1))) {
                errors.add("存在指向不存在节点的连线"); continue;
            }
            if (!unique.add(edge)) errors.add("存在重复连线");
            if (edge.get(0).equals(edge.get(1))) errors.add("节点不能连接自身");
            next.computeIfAbsent(edge.get(0), ignored -> new ArrayList<>()).add(edge.get(1));
            incoming.merge(edge.get(1), 1, Integer::sum);
        }
        if (!errors.isEmpty()) return errors.stream().distinct().toList();
        String start = idOf(nodes, "START"), end = idOf(nodes, "END");
        String guard = idOf(nodes, "PERMISSION_GUARD"), llm = idOf(nodes, "LLM_GENERATE"), cite = idOf(nodes, "CITATION_VALIDATE");
        if (incoming.containsKey(start)) errors.add("开始节点不能有入边");
        if (!next.getOrDefault(end, List.of()).isEmpty()) errors.add("结束节点不能有出边");
        if (topological(flow).size() != nodes.size()) errors.add("流程不能包含循环");
        Set<String> reachable = reachable(start, next, null);
        if (reachable.size() != nodes.size()) errors.add("存在从开始节点不可达的节点");
        for (AiWorkflowNodeVO node : nodes.values()) {
            String id = node.getId(), type = node.getType();
            if (!reachable(id, next, null).contains(end)) errors.add("节点没有通向结束节点的路径：" + id);
            if ((READS.contains(type) || "LLM_GENERATE".equals(type)) && reachable(start, next, guard).contains(id)) {
                errors.add("权限校验必须先于检索和生成，且不能被分支绕过");
            }
            if (READS.contains(type) && !reachable(id, next, null).contains(llm)) errors.add("所有检索分支必须汇合到模型生成");
            if (("INTENT_ROUTE".equals(type) || READS.contains(type)) && reachable(llm, next, null).contains(id)) {
                errors.add("路由与检索必须位于模型生成之前");
            }
            if ("INTENT_ROUTE".equals(type) && nodes.values().stream().filter(n -> READS.contains(n.getType()))
                    .anyMatch(n -> reachable(n.getId(), next, null).contains(id))) errors.add("意图路由必须先于检索");
        }
        if (!reachable(llm, next, null).contains(cite) || reachable(start, next, llm).contains(cite)) errors.add("引用校验必须位于模型生成之后");
        if (reachable(start, next, cite).contains(end)) errors.add("所有输出路径必须经过引用校验");
        return errors.stream().distinct().toList();
    }

    public static List<AiWorkflowNodeVO> topological(AiWorkflowDefinitionVO flow) {
        Map<String, AiWorkflowNodeVO> nodes = new LinkedHashMap<>();
        flow.getNodes().forEach(n -> nodes.put(n.getId(), n));
        Map<String, Integer> degree = new LinkedHashMap<>();
        nodes.keySet().forEach(id -> degree.put(id, 0));
        Map<String, List<String>> next = new HashMap<>();
        flow.getEdges().forEach(e -> {
            degree.merge(e.get(1), 1, Integer::sum);
            next.computeIfAbsent(e.get(0), ignored -> new ArrayList<>()).add(e.get(1));
        });
        ArrayDeque<String> ready = new ArrayDeque<>();
        degree.forEach((id, d) -> { if (d == 0) ready.add(id); });
        List<AiWorkflowNodeVO> ordered = new ArrayList<>();
        while (!ready.isEmpty()) {
            String id = ready.removeFirst(); ordered.add(nodes.get(id));
            for (String child : next.getOrDefault(id, List.of())) if (degree.merge(child, -1, Integer::sum) == 0) ready.add(child);
        }
        return ordered;
    }

    private static String idOf(Map<String, AiWorkflowNodeVO> nodes, String type) {
        return nodes.values().stream().filter(n -> type.equals(n.getType())).findFirst().orElseThrow().getId();
    }
    private static Set<String> reachable(String start, Map<String, List<String>> next, String blocked) {
        Set<String> seen = new HashSet<>(); ArrayDeque<String> queue = new ArrayDeque<>();
        if (!Objects.equals(start, blocked)) queue.add(start);
        while (!queue.isEmpty()) {
            String id = queue.removeFirst(); if (!seen.add(id)) continue;
            for (String child : next.getOrDefault(id, List.of())) if (!Objects.equals(child, blocked)) queue.add(child);
        }
        return seen;
    }

    public static AiWorkflowDefinitionVO defaults(String value) {
        String mode = mode(value);
        List<String> types = new ArrayList<>(List.of("START", "PERMISSION_GUARD", "INTENT_ROUTE", "MES_READ"));
        if (!"GRAPHRAG".equals(mode)) types.add("RAG_RETRIEVE");
        if (!"RAG".equals(mode)) types.add("GRAPHRAG_RETRIEVE");
        types.addAll(List.of("LLM_GENERATE", "CITATION_VALIDATE", "END"));
        AiWorkflowDefinitionVO definition = new AiWorkflowDefinitionVO();
        definition.setNodes(types.stream().map(type -> {
            AiWorkflowNodeVO node = new AiWorkflowNodeVO(); node.setId(type.toLowerCase(Locale.ROOT)); node.setType(type); return node;
        }).toList());
        List<List<String>> edges = new ArrayList<>();
        for (int i = 0; i < types.size() - 1; i++) edges.add(List.of(types.get(i).toLowerCase(Locale.ROOT), types.get(i + 1).toLowerCase(Locale.ROOT)));
        definition.setEdges(edges); return definition;
    }
}
