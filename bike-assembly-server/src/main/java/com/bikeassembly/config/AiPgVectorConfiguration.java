package com.bikeassembly.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;


/**
 * PGVector 使用独立 PostgreSQL 数据源，避免把 MySQL MES 数据源误传给向量库。
 * Spring AI 自带的 PGVector 自动配置被排除，确保该配置只在显式开关打开时生效。
 */
@Configuration
@ConditionalOnProperty(prefix = "ai.pgvector", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(AiPgVectorProperties.class)
@Import(PgVectorDataSourceConfiguration.class)
public class AiPgVectorConfiguration {

    @Bean
    @ConditionalOnMissingBean(VectorStore.class)
    public VectorStore aiPgVectorStore(
            @Qualifier("aiPgVectorJdbcTemplate") JdbcTemplate jdbcTemplate,
            EmbeddingModel embeddingModel,
            AiPgVectorProperties properties) {
        if (properties.getDimensions() <= 0) {
            throw new IllegalStateException("PGVector 维度必须大于 0，请配置 AI_PGVECTOR_DIMENSIONS");
        }
        return PgVectorStore.builder(jdbcTemplate, embeddingModel)
                .schemaName(properties.getSchemaName())
                .vectorTableName(properties.getTableName())
                .idType(properties.getIdType())
                // Spring AI 1.0.0-M6 validates before running initializeSchema.
                .vectorTableValidationsEnabled(
                        properties.isSchemaValidation() && !properties.isInitializeSchema())
                .dimensions(properties.getDimensions())
                .distanceType(properties.getDistanceType())
                .removeExistingVectorStoreTable(properties.isRemoveExistingVectorStoreTable())
                .indexType(properties.getIndexType())
                .initializeSchema(properties.isInitializeSchema())
                .maxDocumentBatchSize(properties.getMaxDocumentBatchSize())
                .build();
    }
}
