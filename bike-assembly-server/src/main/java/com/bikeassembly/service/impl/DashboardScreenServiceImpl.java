package com.bikeassembly.service.impl;

import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.DashboardScreenQueryDTO;
import com.bikeassembly.mapper.DashboardScreenMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.service.DashboardScreenService;
import com.bikeassembly.service.SysConfigService;
import com.bikeassembly.vo.DashboardScreenVO;
import com.bikeassembly.vo.DashboardScreenVO.Trend;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardScreenServiceImpl implements DashboardScreenService {
    private final DashboardScreenMapper mapper;
    private final SysConfigService sysConfigService;
    private final BaseWorkUnitMapper workUnitMapper;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Override
    @Transactional(readOnly = true)
    public DashboardScreenVO screen(DashboardScreenQueryDTO query) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        LocalDate today = now.toLocalDate();
        boolean monthly = "month".equals(query.getPeriod());
        LocalDate start = monthly ? today.withDayOfMonth(1) : today.minusDays(query.getDays() - 1L);
        // Missing identity must never turn a restricted query into an unfiltered query.
        boolean all = BaseContext.getCurrentId() != null && "ALL".equals(BaseContext.getCurrentDataScope());
        Long userId = all ? null : (BaseContext.getCurrentId() == null ? -1L : BaseContext.getCurrentId());
        Long unitId = query.getWorkUnitId();
        if (unitId == null && query.getFactoryId() != null) {
            List<Long> factoryRoots = workUnitMapper.selectFactoryRootUnitIds(query.getFactoryId());
            if (factoryRoots.isEmpty()) throw new com.bikeassembly.exception.BaseException("所选厂区没有已配置的车间");
            unitId = factoryRoots.get(0);
        }
        DashboardScreenVO result = new DashboardScreenVO();
        result.setGeneratedAt(now);
        result.setStartDate(start);
        result.setEndDate(today);
        result.setDataScope(all ? "ALL" : "SELF");
        result.setPeriod(monthly ? "month" : "days");
        result.setSummary(mapper.summary(unitId, userId, today.atStartOfDay(), now));
        var equipment = mapper.equipment(unitId, userId);
        equipment.setAvailabilityRate(rate(equipment.getAvailable(), equipment.getAvailable() + equipment.getFault()));
        result.setEquipment(equipment);
        var quality = mapper.quality(unitId, userId, start.atStartOfDay(), now);
        quality.setFirstPassRate(rate(quality.getPassed(), quality.getInspected()));
        result.setQuality(quality);
        result.setTrend(mergeTrend(start, today,
                mapper.plannedTrend(unitId, userId, start.atStartOfDay(), today.plusDays(1).atStartOfDay()),
                mapper.completedTrend(unitId, userId, start.atStartOfDay(), now),
                mapper.qualityTrend(unitId, userId, start.atStartOfDay(), now)));
        List<DashboardScreenVO.ProcessLoad> processes = mapper.processes(unitId, userId);
        Map<Long, DashboardScreenVO.ProcessLoad> cycleTimes = mapper.processCycleTimes(unitId, userId,
                start.atStartOfDay(), now).stream().filter(row -> row.getProcessId() != null)
                .collect(Collectors.toMap(DashboardScreenVO.ProcessLoad::getProcessId, Function.identity()));
        for (DashboardScreenVO.ProcessLoad process : processes) {
            DashboardScreenVO.ProcessLoad cycle = cycleTimes.get(process.getProcessId());
            if (cycle != null) process.setAverageMinutes(cycle.getAverageMinutes());
        }
        result.setProcesses(processes);
        result.setWorkOrders(mapper.workOrders(unitId, userId, start.atStartOfDay(), now));
        result.setAlerts(mapper.alerts(unitId, userId, now));
        result.setDefects(mapper.defects(unitId, userId, start.atStartOfDay(), now));
        result.setMaterialCoverage(all ? mapper.materialCoverage(unitId, null) : List.of());
        result.setEquipmentAssets(mapper.equipmentAssets(unitId, userId));
        result.setWorkUnits(mapper.workUnits(userId, now));
        result.setFactoryLocation(factoryLocation());
        result.setFactories(mapper.factoryMap(userId, unitId, query.getFactoryId(),
                today.atStartOfDay(), now, start.atStartOfDay()));
        return result;
    }

    private DashboardScreenVO.FactoryLocation factoryLocation() {
        try {
            String name = configValue("mes.factory.name");
            Double latitude = coordinate("mes.factory.latitude", -90, 90);
            Double longitude = coordinate("mes.factory.longitude", -180, 180);
            if (name == null || latitude == null || longitude == null) return null;
            DashboardScreenVO.FactoryLocation location = new DashboardScreenVO.FactoryLocation();
            location.setName(name);
            location.setLatitude(latitude);
            location.setLongitude(longitude);
            return location;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private String configValue(String key) {
        var config = sysConfigService.getByKey(key);
        if (config == null || !"0".equals(config.getStatus())
                || config.getConfigValue() == null || config.getConfigValue().isBlank()) return null;
        return config.getConfigValue().trim();
    }

    private Double coordinate(String key, double min, double max) {
        String value = configValue(key);
        if (value == null) return null;
        try {
            double coordinate = Double.parseDouble(value);
            return Double.isFinite(coordinate) && coordinate >= min && coordinate <= max ? coordinate : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private BigDecimal rate(long numerator, long denominator) {
        return denominator == 0 ? null : BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    private List<Trend> mergeTrend(LocalDate start, LocalDate end, List<Trend> planned,
                                  List<Trend> completed, List<Trend> quality) {
        Map<LocalDate, Trend> p = byDate(planned);
        Map<LocalDate, Trend> c = byDate(completed);
        Map<LocalDate, Trend> q = byDate(quality);
        List<Trend> result = new ArrayList<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            Trend point = new Trend();
            point.setDate(date);
            if (p.containsKey(date)) point.setPlanned(p.get(date).getPlanned());
            if (c.containsKey(date)) point.setCompleted(c.get(date).getCompleted());
            if (q.containsKey(date)) {
                point.setInspected(q.get(date).getInspected());
                point.setPassed(q.get(date).getPassed());
            }
            result.add(point);
        }
        return result;
    }

    private Map<LocalDate, Trend> byDate(List<Trend> rows) {
        return rows.stream().collect(Collectors.toMap(Trend::getDate, Function.identity()));
    }
}
