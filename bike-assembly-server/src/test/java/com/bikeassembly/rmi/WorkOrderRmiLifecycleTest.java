package com.bikeassembly.rmi;

import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.ServerSocket;
import java.rmi.RemoteException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 不依赖 Docker 或 Spring 上下文的 RMI 端到端验收：Registry -> Stub -> 远程对象。
 */
class WorkOrderRmiLifecycleTest {

    @Test
    void registryLookup_remoteCall_invalidId_andShutdown() throws Exception {
        ProWorkOrderMapper workOrders = mock(ProWorkOrderMapper.class);
        BaseItemMapper items = mock(BaseItemMapper.class);
        ProWorkProcessMapper processes = mock(ProWorkProcessMapper.class);

        ProWorkOrder order = new ProWorkOrder();
        order.setWorkOrderId(7L);
        order.setWorkOrderNo("WO-RMI-007");
        order.setItemId(11L);
        order.setStatus("1");
        order.setPlanQty(BigDecimal.TEN);
        BaseItem item = new BaseItem();
        item.setItemId(11L);
        item.setItemName("城市自行车");
        when(workOrders.selectById(7L)).thenReturn(order);
        when(items.selectById(11L)).thenReturn(item);
        when(processes.selectCount(any())).thenReturn(3L, 2L);

        WorkOrderQueryRemoteImpl implementation =
                new WorkOrderQueryRemoteImpl(workOrders, items, processes);
        int registryPort = freePort();
        int servicePort = freePort();
        WorkOrderRmiLifecycle lifecycle =
                new WorkOrderRmiLifecycle(implementation, registryPort, servicePort, "127.0.0.1");
        try {
            lifecycle.start();
            WorkOrderQueryRemote stub = (WorkOrderQueryRemote) java.rmi.registry.LocateRegistry
                    .getRegistry("127.0.0.1", registryPort).lookup("WorkOrderQuery");

            WorkOrderSummary summary = stub.getSummary(7L);
            assertEquals("WO-RMI-007", summary.workOrderNo());
            assertEquals("城市自行车", summary.productName());
            assertEquals(2L, summary.completedProcesses());
            assertEquals(3L, summary.totalProcesses());
            assertThrows(RemoteException.class, () -> stub.getSummary(999L));
        } finally {
            lifecycle.stop();
        }

        assertThrows(RemoteException.class, () -> {
            WorkOrderQueryRemote stopped = (WorkOrderQueryRemote) java.rmi.registry.LocateRegistry
                    .getRegistry("127.0.0.1", registryPort).lookup("WorkOrderQuery");
            stopped.getSummary(7L);
        });
    }

    private static int freePort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
