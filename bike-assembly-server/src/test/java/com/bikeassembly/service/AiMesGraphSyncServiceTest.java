package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.bikeassembly.entity.BaseBom;
import com.bikeassembly.entity.BaseEquipment;
import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.entity.BaseProcess;
import com.bikeassembly.entity.BaseRoute;
import com.bikeassembly.entity.BaseWorkUnit;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.entity.QmsDefect;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.mapper.BaseBomMapper;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.BaseProcessMapper;
import com.bikeassembly.mapper.BaseRouteMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import com.bikeassembly.mapper.QmsDefectMapper;
import com.bikeassembly.mapper.QmsInspectionMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiMesGraphSyncServiceTest {
    @Test
    void syncWritesVerifiedMesReferencesAndScopesLiveEdges() {
        AiKnowledgeGraphService graph = mock(AiKnowledgeGraphService.class);
        when(graph.isEnabled()).thenReturn(true);
        BaseItemMapper items = mock(BaseItemMapper.class);
        BaseBomMapper boms = mock(BaseBomMapper.class);
        BaseRouteMapper routes = mock(BaseRouteMapper.class);
        BaseProcessMapper processes = mock(BaseProcessMapper.class);
        BaseEquipmentMapper equipment = mock(BaseEquipmentMapper.class);
        BaseWorkUnitMapper units = mock(BaseWorkUnitMapper.class);
        ProWorkOrderMapper orders = mock(ProWorkOrderMapper.class);
        ProWorkProcessMapper executions = mock(ProWorkProcessMapper.class);
        QmsInspectionMapper inspections = mock(QmsInspectionMapper.class);
        QmsDefectMapper defects = mock(QmsDefectMapper.class);

        BaseItem product = item(1L, "BIKE-1", "Bike");
        BaseItem component = item(2L, "PART-2", "Frame");
        when(items.selectList(any())).thenReturn(List.of(product, component));
        BaseBom bom = new BaseBom();
        bom.setBomId(5L);
        bom.setBomCode("BOM-5");
        bom.setVersion("A");
        bom.setItemId(1L);
        bom.setDetailsJson("[{\"itemId\":2,\"qty\":2,\"unit\":\"pcs\"}]");
        when(boms.selectList(any())).thenReturn(List.of(bom));
        BaseProcess process = new BaseProcess();
        process.setProcessId(8L);
        process.setProcessCode("PROC-8");
        process.setProcessName("Assembly");
        when(processes.selectList(any())).thenReturn(List.of(process));
        BaseRoute route = new BaseRoute();
        route.setRouteId(7L);
        route.setRouteCode("ROUTE-7");
        route.setItemId(1L);
        route.setStepsJson("[{\"processId\":8,\"stepSeq\":1,\"needQc\":true}]");
        when(routes.selectList(any())).thenReturn(List.of(route));
        BaseEquipment machine = new BaseEquipment();
        machine.setEquipmentId(9L);
        machine.setEquipmentCode("EQ-9");
        machine.setEquipmentName("Assembly station");
        when(equipment.selectList(any())).thenReturn(List.of(machine));
        BaseWorkUnit unit = new BaseWorkUnit();
        unit.setUnitId(11L);
        unit.setUnitCode("UNIT-11");
        unit.setUnitName("Assembly line");
        unit.setLeader("must not be indexed");
        when(units.selectList(any())).thenReturn(List.of(unit));
        ProWorkOrder order = new ProWorkOrder();
        order.setWorkOrderId(12L);
        order.setWorkOrderNo("WO-12");
        order.setItemId(1L);
        order.setRouteId(7L);
        order.setWorkUnitId(11L);
        order.setAssigneeUserId(42L);
        order.setStatus("IN_PROGRESS");
        when(orders.selectList(any())).thenReturn(List.of(order));
        ProWorkProcess execution = new ProWorkProcess();
        execution.setProcessRecordId(14L);
        execution.setWorkOrderId(12L);
        execution.setProcessId(8L);
        execution.setEquipmentId(9L);
        execution.setStepSeq(1);
        execution.setStatus("COMPLETED");
        execution.setOperator("must not be indexed");
        when(executions.selectList(any())).thenReturn(List.of(execution));
        QmsInspection inspection = new QmsInspection();
        inspection.setInspectionId(15L);
        inspection.setInspectionNo("QC-15");
        inspection.setWorkOrderId(12L);
        inspection.setResult("PASS");
        inspection.setInspectionRound(1);
        inspection.setInspector("must not be indexed");
        when(inspections.selectList(any())).thenReturn(List.of(inspection));
        QmsDefect defect = new QmsDefect();
        defect.setDefectId(16L);
        defect.setInspectionId(15L);
        defect.setWorkOrderId(12L);
        defect.setProcessId(8L);
        defect.setDefectType("scratch");
        defect.setQty(BigDecimal.ONE);
        defect.setStatus("OPEN");
        when(defects.selectList(any())).thenReturn(List.of(defect));

        AiMesGraphSyncService service = new AiMesGraphSyncService(graph, items, boms, routes, processes,
                equipment, units, orders, executions, inspections, defects, new ObjectMapper());
        AiMesGraphSyncService.GraphSyncResult result = service.sync();

        ArgumentCaptor<List<Map<String, Object>>> entities = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<Map<String, Object>>> relations = ArgumentCaptor.forClass(List.class);
        verify(graph).replaceMesSnapshot(entities.capture(), relations.capture());
        assertEquals(2, result.itemCount());
        assertEquals(10, result.graphNodes());
        assertTrue(result.graphRelations() >= 10);
        assertTrue(relations.getValue().stream().anyMatch(edge -> "MASTER".equals(edge.get("dataScope"))
                && String.valueOf(edge.get("source")).startsWith("MES:base_bom:")));
        Map<String, Object> liveOrderEdge = relations.getValue().stream()
                .filter(edge -> "MES".equals(edge.get("dataScope")) && edge.containsKey("workUnitId"))
                .findFirst().orElseThrow();
        assertEquals(11L, liveOrderEdge.get("workUnitId"));
        assertEquals(42L, liveOrderEdge.get("assigneeUserId"));
        assertFalse(entities.getValue().stream().anyMatch(node -> String.valueOf(node.get("name")).contains("must not")));
        assertFalse(relations.getValue().stream().anyMatch(edge -> edge.containsKey("operator") || edge.containsKey("inspector")));
    }

    @Test
    void malformedMasterJsonFailsBeforeReplacingTheCurrentGraph() {
        AiKnowledgeGraphService graph = mock(AiKnowledgeGraphService.class);
        when(graph.isEnabled()).thenReturn(true);
        BaseBomMapper boms = mock(BaseBomMapper.class);
        BaseBom bom = new BaseBom();
        bom.setBomId(1L);
        bom.setDetailsJson("not-json");
        when(boms.selectList(any())).thenReturn(List.of(bom));
        AiMesGraphSyncService service = new AiMesGraphSyncService(graph,
                empty(BaseItemMapper.class), boms, empty(BaseRouteMapper.class), empty(BaseProcessMapper.class),
                empty(BaseEquipmentMapper.class), empty(BaseWorkUnitMapper.class), empty(ProWorkOrderMapper.class),
                empty(ProWorkProcessMapper.class), empty(QmsInspectionMapper.class), empty(QmsDefectMapper.class),
                new ObjectMapper());

        assertThrows(IllegalStateException.class, service::sync);
        verify(graph, org.mockito.Mockito.never()).replaceMesSnapshot(any(), any());
    }

    private static BaseItem item(long id, String code, String name) {
        BaseItem value = new BaseItem();
        value.setItemId(id);
        value.setItemCode(code);
        value.setItemName(name);
        return value;
    }

    private static <T> T empty(Class<T> type) {
        T mapper = mock(type);
        when(((com.baomidou.mybatisplus.core.mapper.BaseMapper<?>) mapper).selectList(any(Wrapper.class)))
                .thenReturn(List.of());
        return mapper;
    }
}
