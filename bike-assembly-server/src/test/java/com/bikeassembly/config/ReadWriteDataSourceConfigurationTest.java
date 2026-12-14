package com.bikeassembly.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ReadWriteDataSourceConfigurationTest {
    private final ReadWriteDataSourceConfiguration configuration = new ReadWriteDataSourceConfiguration();

    @AfterEach
    void clearTransactionState() {
        TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
    }

    @Test
    void routesReadOnlyTransactionsToHealthyReplica() throws SQLException {
        DataSource primary = mock(DataSource.class);
        DataSource replica = mock(DataSource.class);
        ReplicaHealthMonitor healthMonitor = mock(ReplicaHealthMonitor.class);
        Connection replicaConnection = mock(Connection.class);
        when(healthMonitor.isHealthy()).thenReturn(true);
        when(replica.getConnection()).thenReturn(replicaConnection);
        var router = configuration.dataSource(primary, replica, healthMonitor);
        TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);

        assertSame(replicaConnection, router.getConnection());
        verify(replica).getConnection();
        verifyNoInteractions(primary);
    }

    @Test
    void routesWriteTransactionsToPrimaryEvenWhenReplicaIsHealthy() throws SQLException {
        DataSource primary = mock(DataSource.class);
        DataSource replica = mock(DataSource.class);
        ReplicaHealthMonitor healthMonitor = mock(ReplicaHealthMonitor.class);
        Connection primaryConnection = mock(Connection.class);
        when(healthMonitor.isHealthy()).thenReturn(true);
        when(primary.getConnection()).thenReturn(primaryConnection);
        var router = configuration.dataSource(primary, replica, healthMonitor);

        assertSame(primaryConnection, router.getConnection());
        verify(primary).getConnection();
        verifyNoInteractions(replica);
    }

    @Test
    void fallsBackToPrimaryWhenReplicaConnectionFails() throws SQLException {
        DataSource primary = mock(DataSource.class);
        DataSource replica = mock(DataSource.class);
        ReplicaHealthMonitor healthMonitor = mock(ReplicaHealthMonitor.class);
        Connection primaryConnection = mock(Connection.class);
        when(healthMonitor.isHealthy()).thenReturn(true);
        when(replica.getConnection()).thenThrow(new SQLException("replica unavailable"));
        when(primary.getConnection()).thenReturn(primaryConnection);
        var router = configuration.dataSource(primary, replica, healthMonitor);
        TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);

        assertSame(primaryConnection, router.getConnection());
        verify(healthMonitor).markUnavailable();
    }
}
