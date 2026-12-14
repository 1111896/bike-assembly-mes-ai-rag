package com.bikeassembly.controller.admin;

import com.bikeassembly.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.LinkedHashMap;
import com.bikeassembly.config.ReplicaHealthMonitor;
import com.bikeassembly.service.TrainingMetrics;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;

@RestController
@RequestMapping("/admin")
public class HealthController {

    @Autowired
    private TrainingMetrics trainingMetrics;
    @Autowired
    private ObjectProvider<ReplicaHealthMonitor> replicaHealthMonitor;

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Runtime runtime = Runtime.getRuntime();
        Map<String, Object> health = new LinkedHashMap<>();
        health.put("status", "ok");
        health.put("message", "bike-assembly-mes is running");
        health.put("nodeId", System.getenv().getOrDefault("NODE_ID", "local"));
        health.put("jvmUsedBytes", runtime.totalMemory() - runtime.freeMemory());
        health.put("jvmMaxBytes", runtime.maxMemory());
        ReplicaHealthMonitor replica = replicaHealthMonitor.getIfAvailable();
        health.put("replicaConfigured", replica != null);
        health.put("replicaHealthy", replica == null ? null : replica.isHealthy());
        health.put("replicaLagSeconds", replica == null ? null : replica.lagSeconds());
        health.put("trainingMetrics", trainingMetrics.snapshot());
        return Result.success(health);
    }
}
