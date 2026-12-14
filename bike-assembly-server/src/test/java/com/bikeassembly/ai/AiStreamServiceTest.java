package com.bikeassembly.ai;

import com.bikeassembly.dto.AiQueryDTO;
import com.bikeassembly.service.AiQueryService;
import com.bikeassembly.service.AiStreamService;
import com.bikeassembly.service.AiCloudClient;
import com.bikeassembly.ws.WebSocketNotifier;
import com.bikeassembly.ws.WsMessageDTO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AiStreamServiceTest {

    @Test
    void duplicateIdempotencyKeyDoesNotStartAnotherRequest() {
        WebSocketNotifier notifier = mock(WebSocketNotifier.class);
        AiStreamService service = new AiStreamService(
                notifier, mock(AiQueryService.class), Runnable::run);
        AiQueryDTO request = request("检查今天的生产情况");

        String firstRequestId = service.submit(7L, "same-key", request);
        String duplicateRequestId = service.submit(7L, "same-key", request);

        assertEquals(firstRequestId, duplicateRequestId);
        // Local provider uses the deterministic MES summary path, so a request
        // can complete without a chat model or external service.
        assertEquals("COMPLETED", service.getStatus(7L, firstRequestId).getStatus());
        assertNull(service.getStatus(8L, firstRequestId));
        verify(notifier).pushToAdminUser(
                eq(7L), eq(WsMessageDTO.BIZ_AI), eq(WsMessageDTO.EVENT_AI_REQUEST_ACCEPTED),
                argThat(data -> firstRequestId.equals(data.get("requestId"))));
    }

    @Test
    void sameIdempotencyKeyWithDifferentRequestIsRejected() {
        AiStreamService service = new AiStreamService(
                mock(WebSocketNotifier.class), mock(AiQueryService.class), Runnable::run);
        AiQueryDTO original = request("检查今天的生产情况");
        service.submit(7L, "same-key", original);
        AiQueryDTO changedLimit = request("检查今天的生产情况");
        changedLimit.setMaxTokens(120);

        assertThrows(IllegalStateException.class,
                () -> service.submit(7L, "same-key", changedLimit));
    }

    @Test
    void unsupportedQuestionIsRefusedBeforeBuildingCloudContext() {
        String question = "今天青岛的天气怎么样？";
        WebSocketNotifier notifier = mock(WebSocketNotifier.class);
        AiQueryService queryService = mock(AiQueryService.class);
        AiCloudClient cloudClient = mock(AiCloudClient.class);
        when(queryService.isExplicitlyUnsupported(question)).thenReturn(true);
        when(queryService.unsupportedQuestionAnswer()).thenReturn(
                "未检索到当前 MES 知识库依据，无法回答该问题。");
        AiStreamService service = new AiStreamService(notifier, queryService, Runnable::run);
        ReflectionTestUtils.setField(service, "cloudClient", cloudClient);
        AiQueryDTO request = request(question);
        request.setProvider(AiQueryDTO.Provider.CLOUD);

        String requestId = service.submit(7L, "unsupported-question", request);
        var status = service.getStatus(7L, requestId);

        assertEquals("COMPLETED", status.getStatus());
        assertTrue(status.isFallback());
        assertEquals("LOCAL_POLICY_REFUSAL", status.getModel());
        assertTrue(status.getContent().contains("无法回答"));
        verify(queryService, never()).buildStreamContext(any(AiQueryDTO.class));
        verifyNoInteractions(cloudClient);
    }

    private AiQueryDTO request(String question) {
        AiQueryDTO request = new AiQueryDTO();
        request.setQuestion(question);
        request.setDays(7);
        request.setSessionId("session-1");
        request.setProvider(AiQueryDTO.Provider.LOCAL);
        return request;
    }
}
