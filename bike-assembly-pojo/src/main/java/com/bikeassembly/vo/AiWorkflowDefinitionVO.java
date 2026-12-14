package com.bikeassembly.vo;

import lombok.Data;

import java.util.List;

@Data
public class AiWorkflowDefinitionVO {
    private List<AiWorkflowNodeVO> nodes;
    private List<List<String>> edges;
}
