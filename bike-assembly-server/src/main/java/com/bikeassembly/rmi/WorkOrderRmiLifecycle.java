package com.bikeassembly.rmi;

import jakarta.annotation.PreDestroy;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;

@Component
@Slf4j
@ConditionalOnProperty(prefix = "training.rmi", name = "enabled", havingValue = "true")
public class WorkOrderRmiLifecycle {
    private final WorkOrderQueryRemoteImpl service;
    private final int registryPort;
    private final int servicePort;
    private Registry registry;
    private WorkOrderQueryRemote stub;

    public WorkOrderRmiLifecycle(WorkOrderQueryRemoteImpl service,
            @Value("${training.rmi.registry-port:1199}") int registryPort,
            @Value("${training.rmi.service-port:1200}") int servicePort,
            @Value("${training.rmi.advertised-host:127.0.0.1}") String advertisedHost) {
        this.service = service;
        this.registryPort = registryPort;
        this.servicePort = servicePort;
        System.setProperty("java.rmi.server.hostname", advertisedHost);
    }

    @PostConstruct
    public void start() throws Exception {
        registry = LocateRegistry.createRegistry(registryPort);
        stub = (WorkOrderQueryRemote) UnicastRemoteObject.exportObject(service, servicePort);
        registry.rebind("WorkOrderQuery", stub);
        log.info("只读工单 RMI 服务已启动，registryPort={}, servicePort={}", registryPort, servicePort);
    }

    @PreDestroy
    public void stop() {
        try { if (registry != null) registry.unbind("WorkOrderQuery"); } catch (Exception ignored) { }
        try { UnicastRemoteObject.unexportObject(service, true); } catch (Exception ignored) { }
        try { if (registry != null) UnicastRemoteObject.unexportObject(registry, true); } catch (Exception ignored) { }
    }
}
