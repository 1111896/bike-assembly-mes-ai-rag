package com.bikeassembly.mapper;

import com.bikeassembly.dto.report.AndonReportDTO;
import com.bikeassembly.dto.report.EquipmentRepairReportDTO;
import com.bikeassembly.dto.report.InventoryReportDTO;
import com.bikeassembly.dto.report.QualityReportDTO;
import com.bikeassembly.dto.report.WorkOrderReportDTO;
import com.bikeassembly.vo.report.AndonReportVO;
import com.bikeassembly.vo.report.EquipmentRepairReportVO;
import com.bikeassembly.vo.report.InventoryReportVO;
import com.bikeassembly.vo.report.QualityReportVO;
import com.bikeassembly.vo.report.WorkOrderReportVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ReportMapper {

    List<WorkOrderReportVO> queryWorkOrderReport(WorkOrderReportDTO dto);

    List<InventoryReportVO> queryInventoryReport(InventoryReportDTO dto);

    List<QualityReportVO> queryQualityReport(QualityReportDTO dto);

    List<EquipmentRepairReportVO> queryEquipmentRepairReport(EquipmentRepairReportDTO dto);

    List<AndonReportVO> queryAndonReport(AndonReportDTO dto);
}
