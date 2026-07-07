package com.bikeassembly.service.impl;

import com.bikeassembly.dto.report.AndonReportDTO;
import com.bikeassembly.dto.report.EquipmentRepairReportDTO;
import com.bikeassembly.dto.report.InventoryReportDTO;
import com.bikeassembly.dto.report.QualityReportDTO;
import com.bikeassembly.dto.report.WorkOrderReportDTO;
import com.bikeassembly.mapper.ReportMapper;
import com.bikeassembly.service.ReportService;
import com.bikeassembly.vo.report.AndonReportVO;
import com.bikeassembly.vo.report.EquipmentRepairReportVO;
import com.bikeassembly.vo.report.InventoryReportVO;
import com.bikeassembly.vo.report.QualityReportVO;
import com.bikeassembly.vo.report.WorkOrderReportVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final ReportMapper reportMapper;

    @Override
    public List<WorkOrderReportVO> queryWorkOrderReport(WorkOrderReportDTO dto) {
        return reportMapper.queryWorkOrderReport(dto);
    }

    @Override
    public List<InventoryReportVO> queryInventoryReport(InventoryReportDTO dto) {
        return reportMapper.queryInventoryReport(dto);
    }

    @Override
    public List<QualityReportVO> queryQualityReport(QualityReportDTO dto) {
        return reportMapper.queryQualityReport(dto);
    }

    @Override
    public List<EquipmentRepairReportVO> queryEquipmentRepairReport(EquipmentRepairReportDTO dto) {
        return reportMapper.queryEquipmentRepairReport(dto);
    }

    @Override
    public List<AndonReportVO> queryAndonReport(AndonReportDTO dto) {
        return reportMapper.queryAndonReport(dto);
    }
}
