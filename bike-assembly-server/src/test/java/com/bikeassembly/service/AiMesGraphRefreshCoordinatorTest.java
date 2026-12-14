package com.bikeassembly.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

class AiMesGraphRefreshCoordinatorTest {
    @Test
    void mergesRefreshRequestsIntoOneSnapshot() {
        AiMesGraphSyncService sync = mock(AiMesGraphSyncService.class);
        AiKnowledgeGraphService graph = mock(AiKnowledgeGraphService.class);
        when(graph.isEnabled()).thenReturn(true);
        when(sync.sync()).thenReturn(new AiMesGraphSyncService.GraphSyncResult(
                0, 0, 0, 0, 0, 0, 0, 0, 1, 0, java.time.LocalDateTime.now()));
        AiMesGraphRefreshCoordinator coordinator = new AiMesGraphRefreshCoordinator(sync, graph);

        coordinator.requestRefresh();
        coordinator.requestRefresh();
        ReflectionTestUtils.setField(coordinator, "lastRequestedNanos", new AtomicLong(1));
        coordinator.refreshIfDirty();
        coordinator.refreshIfDirty();

        verify(sync, times(1)).sync();
    }

    @Test
    void retriesAfterGraphFailureAndStopsAfterSuccessfulRefresh() {
        AiMesGraphSyncService sync = mock(AiMesGraphSyncService.class);
        AiKnowledgeGraphService graph = mock(AiKnowledgeGraphService.class);
        when(graph.isEnabled()).thenReturn(true);
        doThrow(new IllegalStateException("Neo4j unavailable")).doReturn(
                new AiMesGraphSyncService.GraphSyncResult(0, 0, 0, 0, 0, 0, 0, 0, 1, 0,
                        java.time.LocalDateTime.now())).when(sync).sync();
        AiMesGraphRefreshCoordinator coordinator = new AiMesGraphRefreshCoordinator(sync, graph);

        assertDoesNotThrow(coordinator::refreshIfDirty);
        assertDoesNotThrow(coordinator::refreshIfDirty);
        coordinator.refreshIfDirty();

        verify(sync, times(2)).sync();
    }

    @Test
    void keepsPendingRefreshWhileGraphIsDisabled() {
        AiMesGraphSyncService sync = mock(AiMesGraphSyncService.class);
        AiKnowledgeGraphService graph = mock(AiKnowledgeGraphService.class);
        when(graph.isEnabled()).thenReturn(false, true);
        AiMesGraphRefreshCoordinator coordinator = new AiMesGraphRefreshCoordinator(sync, graph);

        coordinator.refreshIfDirty();
        verify(sync, never()).sync();
        coordinator.refreshIfDirty();
        verify(sync, times(1)).sync();
    }
}
