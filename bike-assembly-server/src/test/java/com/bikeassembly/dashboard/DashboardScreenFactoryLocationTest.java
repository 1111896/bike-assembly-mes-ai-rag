package com.bikeassembly.dashboard;

import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.DashboardScreenQueryDTO;
import com.bikeassembly.mapper.DashboardScreenMapper;
import com.bikeassembly.service.SysConfigService;
import com.bikeassembly.service.impl.DashboardScreenServiceImpl;
import com.bikeassembly.vo.DashboardScreenVO;
import com.bikeassembly.vo.SysConfigVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DashboardScreenFactoryLocationTest {
    private final DashboardScreenMapper mapper = mock(DashboardScreenMapper.class);
    private final SysConfigService configs = mock(SysConfigService.class);
    private DashboardScreenServiceImpl service;

    @BeforeEach
    void setUp() {
        BaseContext.setCurrentId(42L);
        BaseContext.setCurrentDataScope("ALL");
        when(mapper.summary(any(), any(), any(), any())).thenReturn(new DashboardScreenVO.Summary());
        DashboardScreenVO.Equipment equipment = new DashboardScreenVO.Equipment();
        when(mapper.equipment(any(), any())).thenReturn(equipment);
        when(mapper.quality(any(), any(), any(), any())).thenReturn(new DashboardScreenVO.Quality());
        when(mapper.plannedTrend(any(), any(), any(), any())).thenReturn(List.of());
        when(mapper.completedTrend(any(), any(), any(), any())).thenReturn(List.of());
        when(mapper.qualityTrend(any(), any(), any(), any())).thenReturn(List.of());
        when(mapper.processes(any(), any())).thenReturn(List.of());
        when(mapper.processCycleTimes(any(), any(), any(), any())).thenReturn(List.of());
        when(mapper.workOrders(any(), any(), any(), any())).thenReturn(List.of());
        when(mapper.alerts(any(), any(), any())).thenReturn(List.of());
        when(mapper.defects(any(), any(), any(), any())).thenReturn(List.of());
        when(mapper.materialCoverage(any(), any())).thenReturn(List.of());
        when(mapper.equipmentAssets(any(), any())).thenReturn(List.of());
        when(mapper.workUnits(any(), any())).thenReturn(List.of());
        service = new DashboardScreenServiceImpl(mapper, configs);
    }

    @AfterEach
    void clearContext() { BaseContext.removeAll(); }

    @Test
    void configuredValidCoordinatesAreIncludedInSnapshot() {
        config("mes.factory.name", "示范装配厂");
        config("mes.factory.latitude", "31.2304");
        config("mes.factory.longitude", "121.4737");

        DashboardScreenVO.FactoryLocation location = service.screen(query()).getFactoryLocation();

        assertNotNull(location);
        assertEquals("示范装配厂", location.getName());
        assertEquals(31.2304, location.getLatitude());
        assertEquals(121.4737, location.getLongitude());
    }

    @Test
    void outOfRangeCoordinatesDoNotCreateAMapPoint() {
        config("mes.factory.name", "示范装配厂");
        config("mes.factory.latitude", "91");
        config("mes.factory.longitude", "121.4737");

        assertNull(service.screen(query()).getFactoryLocation());
    }

    @Test
    void monthPeriodUsesCalendarMonthAndKeepsInventoryOutOfSelfScope() {
        DashboardScreenQueryDTO query = query();
        query.setPeriod("month");
        DashboardScreenVO screen = service.screen(query);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));

        assertEquals("month", screen.getPeriod());
        assertEquals(today.withDayOfMonth(1), screen.getStartDate());
        assertEquals(today, screen.getEndDate());
        verify(mapper).plannedTrend(isNull(), isNull(), eq(today.withDayOfMonth(1).atStartOfDay()),
                eq(today.plusDays(1).atStartOfDay()));
        verify(mapper).materialCoverage(isNull(), isNull());

        clearInvocations(mapper);
        BaseContext.setCurrentDataScope("SELF");
        service.screen(query());
        verify(mapper, never()).materialCoverage(any(), any());
    }

    private DashboardScreenQueryDTO query() {
        return new DashboardScreenQueryDTO();
    }

    private void config(String key, String value) {
        SysConfigVO config = new SysConfigVO();
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setStatus("0");
        when(configs.getByKey(key)).thenReturn(config);
    }
}
