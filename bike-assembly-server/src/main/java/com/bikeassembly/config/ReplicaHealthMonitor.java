package com.bikeassembly.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Qualifier;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Component
@Slf4j
@ConditionalOnProperty(prefix = "training.database.replica", name = "enabled", havingValue = "true")
public class ReplicaHealthMonitor {
    private final DataSource replicaDataSource;
    private final int maxLagSeconds;
    private final AtomicBoolean healthy = new AtomicBoolean();
    private final AtomicLong lagSeconds = new AtomicLong(-1);

    public ReplicaHealthMonitor(@Qualifier("replicaDataSource") DataSource replicaDataSource,
            org.springframework.core.env.Environment environment, MeterRegistry registry) {
        this.replicaDataSource = replicaDataSource;
        this.maxLagSeconds = environment.getProperty("training.database.replica.max-lag-seconds", Integer.class, 3);
        Gauge.builder("training.database.replica.lag.seconds", lagSeconds, AtomicLong::doubleValue)
                .register(registry);
    }

    public boolean isHealthy() { return healthy.get(); }
    public long lagSeconds() { return lagSeconds.get(); }
    public void markUnavailable() { healthy.set(false); }

    @Scheduled(fixedDelayString = "${training.database.replica.health-interval-ms:2000}", initialDelayString = "${training.database.replica.health-interval-ms:2000}")
    public void check() {
        boolean ready = false;
        try (var connection = replicaDataSource.getConnection();
             var statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SHOW REPLICA STATUS")) {
            if (result.next()) {
                String io = result.getString("Replica_IO_Running");
                String sql = result.getString("Replica_SQL_Running");
                long lag = result.getLong("Seconds_Behind_Source");
                boolean lagMissing = result.wasNull();
                ready = "Yes".equalsIgnoreCase(io) && "Yes".equalsIgnoreCase(sql)
                        && !lagMissing && lag <= maxLagSeconds;
                lagSeconds.set(lagMissing ? -1 : lag);
            } else {
                lagSeconds.set(-1);
            }
        } catch (Exception e) {
            lagSeconds.set(-1);
            log.warn("只读副本不可用，读请求回退主库：{}", e.toString());
        }
        if (healthy.getAndSet(ready) != ready) log.info("只读副本状态变化：healthy={}", ready);
    }
}
