package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

@Data
@Builder
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
public class KnowledgeGraphEdgeVO implements Serializable {
    private String relationId;
    private String source;
    private String target;
    private String sourceName;
    private String targetName;
    private String type;
    private String documentSource;
    private String evidence;
    private String reviewStatus;
    private String scope;
}
