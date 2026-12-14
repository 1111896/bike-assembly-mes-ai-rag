package com.bikeassembly.vo;

import lombok.Data;

import java.util.Map;

@Data
public class AiWorkflowNodeVO {
    private String id;
    private String type;
    private Map<String, Object> config;
    private Map<String, Double> position;
}
