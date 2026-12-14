package com.bikeassembly.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.beans.factory.ObjectProvider;
import lombok.extern.slf4j.Slf4j;
import com.bikeassembly.service.TrainingMetrics;

import javax.sql.DataSource;
import java.util.Map;

@Configuration
@Slf4j
@ConditionalOnProperty(prefix = "training.database.replica", name = "enabled", havingValue = "true")
public class ReadWriteDataSourceConfiguration {
    @Bean(destroyMethod = "close")
    DataSource primaryDataSource(Environment environment) {
        HikariDataSource source = new HikariDataSource();
        source.setJdbcUrl(environment.getRequiredProperty("spring.datasource.url"));
        source.setUsername(environment.getRequiredProperty("spring.datasource.username"));
        source.setPassword(environment.getProperty("spring.datasource.password", ""));
        source.setDriverClassName(environment.getProperty("spring.datasource.driver-class-name", "com.mysql.cj.jdbc.Driver"));
        source.setPoolName("mes-primary");
        return source;
    }

    @Bean(value = "replicaDataSource", destroyMethod = "close")
    DataSource replicaDataSource(Environment environment) {
        HikariDataSource source = new HikariDataSource();
        source.setJdbcUrl(environment.getRequiredProperty("training.database.replica.url"));
        source.setUsername(environment.getRequiredProperty("training.database.replica.username"));
        source.setPassword(environment.getProperty("training.database.replica.password", ""));
        source.setDriverClassName(environment.getProperty("training.database.replica.driver-class-name", "com.mysql.cj.jdbc.Driver"));
        source.setReadOnly(true);
        source.setPoolName("mes-replica");
        return source;
    }

    @Bean
    @Primary
    DataSource dataSource(@Qualifier("primaryDataSource") DataSource primaryDataSource,
                          @Qualifier("replicaDataSource") DataSource replicaDataSource,
                          ReplicaHealthMonitor replicaHealthMonitor,
                          ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                          Environment environment,
                          TrainingMetrics metrics) {
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        AbstractRoutingDataSource router = new AbstractRoutingDataSource() {
            private volatile boolean redisAvailable = true;

            private boolean stickyReadActive() {
                if (redis == null) return true; // No shared coordinator: fail closed to the primary.
                if (!redisAvailable) {
                    try {
                        StringRedisTemplate template = redis;
                        String pong = template.execute((org.springframework.data.redis.core.RedisCallback<String>)
                                org.springframework.data.redis.connection.RedisConnection::ping);
                        redisAvailable = "PONG".equalsIgnoreCase(pong);
                    } catch (RuntimeException unavailable) {
                        return true;
                    }
                    if (!redisAvailable) return true;
                }
                try {
                    StringRedisTemplate template = redis;
                    String pong = template.execute((org.springframework.data.redis.core.RedisCallback<String>)
                            org.springframework.data.redis.connection.RedisConnection::ping);
                    if (!"PONG".equalsIgnoreCase(pong)) {
                        redisAvailable = false;
                        return true;
                    }
                    Long userId = com.bikeassembly.context.BaseContext.getCurrentId();
                    if (userId == null) return true; // Unknown identity is conservatively read from primary.
                    Boolean present = template.hasKey(com.bikeassembly.service.StickyReadCoordinator.key(userId));
                    return Boolean.TRUE.equals(present);
                } catch (RuntimeException ex) {
                    redisAvailable = false;
                    log.warn("Redis 粘滞读状态不可用，本次查询回退主库：{}", ex.toString());
                    return true;
                }
            }

            private boolean routeToReplica() {
                return TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                        && replicaHealthMonitor.isHealthy() && !stickyReadActive();
            }

            @Override
            protected Object determineCurrentLookupKey() {
                return routeToReplica() ? "REPLICA" : "PRIMARY";
            }

            @Override
            public java.sql.Connection getConnection() throws java.sql.SQLException {
                if (routeToReplica()) {
                    try {
                        metrics.databaseRoute("replica");
                        return replicaDataSource.getConnection();
                    } catch (java.sql.SQLException e) {
                        log.warn("只读副本连接失败，回退主库：{}", e.toString());
                        replicaHealthMonitor.markUnavailable();
                    }
                }
                metrics.databaseRoute("primary");
                return primaryDataSource.getConnection();
            }
        };
        router.setTargetDataSources(Map.of("PRIMARY", primaryDataSource, "REPLICA", replicaDataSource));
        router.setDefaultTargetDataSource(primaryDataSource);
        router.afterPropertiesSet();
        return new LazyConnectionDataSourceProxy(router);
    }
}
