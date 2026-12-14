package com.bikeassembly.rmi;

import java.rmi.registry.LocateRegistry;

public final class WorkOrderRmiClient {
    private WorkOrderRmiClient() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("用法：WorkOrderRmiClient <host> <registryPort> <workOrderId>");
            System.exit(2);
        }
        var registry = LocateRegistry.getRegistry(args[0], Integer.parseInt(args[1]));
        var service = (WorkOrderQueryRemote) registry.lookup("WorkOrderQuery");
        System.out.println(service.getSummary(Long.parseLong(args[2])));
    }
}
