package com.bikeassembly.service;

import com.bikeassembly.vo.AiWorkflowNodeVO;
import com.bikeassembly.vo.AiWorkflowRunStepVO;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Request-local trace. Only the executor can report successful stages. No document bodies enter it. */
final class AiWorkflowRun {
    final List<AiWorkflowNodeVO> plan;
    private final List<AiWorkflowRunStepVO> steps = new ArrayList<>();
    private final Consumer<AiWorkflowRunStepVO> listener;

    AiWorkflowRun(List<AiWorkflowNodeVO> plan, Consumer<AiWorkflowRunStepVO> listener) {
        this.plan = plan; this.listener = listener;
    }

    <T> T execute(AiWorkflowNodeVO node, Supplier<T> action, java.util.function.Function<T, Outcome> describe) {
        LocalDateTime started = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        long nanos = System.nanoTime();
        AiWorkflowRunStepVO step = AiWorkflowRunStepVO.builder().nodeId(node.getId()).stepCode(node.getType())
                .stepName(name(node.getType())).status("RUNNING").startedAt(started).sourceRefs(List.of()).build();
        steps.add(step); emit(step);
        try {
            T value = action.get(); Outcome outcome = describe.apply(value);
            step.setStatus(outcome.status()); step.setResultCount(outcome.count()); step.setDetail(outcome.detail());
            step.setSourceRefs(outcome.refs() == null ? List.of() : List.copyOf(outcome.refs())); return value;
        } catch (RuntimeException e) {
            step.setStatus("FAILED"); step.setDetail("该节点执行失败，后续节点未执行"); throw e;
        } finally {
            step.setFinishedAt(LocalDateTime.now(ZoneId.of("Asia/Shanghai")));
            step.setDurationMs(Math.max(0, (System.nanoTime() - nanos) / 1_000_000)); emit(step);
        }
    }

    List<AiWorkflowRunStepVO> steps() { return List.copyOf(steps); }
    void skipRemaining() {
        Set<String> seen = new HashSet<>(); steps.forEach(s -> seen.add(s.getNodeId()));
        for (AiWorkflowNodeVO node : plan) if (!seen.contains(node.getId())) {
            AiWorkflowRunStepVO skipped = AiWorkflowRunStepVO.builder().nodeId(node.getId()).stepCode(node.getType())
                    .stepName(name(node.getType())).status("SKIPPED").detail("前置节点失败，未执行").sourceRefs(List.of()).build();
            steps.add(skipped); emit(skipped);
        }
    }
    private void emit(AiWorkflowRunStepVO step) {
        if (listener != null) listener.accept(AiWorkflowRunStepVO.builder().nodeId(step.getNodeId()).stepCode(step.getStepCode())
                .stepName(step.getStepName()).status(step.getStatus()).resultCount(step.getResultCount()).detail(step.getDetail())
                .durationMs(step.getDurationMs()).startedAt(step.getStartedAt()).finishedAt(step.getFinishedAt()).sourceRefs(step.getSourceRefs()).build());
    }
    static Outcome ok(String detail) { return new Outcome("COMPLETED", null, detail, List.of()); }
    record Outcome(String status, Integer count, String detail, List<String> refs) {}
    private static String name(String type) {
        return switch (type) {
            case "START" -> "接收问题"; case "PERMISSION_GUARD" -> "权限校验"; case "INTENT_ROUTE" -> "意图路由";
            case "MES_READ" -> "只读 MES 查询"; case "RAG_RETRIEVE" -> "RAG 文档检索"; case "GRAPHRAG_RETRIEVE" -> "GraphRAG 关系检索";
            case "LLM_GENERATE" -> "模型生成"; case "CITATION_VALIDATE" -> "引用校验"; case "END" -> "返回结果"; default -> type;
        };
    }
}
