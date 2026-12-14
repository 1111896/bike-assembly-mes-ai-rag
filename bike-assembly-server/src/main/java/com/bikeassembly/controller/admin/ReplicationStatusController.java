package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.bikeassembly.result.Result;
import com.bikeassembly.config.ReplicaHealthMonitor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/ops")
public class ReplicationStatusController {
    private final ObjectProvider<ReplicaHealthMonitor> monitorProvider;

    public ReplicationStatusController(ObjectProvider<ReplicaHealthMonitor> monitorProvider) {
        this.monitorProvider = monitorProvider;
    }

    @RequirePermission(PermissionConstant.ADMIN_CONFIG_VIEW)
    @GetMapping("/replication")
    public Result<Map<String, Object>> replication() {
        ReplicaHealthMonitor monitor = monitorProvider.getIfAvailable();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("replicaConfigured", monitor != null);
        status.put("replicaHealthy", monitor != null && monitor.isHealthy());
        status.put("replicaLagSeconds", monitor == null ? null : monitor.lagSeconds());
        status.put("readRouting", monitor != null && monitor.isHealthy() ? "REPLICA" : "PRIMARY_FALLBACK");
        return Result.success(status);
    }
}
