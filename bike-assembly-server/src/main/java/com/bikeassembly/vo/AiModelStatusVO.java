package com.bikeassembly.vo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AiModelStatusVO {
    private boolean available;
    private String message;
    private String embeddingModel;
    private String cloudModel;
    private boolean cloudConfigured;
    private int embeddingDimensions;
    private String localChatModel;
    private boolean localChatConfigured;
    private boolean localChatAvailable;
    private String localChatMessage;
    private boolean pgvectorEnabled;
    private boolean pgvectorAvailable;
    private int pgvectorDocumentCount;
    private int pgvectorChunkCount;
    private String pgvectorMessage;
    private boolean neo4jEnabled;
    private boolean neo4jAvailable;
    private long neo4jEntityCount;
    private long neo4jRelationCount;
    private String neo4jMessage;
}
