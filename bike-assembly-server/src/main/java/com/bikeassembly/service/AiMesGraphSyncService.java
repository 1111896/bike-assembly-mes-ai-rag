package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class AiMesGraphSyncService {
    private final AiKnowledgeGraphService graphService;
    private final BaseItemMapper itemMapper;
    private final BaseBomMapper bomMapper;
    private final BaseRouteMapper routeMapper;
    private final BaseProcessMapper processMapper;
    private final BaseEquipmentMapper equipmentMapper;
    private final BaseWorkUnitMapper workUnitMapper;
    private final ProWorkOrderMapper workOrderMapper;
    private final ProWorkProcessMapper workProcessMapper;
    private final QmsInspectionMapper inspectionMapper;
    private final QmsDefectMapper defectMapper;
    private final ObjectMapper objectMapper;

    public GraphSyncResult sync() {
        if (!graphService.isEnabled()) {
            throw new IllegalStateException("Neo4j 未就绪，无法同步 MES 图谱");
        }
        Snapshot snapshot = buildSnapshot();
        graphService.replaceMesSnapshot(List.copyOf(snapshot.nodes.values()),
                List.copyOf(snapshot.relations.values()));
        return new GraphSyncResult(snapshot.itemCount, snapshot.bomCount, snapshot.routeCount,
                snapshot.processCount, snapshot.equipmentCount, snapshot.workOrderCount,
                snapshot.inspectionCount, snapshot.defectCount, snapshot.nodes.size(),
                snapshot.relations.size(), LocalDateTime.now());
    }

    Snapshot buildSnapshot() {
        List<BaseItem> items = itemMapper.selectList(new QueryWrapper<>());
        List<BaseBom> boms = bomMapper.selectList(new QueryWrapper<>());
        List<BaseRoute> routes = routeMapper.selectList(new QueryWrapper<>());
        List<BaseProcess> processes = processMapper.selectList(new QueryWrapper<>());
        List<BaseEquipment> equipment = equipmentMapper.selectList(new QueryWrapper<>());
        List<BaseWorkUnit> workUnits = workUnitMapper.selectList(new QueryWrapper<>());
        List<ProWorkOrder> workOrders = workOrderMapper.selectList(new QueryWrapper<>());
        List<ProWorkProcess> workProcesses = workProcessMapper.selectList(new QueryWrapper<>());
        List<QmsInspection> inspections = inspectionMapper.selectList(new QueryWrapper<>());
        List<QmsDefect> defects = defectMapper.selectList(new QueryWrapper<>());

        Snapshot snapshot = new Snapshot(items.size(), boms.size(), routes.size(), processes.size(),
                equipment.size(), workOrders.size(), inspections.size(), defects.size());
        Map<Long, BaseItem> itemById = byId(items, BaseItem::getItemId);
        Map<Long, BaseProcess> processById = byId(processes, BaseProcess::getProcessId);
        Map<Long, BaseEquipment> equipmentById = byId(equipment, BaseEquipment::getEquipmentId);
        Map<Long, BaseWorkUnit> workUnitById = byId(workUnits, BaseWorkUnit::getUnitId);
        Map<Long, ProWorkOrder> workOrderById = byId(workOrders, ProWorkOrder::getWorkOrderId);
        Map<Long, QmsInspection> inspectionById = byId(inspections, QmsInspection::getInspectionId);

        items.forEach(item -> snapshot.node(itemId(item.getItemId()),
                named(item.getItemName(), item.getItemCode()), "ITEM", "MES:base_item:" + item.getItemId(), "MASTER"));
        processes.forEach(process -> snapshot.node(processId(process.getProcessId()),
                named(process.getProcessName(), process.getProcessCode()), "PROCESS",
                "MES:base_process:" + process.getProcessId(), "MASTER"));
        equipment.forEach(value -> snapshot.node(equipmentId(value.getEquipmentId()),
                named(value.getEquipmentName(), value.getEquipmentCode()), "EQUIPMENT",
                "MES:base_equipment:" + value.getEquipmentId(), "MASTER"));
        workUnits.forEach(unit -> snapshot.node(workUnitId(unit.getUnitId()),
                named(unit.getUnitName(), unit.getUnitCode()), "WORK_UNIT",
                "MES:base_work_unit:" + unit.getUnitId(), "MASTER"));

        for (BaseBom bom : boms) {
            String bomNode = bomId(bom.getBomId());
            snapshot.node(bomNode, named(bom.getBomCode(), "BOM"), "BOM",
                    "MES:base_bom:" + bom.getBomId(), "MASTER");
            BaseItem parent = itemById.get(bom.getItemId());
            if (parent != null) {
                snapshot.edge("MES:base_bom:" + bom.getBomId(), itemId(parent.getItemId()), bomNode,
                        "HAS_BOM", "base_bom.bom_id=" + bom.getBomId() + " item_id=" + parent.getItemId()
                                + " version=" + clean(bom.getVersion(), 32), null);
            }
            forEachJsonArray(bom.getDetailsJson(), detail -> {
                long childId = detail.path("itemId").asLong(-1);
                BaseItem child = itemById.get(childId);
                if (child == null) return;
                String quantity = detail.path("qty").asText("");
                String unit = detail.path("unit").asText("");
                snapshot.edge("MES:base_bom:" + bom.getBomId(), bomNode, itemId(childId), "USES",
                        "base_bom.bom_id=" + bom.getBomId() + " details_json.itemId=" + childId
                                + " qty=" + clean(quantity, 24) + " " + clean(unit, 16), null);
            });
        }

        for (BaseRoute route : routes) {
            String routeNode = routeId(route.getRouteId());
            snapshot.node(routeNode, named(route.getRouteCode(), "ROUTE"), "ROUTE",
                    "MES:base_route:" + route.getRouteId(), "MASTER");
            BaseItem product = itemById.get(route.getItemId());
            if (product != null) {
                snapshot.edge("MES:base_route:" + route.getRouteId(), itemId(product.getItemId()), routeNode,
                        "ROUTES_THROUGH", "base_route.route_id=" + route.getRouteId()
                                + " item_id=" + product.getItemId(), null);
            }
            forEachJsonArray(route.getStepsJson(), step -> {
                long stepProcessId = step.path("processId").asLong(-1);
                BaseProcess process = processById.get(stepProcessId);
                if (process == null) return;
                int sequence = step.path("stepSeq").asInt(step.path("seq").asInt(0));
                boolean requiresQc = step.path("needQc").asBoolean(false);
                snapshot.edge("MES:base_route:" + route.getRouteId(), routeNode, processId(stepProcessId),
                        "HAS_STEP", "base_route.route_id=" + route.getRouteId() + " stepSeq=" + sequence
                                + " process_id=" + stepProcessId + " needQc=" + requiresQc, null);
            });
        }

        for (ProWorkOrder order : workOrders) {
            String orderNode = workOrderId(order.getWorkOrderId());
            snapshot.node(orderNode, named(order.getWorkOrderNo(), "工单"), "WORK_ORDER",
                    "MES:pro_work_order:" + order.getWorkOrderId(), "MES");
            BaseItem product = itemById.get(order.getItemId());
            if (product != null) {
                snapshot.edge("MES:pro_work_order:" + order.getWorkOrderId(), orderNode, itemId(product.getItemId()),
                        "PRODUCES", "pro_work_order.work_order_id=" + order.getWorkOrderId()
                                + " item_id=" + product.getItemId() + " status=" + clean(order.getStatus(), 32), order);
            }
            BaseRoute route = routeById(routes, order.getRouteId());
            if (route != null) {
                snapshot.edge("MES:pro_work_order:" + order.getWorkOrderId(), orderNode, routeId(route.getRouteId()),
                        "ROUTES_THROUGH", "pro_work_order.work_order_id=" + order.getWorkOrderId()
                                + " route_id=" + route.getRouteId() + " status=" + clean(order.getStatus(), 32), order);
            }
            BaseWorkUnit unit = workUnitById.get(order.getWorkUnitId());
            if (unit != null) {
                snapshot.edge("MES:pro_work_order:" + order.getWorkOrderId(), orderNode, workUnitId(unit.getUnitId()),
                        "ASSIGNED_TO", "pro_work_order.work_order_id=" + order.getWorkOrderId()
                                + " work_unit_id=" + unit.getUnitId(), order);
            }
        }

        for (ProWorkProcess execution : workProcesses) {
            ProWorkOrder order = workOrderById.get(execution.getWorkOrderId());
            BaseProcess process = processById.get(execution.getProcessId());
            if (order == null || process == null) continue;
            String source = "MES:pro_work_process:" + execution.getProcessRecordId();
            snapshot.edge(source, workOrderId(order.getWorkOrderId()), processId(process.getProcessId()), "HAS_STEP",
                    "pro_work_process.process_record_id=" + execution.getProcessRecordId()
                            + " work_order_id=" + order.getWorkOrderId() + " process_id=" + process.getProcessId()
                            + " step_seq=" + execution.getStepSeq() + " status=" + clean(execution.getStatus(), 32), order);
            BaseEquipment machine = equipmentById.get(execution.getEquipmentId());
            if (machine != null) {
                snapshot.edge(source, processId(process.getProcessId()), equipmentId(machine.getEquipmentId()),
                        "ASSIGNED_TO", "pro_work_process.process_record_id=" + execution.getProcessRecordId()
                                + " equipment_id=" + machine.getEquipmentId(), order);
            }
        }

        for (QmsInspection inspection : inspections) {
            ProWorkOrder order = workOrderById.get(inspection.getWorkOrderId());
            if (order == null) continue;
            String inspectionNode = inspectionId(inspection.getInspectionId());
            snapshot.node(inspectionNode, named(inspection.getInspectionNo(), "质检单")
                    + " " + clean(inspection.getResult(), 24), "INSPECTION",
                    "MES:qms_inspection:" + inspection.getInspectionId(), "MES");
            snapshot.edge("MES:qms_inspection:" + inspection.getInspectionId(), workOrderId(order.getWorkOrderId()),
                    inspectionNode, "INSPECTS", "qms_inspection.inspection_id=" + inspection.getInspectionId()
                            + " work_order_id=" + order.getWorkOrderId() + " result=" + clean(inspection.getResult(), 24)
                            + " round=" + inspection.getInspectionRound(), order);
        }

        for (QmsDefect defect : defects) {
            ProWorkOrder order = workOrderById.get(defect.getWorkOrderId());
            if (order == null) continue;
            String defectNode = defectId(defect.getDefectId());
            snapshot.node(defectNode, named(defect.getDefectType(), "质量缺陷"), "DEFECT",
                    "MES:qms_defect:" + defect.getDefectId(), "MES");
            QmsInspection inspection = inspectionById.get(defect.getInspectionId());
            String from = inspection == null ? workOrderId(order.getWorkOrderId())
                    : inspectionId(inspection.getInspectionId());
            snapshot.edge("MES:qms_defect:" + defect.getDefectId(), from, defectNode, "HAS_DEFECT",
                    "qms_defect.defect_id=" + defect.getDefectId() + " work_order_id=" + order.getWorkOrderId()
                            + " process_id=" + defect.getProcessId() + " qty=" + defect.getQty()
                            + " status=" + clean(defect.getStatus(), 32), order);
        }

        return snapshot;
    }

    private void forEachJsonArray(String json, Consumer<JsonNode> consumer) {
        if (json == null || json.isBlank()) return;
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root.isArray()) root.forEach(consumer);
        } catch (Exception e) {
            throw new IllegalStateException("MES 主数据 JSON 格式无效，图谱快照未更新", e);
        }
    }

    private static <T> Map<Long, T> byId(List<T> values, java.util.function.Function<T, Long> id) {
        Map<Long, T> result = new LinkedHashMap<>();
        values.forEach(value -> {
            Long key = id.apply(value);
            if (key != null) result.put(key, value);
        });
        return result;
    }

    private static BaseRoute routeById(List<BaseRoute> routes, Long id) {
        if (id == null) return null;
        return routes.stream().filter(route -> id.equals(route.getRouteId())).findFirst().orElse(null);
    }

    private static String itemId(Long id) { return "mes:item:" + id; }
    private static String bomId(Long id) { return "mes:bom:" + id; }
    private static String routeId(Long id) { return "mes:route:" + id; }
    private static String processId(Long id) { return "mes:process:" + id; }
    private static String equipmentId(Long id) { return "mes:equipment:" + id; }
    private static String workUnitId(Long id) { return "mes:work-unit:" + id; }
    private static String workOrderId(Long id) { return "mes:work-order:" + id; }
    private static String inspectionId(Long id) { return "mes:inspection:" + id; }
    private static String defectId(Long id) { return "mes:defect:" + id; }

    private static String named(String name, String fallback) {
        return clean(name, 120).isBlank() ? clean(fallback, 120) : clean(name, 120);
    }

    private static String clean(String value, int limit) {
        if (value == null) return "";
        String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        return cleaned.length() > limit ? cleaned.substring(0, limit) : cleaned;
    }

    private static final class Snapshot {
        private final Map<String, Map<String, Object>> nodes = new LinkedHashMap<>();
        private final Map<String, Map<String, Object>> relations = new LinkedHashMap<>();
        private final int itemCount;
        private final int bomCount;
        private final int routeCount;
        private final int processCount;
        private final int equipmentCount;
        private final int workOrderCount;
        private final int inspectionCount;
        private final int defectCount;

        private Snapshot(int itemCount, int bomCount, int routeCount, int processCount, int equipmentCount,
                         int workOrderCount, int inspectionCount, int defectCount) {
            this.itemCount = itemCount;
            this.bomCount = bomCount;
            this.routeCount = routeCount;
            this.processCount = processCount;
            this.equipmentCount = equipmentCount;
            this.workOrderCount = workOrderCount;
            this.inspectionCount = inspectionCount;
            this.defectCount = defectCount;
        }

        private void node(String id, String name, String type, String source, String dataScope) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", id);
            node.put("name", clean(name, 120));
            node.put("type", type);
            node.put("scope", "PUBLIC");
            node.put("source", source);
            node.put("dataScope", dataScope);
            nodes.put(id, node);
        }

        private void edge(String source, String from, String to, String type, String evidence, ProWorkOrder order) {
            if (!nodes.containsKey(from) || !nodes.containsKey(to)) return;
            String key = UUID.nameUUIDFromBytes((source + ":" + from + ":" + type + ":" + to)
                    .getBytes(StandardCharsets.UTF_8)).toString();
            Map<String, Object> relation = new LinkedHashMap<>();
            relation.put("relationKey", key);
            relation.put("fromId", from);
            relation.put("toId", to);
            relation.put("type", type);
            relation.put("scope", "PUBLIC");
            relation.put("source", source);
            relation.put("evidence", clean(evidence, 400));
            relation.put("dataScope", order == null ? "MASTER" : "MES");
            if (order != null && order.getWorkUnitId() != null) {
                relation.put("workUnitId", order.getWorkUnitId());
            }
            if (order != null && order.getAssigneeUserId() != null) {
                relation.put("assigneeUserId", order.getAssigneeUserId());
            }
            relations.put(key, relation);
        }
    }

    public record GraphSyncResult(int itemCount, int bomCount, int routeCount, int processCount,
                                  int equipmentCount, int workOrderCount, int inspectionCount, int defectCount,
                                  int graphNodes, int graphRelations, LocalDateTime syncedAt) { }
}
