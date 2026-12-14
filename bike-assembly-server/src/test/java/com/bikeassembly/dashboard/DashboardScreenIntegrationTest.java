package com.bikeassembly.dashboard;

import com.bikeassembly.AbstractMySqlContainerIntegrationTest;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.DashboardScreenQueryDTO;
import com.bikeassembly.service.DashboardScreenService;
import com.bikeassembly.vo.DashboardScreenVO;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Actual MySQL 8 mapper queries; unique fixtures are rolled back after each test. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DashboardScreenIntegrationTest extends AbstractMySqlContainerIntegrationTest {
    @Autowired private DashboardScreenService service;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Validator validator;
    private final long owner = 908870001L;
    private String prefix;
    private long rootUnit;
    private long station;
    private long item;
    private long component;
    private long process;
    private long activeOrder;
    private long otherOrder;
    private LocalDateTime now;

    @BeforeEach
    void seed() {
        prefix = "SCR_" + UUID.randomUUID().toString().substring(0, 8);
        now = LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);
        rootUnit = unit("W", 0L, "车间");
        long line = unit("L", rootUnit, "产线");
        station = unit("S", line, "工位");
        jdbc.update("INSERT INTO base_item(item_code,item_name,item_type,unit,status) VALUES (?,?, 'P','台','0')", prefix, "看板测试产品");
        item = id("base_item", "item_id", "item_code", prefix);
        jdbc.update("INSERT INTO base_process(process_code,process_name,standard_minutes,status) VALUES (?,?,8,'0')", prefix, "看板测试工序");
        process = id("base_process", "process_id", "process_code", prefix);
        jdbc.update("INSERT INTO base_item(item_code,item_name,item_type,unit,status) VALUES (?,?, 'M','件','0')", prefix + "-PART", "看板测试部件");
        component = id("base_item", "item_id", "item_code", prefix + "-PART");
        long yesterday = order("past", "2", owner, now.minusDays(1));
        long today = order("today", "2", owner, now);
        activeOrder = order("active", "1", owner, null);
        otherOrder = order("other", "1", owner + 1, null);
        order("future", "2", owner, now.plusDays(1));
        long available = equipment("ok", "0", "0");
        long fault = equipment("fault", "0", "1");
        equipment("disabled", "1", "0");
        jdbc.update("INSERT INTO base_bom(item_id,bom_code,version,details_json,status) VALUES (?,?, 'V1', ?, '0')",
                item, prefix + "-BOM", "[{\"itemId\":" + component + ",\"qty\":2}]");
        jdbc.update("INSERT INTO wms_location(location_code,location_name,location_type,status) VALUES (?,?,'W','0')",
                prefix + "-LOC", "看板测试仓库");
        long location = id("wms_location", "location_id", "location_code", prefix + "-LOC");
        jdbc.update("INSERT INTO wms_inventory(item_id,location_id,qty,locked_qty,batch_no) VALUES (?,?,100,30,?)",
                component, location, prefix + "-LOT");
        step(activeOrder, 1, "2", available);
        step(activeOrder, 2, "1", available);
        step(otherOrder, 1, "6", fault);
        // Multiple steps must not multiply completed work-order counts.
        step(today, 1, "2", available);
        step(today, 2, "2", available);
        jdbc.update("INSERT INTO pro_work_process(work_order_id,process_id,step_seq,status,report_qty,end_time) VALUES (?,?,1,'2',10,?)",
                yesterday, process, now.minusDays(1));
        inspection(yesterday, "P", 1, "2", now.minusDays(1));
        inspection(activeOrder, "F", 1, "2", now.minusDays(1));
        inspection(activeOrder, "P", 2, "2", now.minusDays(1));
        inspection(activeOrder, "P", 1, "1", now.minusDays(1));
        inspection(activeOrder, "P", 1, "2", now.plusDays(1));
        inspection(activeOrder, "P", 1, "2", now.minusDays(40));
        jdbc.update("INSERT INTO qms_defect(work_order_id,defect_type,qty,status,create_time) VALUES (?, '制动异常',2,'0',?)", activeOrder, now.minusDays(1));
        jdbc.update("INSERT INTO andon_alert(alert_no,work_order_id,unit_id,alert_type,alert_level,status,reporter_user_id,create_time) VALUES (?,?,?,'缺料','2','0',?,?)", prefix, activeOrder, station, owner, now);
        BaseContext.setCurrentDataScope("ALL");
        BaseContext.setCurrentId(owner);
    }

    @AfterEach
    void clearContext() { BaseContext.removeAll(); }

    @Test
    void parentSelectionIncludesDescendantsAndUsesWorkOrdersNotProcessRows() {
        DashboardScreenVO screen = screen(rootUnit);
        assertEquals(2, screen.getSummary().getActiveWorkOrders());
        assertEquals(1, screen.getSummary().getTodayCompletedWorkOrders());
        assertEquals(2, screen.getTrend().stream().mapToLong(DashboardScreenVO.Trend::getCompleted).sum());
        assertEquals(7, screen.getTrend().size());
        assertEquals(screen.getStartDate().plusDays(6), screen.getEndDate());
        assertEquals(0, screen.getTrend().get(0).getCompleted());
        assertEquals(1, screen.getProcesses().size());
        assertEquals(1, screen.getProcesses().get(0).getRunning());
        assertEquals(1, screen.getProcesses().get(0).getAbnormal());
        assertEquals(2, screen.getWorkOrders().stream().filter(o -> o.getWorkOrderId() == activeOrder).findFirst().orElseThrow().getTotalSteps());
        assertEquals(1, screen.getAlerts().size());
        assertEquals(1, screen.getDefects().get(0).getValue());
        assertEquals(new BigDecimal("2.0000"), screen.getDefects().get(0).getQuantity());
        assertEquals(8, screen.getProcesses().get(0).getStandardMinutes());
        assertEquals(new BigDecimal("5.0"), screen.getProcesses().get(0).getAverageMinutes());
        DashboardScreenVO.MaterialCoverage material = screen.getMaterialCoverage().get(0);
        assertEquals(component, material.getItemId());
        assertEquals(new BigDecimal("40.0000"), material.getRequiredQty());
        assertEquals(new BigDecimal("70.0000"), material.getAvailableQty());
        assertEquals(new BigDecimal("175.0"), material.getCoverageRate());
        assertEquals(3, screen.getEquipmentAssets().size());
        DashboardScreenVO.WorkUnit station = screen.getWorkUnits().stream()
                .filter(unit -> unit.getUnitId() == this.station).findFirst().orElseThrow();
        assertEquals(1, station.getActiveWorkOrders());
        assertEquals(1, station.getOpenAlerts());
        assertEquals(1, station.getAvailableEquipment());
        assertEquals(0, station.getFaultEquipment());
        assertTrue(screen.getWorkUnits().stream().anyMatch(unit -> unit.getUnitId() == rootUnit));
    }

    @Test
    void initialQualityExcludesReinspectionUnconfirmedAndFutureSamples() {
        DashboardScreenVO screen = screen(rootUnit);
        assertEquals(2, screen.getQuality().getInspected());
        assertEquals(1, screen.getQuality().getPassed());
        assertEquals(new BigDecimal("50.0"), screen.getQuality().getFirstPassRate());
        assertEquals(2, screen.getTrend().stream().mapToLong(DashboardScreenVO.Trend::getInspected).sum());
        assertEquals(new BigDecimal("50.0"), screen.getEquipment().getAvailabilityRate());
        assertEquals(1, screen.getEquipment().getDisabled());
    }

    @Test
    void selfScopeCannotSeeOtherUsersOrdersOrTheirDevices() {
        BaseContext.setCurrentDataScope("SELF");
        DashboardScreenVO screen = screen(rootUnit);
        assertEquals("SELF", screen.getDataScope());
        assertEquals(1, screen.getSummary().getActiveWorkOrders());
        assertTrue(screen.getWorkOrders().stream().noneMatch(o -> o.getWorkOrderId() == otherOrder));
        assertEquals(0, screen.getProcesses().get(0).getAbnormal());
        assertEquals(0, screen.getEquipment().getFault());
        assertTrue(screen.getMaterialCoverage().isEmpty());
        assertTrue(screen.getEquipmentAssets().stream().noneMatch(asset -> asset.getOpenRepairs() > 0));
        assertEquals(new BigDecimal("100.0"), screen.getEquipment().getAvailabilityRate());
        assertTrue(screen.getWorkUnits().stream().anyMatch(unit -> unit.getUnitId() == rootUnit));
        DashboardScreenVO.WorkUnit station = screen.getWorkUnits().stream()
                .filter(unit -> unit.getUnitId() == this.station).findFirst().orElseThrow();
        assertEquals(1, station.getActiveWorkOrders());
        assertEquals(0, station.getFaultEquipment());
    }

    @Test
    void missingIdentityFailsClosedAndEmptyRatiosAreNotOneHundredPercent() {
        BaseContext.removeAll();
        DashboardScreenVO screen = screen(rootUnit);
        assertEquals(0, screen.getSummary().getActiveWorkOrders());
        assertEquals(0, screen.getSummary().getOpenAlerts());
        assertTrue(screen.getWorkOrders().isEmpty());
        assertTrue(screen.getWorkUnits().isEmpty());
        assertTrue(screen.getProcesses().isEmpty());
        assertNull(screen.getQuality().getFirstPassRate());
        assertNull(screen.getEquipment().getAvailabilityRate());
    }

    @Test
    void aDataScopeWithoutAnAuthenticatedIdentityDoesNotGrantAllRecords() {
        BaseContext.removeCurrentId();
        assertEquals(0, screen(rootUnit).getSummary().getActiveWorkOrders());
    }

    @Test
    void unknownUnitProducesCalendarWithZeroValuesAndNoLeakedRows() {
        DashboardScreenVO screen = screen(Long.MAX_VALUE);
        assertEquals(7, screen.getTrend().size());
        assertTrue(screen.getTrend().stream().allMatch(p -> p.getCompleted() == 0 && p.getPlanned() == 0));
        assertEquals(0, screen.getSummary().getPendingInspections());
        assertTrue(screen.getAlerts().isEmpty());
        assertTrue(screen.getDefects().isEmpty());
        assertTrue(screen.getMaterialCoverage().isEmpty());
    }

    @Test
    void monthPeriodUsesCurrentCalendarMonthWithoutChangingLegacyDaysDefault() {
        DashboardScreenQueryDTO query = new DashboardScreenQueryDTO();
        query.setPeriod("month");
        query.setWorkUnitId(rootUnit);

        DashboardScreenVO screen = service.screen(query);

        assertEquals("month", screen.getPeriod());
        assertEquals(now.toLocalDate().withDayOfMonth(1), screen.getStartDate());
        assertEquals(now.toLocalDate(), screen.getEndDate());
        assertEquals(now.getDayOfMonth(), screen.getTrend().size());
        assertEquals(7, service.screen(new DashboardScreenQueryDTO()).getTrend().size());
    }

    @Test
    void missingBomAndMalformedComponentRowsAreIgnoredAndLockedStockIsNotAvailable() {
        String missingCode = prefix + "missing-bom-product";
        jdbc.update("INSERT INTO base_item(item_code,item_name,item_type,unit,status) VALUES (?,?, 'P','台','0')",
                missingCode, "无BOM产品");
        long missingItem = id("base_item", "item_id", "item_code", missingCode);
        jdbc.update("INSERT INTO pro_work_order(work_order_no,item_id,plan_qty,unit,work_unit_id,assignee_user_id,status,plan_end_time) VALUES (?,?,10,'台',?,?,'1',?)",
                prefix + "missing-bom-order", missingItem, station, owner, now.plusDays(1));
        jdbc.update("UPDATE base_bom SET details_json=? WHERE item_id=? AND status='0'",
                "[{\"itemId\":" + component + ",\"qty\":2},{\"itemId\":" + component + "}]", item);

        DashboardScreenVO screen = screen(rootUnit);

        assertEquals(1, screen.getMaterialCoverage().size());
        DashboardScreenVO.MaterialCoverage material = screen.getMaterialCoverage().get(0);
        assertEquals(component, material.getItemId());
        assertEquals(new BigDecimal("40.0000"), material.getRequiredQty());
        assertEquals(new BigDecimal("70.0000"), material.getAvailableQty());
        assertEquals(new BigDecimal("5.0"), screen.getProcesses().get(0).getAverageMinutes());
    }

    @Test
    void queryRejectsUnboundedRangesAndNonPositiveUnits() {
        DashboardScreenQueryDTO query = new DashboardScreenQueryDTO();
        query.setDays(31);
        query.setWorkUnitId(0L);
        assertEquals(2, validator.validate(query).size());
        query.setDays(0);
        query.setWorkUnitId(null);
        assertEquals(1, validator.validate(query).size());
        query.setDays(30);
        assertTrue(validator.validate(query).isEmpty());
        query.setPeriod("month");
        assertTrue(validator.validate(query).isEmpty());
        query.setPeriod("quarter");
        assertEquals(1, validator.validate(query).size());
    }

    private DashboardScreenVO screen(Long unit) {
        DashboardScreenQueryDTO query = new DashboardScreenQueryDTO();
        query.setWorkUnitId(unit);
        return service.screen(query);
    }
    private long unit(String type, Long parent, String suffix) {
        String code = prefix + type;
        jdbc.update("INSERT INTO base_work_unit(unit_code,unit_name,unit_type,parent_id,status) VALUES (?,?,?,?,'0')", code, prefix + suffix, type, parent);
        return id("base_work_unit", "unit_id", "unit_code", code);
    }
    private long order(String suffix, String status, long assigned, LocalDateTime finished) {
        String code = prefix + suffix;
        jdbc.update("INSERT INTO pro_work_order(work_order_no,item_id,plan_qty,unit,work_unit_id,assignee_user_id,status,plan_end_time,actual_end_time) VALUES (?,?,10,'台',?,?,?,?,?)",
                code, item, station, assigned, status, now.minusHours(2), finished);
        return id("pro_work_order", "work_order_id", "work_order_no", code);
    }
    private long equipment(String suffix, String status, String running) {
        String code = prefix + suffix;
        jdbc.update("INSERT INTO base_equipment(equipment_code,equipment_name,unit_id,status,running_status) VALUES (?,?,?,?,?)", code, suffix, station, status, running);
        return id("base_equipment", "equipment_id", "equipment_code", code);
    }
    private void step(long order, int sequence, String status, long equipment) {
        jdbc.update("INSERT INTO pro_work_process(work_order_id,process_id,equipment_id,step_seq,status,report_qty,start_time,end_time) VALUES (?,?,?,?,?,10,?,?)",
                order, process, equipment, sequence, status, now.minusMinutes(5), now);
    }
    private void inspection(long order, String result, int round, String status, LocalDateTime time) {
        jdbc.update("INSERT INTO qms_inspection(inspection_no,work_order_id,process_id,result,inspection_round,status,inspection_time,details_json) VALUES (?,?,?,?,?,?,?,'[]')", prefix + UUID.randomUUID().toString().substring(0, 8), order, process, result, round, status, time);
    }
    private long id(String table, String column, String key, String value) {
        // Identifiers are internal constants; fixture values are always bound parameters.
        return jdbc.queryForObject("SELECT " + column + " FROM " + table + " WHERE " + key + " = ?", Long.class, value);
    }
}
