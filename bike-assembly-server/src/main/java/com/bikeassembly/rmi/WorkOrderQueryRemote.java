package com.bikeassembly.rmi;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface WorkOrderQueryRemote extends Remote {
    WorkOrderSummary getSummary(Long workOrderId) throws RemoteException;
}
