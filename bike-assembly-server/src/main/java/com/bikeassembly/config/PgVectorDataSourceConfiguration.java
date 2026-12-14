package com.bikeassembly.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;

/** Face vectors do not require a document EmbeddingModel or a running chat service. */
@Configuration
@ConditionalOnExpression("${ai.pgvector.enabled:false} or ${ai.face.vector-enabled:false}")
@EnableConfigurationProperties(AiPgVectorProperties.class)
public class PgVectorDataSourceConfiguration {
    @Bean(name = "mesDataSourceProperties")
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties mesDataSourceProperties() { return new DataSourceProperties(); }

    @Bean(name = "dataSource")
    @Primary
    public DataSource mesDataSource(@Qualifier("mesDataSourceProperties") DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().build();
    }

    @Bean(name = "aiPgVectorDataSource")
    public DataSource pgDataSource(AiPgVectorProperties properties) {
        HikariDataSource source = new HikariDataSource();
        source.setJdbcUrl(properties.getUrl());
        source.setUsername(properties.getUsername());
        source.setPassword(properties.getPassword());
        source.setConnectionTimeout(2500);
        source.setInitializationFailTimeout(-1);
        source.setMaximumPoolSize(4);
        source.addDataSourceProperty("connectTimeout", "2");
        source.addDataSourceProperty("socketTimeout", "8");
        return source;
    }

    @Bean(name = "aiPgVectorJdbcTemplate")
    public JdbcTemplate pgJdbc(@Qualifier("aiPgVectorDataSource") DataSource source) {
        JdbcTemplate jdbc = new JdbcTemplate(source);
        jdbc.setQueryTimeout(5);
        return jdbc;
    }
}
