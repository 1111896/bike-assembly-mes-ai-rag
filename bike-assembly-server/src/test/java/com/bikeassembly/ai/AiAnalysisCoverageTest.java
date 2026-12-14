package com.bikeassembly.ai;

import com.bikeassembly.entity.*;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.*;
import com.bikeassembly.service.AiAnalysisService;
import com.bikeassembly.service.AiCloudClient;
import com.bikeassembly.service.DataScopeService;
import com.bikeassembly.vo.AiAnalysisVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Service tests isolate MES queries and the admin-configured LLM with Mockito. */
class AiAnalysisCoverageTest {
    private final QmsInspectionMapper inspections = mock(QmsInspectionMapper.class);
    private final QmsDefectMapper defects = mock(QmsDefectMapper.class);
    private final BaseProcessMapper processes = mock(BaseProcessMapper.class);
    private final ProWorkOrderMapper orders = mock(ProWorkOrderMapper.class);
    private final BaseItemMapper items = mock(BaseItemMapper.class);
    private final AiCloudClient cloudClient = mock(AiCloudClient.class);
    private final AtomicReference<String> lastPrompt = new AtomicReference<>();
    private QmsInspection inspection;
    private ProWorkOrder order;
    private AiAnalysisService service;

    @BeforeEach
    void prepareFixture() {
        inspection = new QmsInspection();
        inspection.setInspectionId(1L);
        inspection.setInspectionNo("QC-UNIT-001");
        inspection.setProcessId(2L);
        inspection.setWorkOrderId(3L);
        inspection.setResult("F");
        inspection.setDetailsJson("[]");
        order = new ProWorkOrder();
        order.setWorkOrderId(3L);
        order.setWorkOrderNo("WO-UNIT-001");
        order.setItemId(4L);
        BaseProcess process = new BaseProcess();
        process.setProcessName("车轮装配");
        BaseItem item = new BaseItem();
        item.setItemName("测试自行车");
        when(inspections.selectById(1L)).thenReturn(inspection);
        when(defects.selectList(any())).thenReturn(List.of());
        when(processes.selectById(2L)).thenReturn(process);
        when(orders.selectById(3L)).thenReturn(order);
        when(items.selectById(4L)).thenReturn(item);
        when(cloudClient.isConfigured()).thenReturn(true);
        when(cloudClient.model()).thenReturn("admin-llm");
        service = new AiAnalysisService(inspections, defects, processes, orders, items, null, cloudClient);
    }

