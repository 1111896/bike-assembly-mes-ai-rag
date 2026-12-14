package com.bikeassembly.ai;

import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.entity.BaseProcess;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.entity.QmsDefect;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.mapper.BaseProcessMapper;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.QmsDefectMapper;
import com.bikeassembly.mapper.QmsInspectionMapper;
import com.bikeassembly.service.AiAnalysisService;
import com.bikeassembly.service.AiCloudClient;
import com.bikeassembly.service.DataScopeService;
import com.bikeassembly.vo.AiAnalysisVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * AI 质检分析服务单元测试。
 * <p>
 * 覆盖：JSON 解析（含 Markdown 包裹）、云端未配置降级、权限门禁和最小化数据传递。
 */
@DisplayName("AI 质检分析服务单元测试")
class AiAnalysisServiceTest {

    private AiCloudClient cloudClient;

    @Test
    @DisplayName("解析模型输出 JSON")
    void parse_validJson() throws Exception {
        AiAnalysisService service = newServiceWithMocks();

        AiAnalysisVO vo = service.parse(
                "{\"summary\":\"扭矩不足\",\"possibleCauses\":[\"扳手未校准\"],"
                        + "\"suggestions\":[\"校准扳手\"],\"riskLevel\":\"中\"}");

        assertTrue(vo.isAvailable());
        assertEquals("扭矩不足", vo.getSummary());
        assertEquals("中", vo.getRiskLevel());
        assertEquals(List.of("扳手未校准"), vo.getPossibleCauses());
    }

    @Test
    @DisplayName("解析带 Markdown 代码块包裹的 JSON")
    void parse_markdownFencedJson() throws Exception {
        AiAnalysisService service = newServiceWithMocks();

        AiAnalysisVO vo = service.parse("```json\n{\"summary\":\"外观划痕\","
                + "\"possibleCauses\":[],\"suggestions\":[],\"riskLevel\":\"低\"}\n```");

        assertTrue(vo.isAvailable());
        assertEquals("外观划痕", vo.getSummary());
    }

    @Test
    @DisplayName("管理端 LLM 未配置时不发送质检数据")
    void analyzeDefect_noCloudConfiguration_returnsUnavailable() throws Exception {
        AiAnalysisService service = newServiceWithMocks();

        AiAnalysisVO vo = service.analyzeDefect(1L);

        assertFalse(vo.isAvailable());
        assertTrue(vo.getMessage().contains("未发送"));
        verify(cloudClient, never()).complete(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("使用管理端 LLM 返回结构化分析且仅传递最小化质检摘要")
    void analyzeDefect_withCloudLlm_returnsParsedResult() throws Exception {
        String modelContent = "{\"summary\":\"装配扭矩不足导致车轮松旷\","
                + "\"possibleCauses\":[\"扭矩扳手未校准\",\"操作员未按工艺扭矩作业\"],"
                + "\"suggestions\":[\"校准扭矩扳手并复检\",\"增加工艺扭矩目视看板\"],"
                + "\"riskLevel\":\"高\"}";
        AiAnalysisService service = newServiceWithMocks();
        when(cloudClient.isConfigured()).thenReturn(true);
        when(cloudClient.model()).thenReturn("admin-configured-model");
        when(cloudClient.complete(anyString(), anyString(), anyInt())).thenReturn(modelContent);

        AiAnalysisVO vo = service.analyzeDefect(1L);

        assertTrue(vo.isAvailable(), "管理端配置的 LLM 响应应解析成功");
        assertEquals("装配扭矩不足导致车轮松旷", vo.getSummary());
        assertEquals("高", vo.getRiskLevel());
        assertEquals("admin-configured-model", vo.getModel());
        assertEquals(2, vo.getPossibleCauses().size());
        assertEquals(2, vo.getSuggestions().size());
        org.mockito.ArgumentCaptor<String> prompt = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(cloudClient).complete(anyString(), prompt.capture(), anyInt());
        assertFalse(prompt.getValue().contains("QC2026TEST001"));
        assertFalse(prompt.getValue().contains("WO-TEST-001"));
    }

    @Test
    @DisplayName("当前数据范围无权读取的质检单不会发送给云端")
    void analyzeDefect_outsideCurrentScope_neverCallsCloud() throws Exception {
        DataScopeService scopes = mock(DataScopeService.class);
        when(scopes.current()).thenReturn(new DataScopeService.Scope(2L, "SELF", null, List.of(), false));
        AiAnalysisService service = newServiceWithMocks(scopes);
        when(cloudClient.isConfigured()).thenReturn(true);

        AiAnalysisVO vo = service.analyzeDefect(1L);

        assertFalse(vo.isAvailable());
        assertTrue(vo.getMessage().contains("无权"));
        verify(cloudClient, never()).complete(anyString(), anyString(), anyInt());
    }

    private AiAnalysisService newServiceWithMocks() {
        return newServiceWithMocks(null);
    }

    private AiAnalysisService newServiceWithMocks(DataScopeService dataScopeService) {
        QmsInspectionMapper inspectionMapper = mock(QmsInspectionMapper.class);
        QmsDefectMapper defectMapper = mock(QmsDefectMapper.class);
        BaseProcessMapper processMapper = mock(BaseProcessMapper.class);
        ProWorkOrderMapper workOrderMapper = mock(ProWorkOrderMapper.class);
        BaseItemMapper itemMapper = mock(BaseItemMapper.class);

        QmsInspection inspection = new QmsInspection();
        inspection.setInspectionId(1L);
        inspection.setInspectionNo("QC2026TEST001");
        inspection.setWorkOrderId(1L);
        inspection.setProcessId(1L);
        inspection.setInspectorUserId(1L);
        inspection.setResult("F");
        inspection.setDetailsJson("[]");
        when(inspectionMapper.selectById(1L)).thenReturn(inspection);

        QmsDefect defect = new QmsDefect();
        defect.setDefectType("扭矩不足");
        defect.setQty(new java.math.BigDecimal("2"));
        defect.setHandleResult("返工");
        when(defectMapper.selectList(any())).thenReturn(List.of(defect));

        BaseProcess process = new BaseProcess();
        process.setProcessId(1L);
        process.setProcessName("车轮安装");
        when(processMapper.selectById(1L)).thenReturn(process);

        ProWorkOrder wo = new ProWorkOrder();
        wo.setWorkOrderId(1L);
        wo.setWorkOrderNo("WO-TEST-001");
        wo.setItemId(1L);
        when(workOrderMapper.selectById(1L)).thenReturn(wo);

        BaseItem item = new BaseItem();
        item.setItemId(1L);
        item.setItemName("测试自行车");
        when(itemMapper.selectById(1L)).thenReturn(item);

        cloudClient = mock(AiCloudClient.class);
        return new AiAnalysisService(inspectionMapper, defectMapper,
                processMapper, workOrderMapper, itemMapper, dataScopeService, cloudClient);
    }
}
