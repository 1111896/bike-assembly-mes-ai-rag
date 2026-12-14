package com.bikeassembly.ai;

import com.bikeassembly.entity.AiKnowledgeIndexTask;
import com.bikeassembly.entity.AiKnowledgeDocument;
import com.bikeassembly.mapper.AiKnowledgeDocumentMapper;
import com.bikeassembly.service.AiDocumentIndexService;
import com.bikeassembly.mapper.AiKnowledgeIndexTaskMapper;
import com.bikeassembly.service.AiKnowledgeTaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doAnswer;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.test.util.ReflectionTestUtils;

class AiKnowledgeTaskServiceTest {
    private final AiKnowledgeIndexTaskMapper mapper = mock(AiKnowledgeIndexTaskMapper.class);
    private final AiKnowledgeTaskService service =
            new AiKnowledgeTaskService(null, mapper, null, new ObjectMapper(), Runnable::run);

    @Test
    void privateTaskIsVisibleOnlyToItsOwner() {
        var task = new AiKnowledgeIndexTask();
        task.setOperation("UPLOAD");
        task.setScope("PRIVATE");
        task.setOwnerId(7L);
        task.setSource("private/7/example.md");
        task.setFailuresJson("[\"private detail\"]");
        when(mapper.selectById("private-task")).thenReturn(task);

        assertEquals("private/7/example.md", service.get("private-task", 7L).getSource());
        assertNull(service.get("private-task", 1L));
        assertNull(service.get("private-task", null));
        assertThrows(IllegalArgumentException.class, () -> service.retry("private-task"));
    }

    @Test
    void legacyTaskWithNoScopeIsHiddenEvenIfIdIsKnown() {
        var task = new AiKnowledgeIndexTask();
        task.setMessage("UPLOAD documentId=19 source=private/7/legacy.md");
        when(mapper.selectById("legacy-task")).thenReturn(task);

        assertNull(service.get("legacy-task", 7L));
        assertThrows(IllegalArgumentException.class, () -> service.retry("legacy-task"));
    }

    @Test
    void publicReindexStatusIsVisibleToAiViewUsers() {
        var task = new AiKnowledgeIndexTask();
        task.setOperation("REINDEX");
        task.setScope("PUBLIC");
        task.setStatus("COMPLETED");
        task.setEmbeddingModel("bge-m3:1024");
        when(mapper.selectById("public-task")).thenReturn(task);

        assertEquals("bge-m3:1024", service.get("public-task", 1L).getEmbeddingModel());
        assertThrows(IllegalStateException.class, () -> service.retry("public-task"));
    }

    @Test
    void documentIndexTaskReturnsQueuedThenTransitionsToIndexed() {
        AiKnowledgeDocumentMapper documents = mock(AiKnowledgeDocumentMapper.class);
        AiDocumentIndexService index = mock(AiDocumentIndexService.class);
        AiKnowledgeIndexTaskMapper tasks = mock(AiKnowledgeIndexTaskMapper.class);
        AtomicReference<Runnable> queuedWork = new AtomicReference<>();
        AtomicReference<AiKnowledgeIndexTask> storedTask = new AtomicReference<>();
        var asyncService = new AiKnowledgeTaskService(index, tasks, null, new ObjectMapper(), queuedWork::set);
        ReflectionTestUtils.setField(asyncService, "documentMapper", documents);
        AiKnowledgeDocument document = new AiKnowledgeDocument();
        document.setDocumentId(91L);
        document.setScope("PRIVATE");
        document.setOwnerId(7L);
        document.setSource("private/7/procedure.txt");
        document.setStoragePath("C:/private/procedure.txt");
        doAnswer(invocation -> { storedTask.set(invocation.getArgument(0)); return 1; })
                .when(tasks).insert(org.mockito.ArgumentMatchers.any(AiKnowledgeIndexTask.class));
        when(tasks.selectById(org.mockito.ArgumentMatchers.anyString())).thenAnswer(invocation -> storedTask.get());
        when(documents.selectById(91L)).thenReturn(document);
        when(index.indexStoredDocument(document)).thenAnswer(invocation -> {
            document.setIndexStatus("INDEXED");
            return new AiDocumentIndexService.FileIndexResult(true, 4, null);
        });
        AtomicBoolean completionResult = new AtomicBoolean(false);

        var queued = asyncService.submitDocumentOperation("UPLOAD", document, null, "upload-key",
                completionResult::set);

        assertEquals("QUEUED", queued.getStatus());
        assertEquals("PENDING", document.getIndexStatus());
        queuedWork.get().run();

        assertEquals("INDEXED", asyncService.get(queued.getTaskId(), 7L).getStatus());
        assertEquals(4, asyncService.get(queued.getTaskId(), 7L).getChunksIndexed());
        assertEquals("INDEXED", document.getIndexStatus());
        assertEquals("upload-key", asyncService.get(queued.getTaskId(), 7L).getIdempotencyKey());
        assertTrue(completionResult.get());
        verify(index).indexStoredDocument(document);
    }
}
