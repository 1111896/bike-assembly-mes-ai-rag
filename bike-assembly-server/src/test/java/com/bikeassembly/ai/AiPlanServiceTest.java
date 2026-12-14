package com.bikeassembly.ai;

import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.AiQueryDTO;
import com.bikeassembly.entity.AiPlanSuggestion;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.AiMesDataMapper;
import com.bikeassembly.mapper.AiPlanSuggestionMapper;
import com.bikeassembly.service.AiPlanService;
import com.bikeassembly.service.AiQueryService;
import com.bikeassembly.service.AiRequestAuditService;
import com.bikeassembly.service.DashboardScreenService;
import com.bikeassembly.service.DataScopeService;
import com.bikeassembly.service.IdempotencyService;
import com.bikeassembly.vo.AiQueryVO;
import com.bikeassembly.ws.WebSocketNotifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiPlanServiceTest {
    private AiQueryService aiQueryService;
    private AiPlanSuggestionMapper planMapper;
    private AiPlanService service;

    @BeforeEach
    void setUp() {
        BaseContext.setCurrentId(42L);
        aiQueryService = mock(AiQueryService.class);
        planMapper = mock(AiPlanSuggestionMapper.class);
        service = new AiPlanService(
                aiQueryService,
                mock(DashboardScreenService.class),
                mock(AiMesDataMapper.class),
                mock(DataScopeService.class),
                mock(AiRequestAuditService.class),
                planMapper,
                new ObjectMapper(),
                mock(WebSocketNotifier.class),
                mock(IdempotencyService.class),
                mock(com.bikeassembly.mapper.AiTaskMapper.class),
                mock(com.bikeassembly.service.AiTaskAccessService.class),
                mock(org.springframework.transaction.PlatformTransactionManager.class));
    }

    @AfterEach
    void clearContext() {
        BaseContext.removeAll();
    }

    @Test
    void forcesCloudGenerationAndDoesNotPersistWhenLlmIsUnavailable() {
        AiQueryDTO request = new AiQueryDTO();
        request.setQuestion("请根据当前工单给出排产建议");
        request.setProvider(AiQueryDTO.Provider.LOCAL);
        when(aiQueryService.ask(request)).thenReturn(AiQueryVO.builder()
                .available(false)
                .message("LLM API 未配置，本次未创建待确认方案")
                .build());

        assertThrows(BaseException.class, () -> service.create(request));

        assertEquals(AiQueryDTO.Provider.CLOUD, request.getProvider());
        verify(aiQueryService).ask(request);
        verify(planMapper, never()).insert(any(AiPlanSuggestion.class));
    }
}