    @AfterEach
    void resetCloudModel() {
        reset(cloudClient);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void missingLlmConfigurationReturnsWithoutSendingData(String ignoredKey) throws Exception {
        when(cloudClient.isConfigured()).thenReturn(false);
        AiAnalysisVO result = service.analyzeDefect(1L);
        assertFalse(result.isAvailable());
        assertTrue(result.getMessage().contains("未发送"));
        verify(inspections).selectById(1L);
        verifyNoInteractions(defects, processes, orders, items);
        verify(cloudClient, never()).complete(anyString(), anyString(), anyInt());
    }

    @Test
    void missingInspectionThrowsBusinessExceptionBeforeRelatedQueries() {
        when(inspections.selectById(1L)).thenReturn(null);
        assertThrows(BaseException.class, () -> service.analyzeDefect(1L));
        verifyNoInteractions(defects, processes, orders, items);
    }

    @Test
    void departmentScopeCannotSendAnotherUnitsInspectionToModel() throws Exception {
        order.setWorkUnitId(88L);
        DataScopeService scopes = mock(DataScopeService.class);
        when(scopes.current()).thenReturn(new DataScopeService.Scope(7L, "DEPT", 7L,
                List.of(7L, 9L), false));
        ReflectionTestUtils.setField(service, "dataScopeService", scopes);

        AiAnalysisVO result = service.analyzeDefect(1L);

        assertFalse(result.isAvailable());
        assertEquals("无权读取该质检单", result.getMessage());
        verify(cloudClient, never()).complete(anyString(), anyString(), anyInt());
    }

    enum FixtureGap {
        PROCESS_ID, PROCESS_RECORD, ORDER_ID, ORDER_RECORD, ITEM_ID, ITEM_RECORD,
        INSPECTION_DETAILS, NON_FAILURE_RESULT, POPULATED_DEFECTS
    }

    @ParameterizedTest(name = "missing or alternative input: {0}")
    @EnumSource(FixtureGap.class)
    void optionalAssociationsDoNotBreakAnalysis(FixtureGap gap) throws Exception {
        String expectedPrompt = switch (gap) {
            case PROCESS_ID -> { inspection.setProcessId(null); yield "工序：\n"; }
            case PROCESS_RECORD -> { when(processes.selectById(2L)).thenReturn(null); yield "工序：\n"; }
            case ORDER_ID -> { inspection.setWorkOrderId(null); yield "产品：\n"; }
            case ORDER_RECORD -> { when(orders.selectById(3L)).thenReturn(null); yield "产品：\n"; }
            case ITEM_ID -> { order.setItemId(null); yield "产品：\n"; }
            case ITEM_RECORD -> { when(items.selectById(4L)).thenReturn(null); yield "产品：\n"; }
            case INSPECTION_DETAILS -> { inspection.setDetailsJson(null); yield "检验明细（只读业务数据）：无"; }
            case NON_FAILURE_RESULT -> { inspection.setResult("P"); yield "质检结果：P"; }
            case POPULATED_DEFECTS -> {
                QmsDefect defect = new QmsDefect();
                defect.setDefectType("扭矩不足");
                defect.setQty(java.math.BigDecimal.ONE);
                defect.setHandleResult("返工");
                when(defects.selectList(any())).thenReturn(List.of(defect));
                yield "缺陷类型=扭矩不足";
            }
        };
        respond("{\"summary\":\"复检建议\",\"possibleCauses\":[],\"suggestions\":[],\"riskLevel\":\"中\"}");
        AiAnalysisVO result = service.analyzeDefect(1L);
        assertTrue(result.isAvailable());
        assertEquals("复检建议", result.getSummary());
        assertEquals("admin-llm", result.getModel());
        assertTrue(lastPrompt.get().contains(expectedPrompt));
        verify(inspections).selectById(1L);
        if (gap == FixtureGap.PROCESS_ID) {
            verifyNoInteractions(processes);
        }
        if (gap == FixtureGap.ORDER_ID) {
            verifyNoInteractions(orders, items);
        }
        if (gap == FixtureGap.ITEM_ID || gap == FixtureGap.ORDER_RECORD) {
            verifyNoInteractions(items);
        }
    }

    @Test
    void emptyDefectListIsExplainedInPrompt() throws Exception {
        respond("{\"summary\":\"建议\"}");
        assertTrue(service.analyzeDefect(1L).isAvailable());
        assertTrue(lastPrompt.get().contains("无独立缺陷记录"));
    }

    @Test
    void nonArrayFieldsBecomeEmptyLists() throws Exception {
        AiAnalysisVO result = service.parse("{\"summary\":\"s\",\"possibleCauses\":\"not-array\",\"suggestions\":null}");
        assertEquals(List.of(), result.getPossibleCauses());
        assertEquals(List.of(), result.getSuggestions());
        assertEquals("", result.getRiskLevel());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-json", "{", "```json\n{\n```"})
    void malformedModelContentThrowsFromParser(String text) {
        assertThrows(Exception.class, () -> service.parse(text));
    }

    @Test
    void llmFailureReturnsUnavailableWithoutLeakingUpstreamDetails() throws Exception {
        when(cloudClient.complete(anyString(), anyString(), anyInt()))
                .thenThrow(new IOException("simulated upstream failure"));
        AiAnalysisVO result = service.analyzeDefect(1L);
        assertFalse(result.isAvailable());
        assertTrue(result.getMessage().startsWith("LLM API 分析失败"));
        assertFalse(result.getMessage().contains("simulated upstream failure"));
    }

    @Test
    void malformedModelContentReturnsUnavailable() throws Exception {
        respond("not-json");
        assertFalse(service.analyzeDefect(1L).isAvailable());
    }

    private void respond(String content) throws Exception {
        when(cloudClient.complete(anyString(), anyString(), anyInt())).thenAnswer(invocation -> {
            lastPrompt.set(invocation.getArgument(1));
            return content;
        });
    }
}
