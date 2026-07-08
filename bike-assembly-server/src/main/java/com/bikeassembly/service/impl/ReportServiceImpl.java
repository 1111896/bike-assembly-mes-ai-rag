package com.bikeassembly.service.impl;

import com.bikeassembly.dto.report.AndonReportDTO;
import com.bikeassembly.dto.report.EquipmentRepairReportDTO;
import com.bikeassembly.dto.report.InventoryReportDTO;
import com.bikeassembly.dto.report.QualityReportDTO;
import com.bikeassembly.dto.report.WorkOrderReportDTO;
import com.bikeassembly.mapper.ReportMapper;
import com.bikeassembly.service.ReportService;
import com.bikeassembly.vo.report.AndonReportExcelVO;
import com.bikeassembly.vo.report.AndonReportVO;
import com.bikeassembly.vo.report.EquipmentRepairReportExcelVO;
import com.bikeassembly.vo.report.EquipmentRepairReportVO;
import com.bikeassembly.vo.report.InventoryReportExcelVO;
import com.bikeassembly.vo.report.InventoryReportVO;
import com.bikeassembly.vo.report.QualityReportExcelVO;
import com.bikeassembly.vo.report.QualityReportVO;
import com.bikeassembly.vo.report.WorkOrderReportExcelVO;
import com.bikeassembly.vo.report.WorkOrderReportVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class ReportServiceImpl implements ReportService {

    @Autowired
    private ReportMapper reportMapper;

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

    // ========== 导出（VO → ExcelVO 映射）==========

    @Override
    public List<WorkOrderReportExcelVO> exportWorkOrderReport(WorkOrderReportDTO dto) {
        List<WorkOrderReportVO> list = queryWorkOrderReport(dto);
        return list.stream().map(vo -> {
            WorkOrderReportExcelVO evo = new WorkOrderReportExcelVO();
            evo.setWorkOrderId(vo.getWorkOrderId());
            evo.setWorkOrderNo(vo.getWorkOrderNo());
            evo.setOrderNo(vo.getOrderNo());
            evo.setItemCode(vo.getItemCode());
            evo.setItemName(vo.getItemName());
            evo.setPlanQty(vo.getPlanQty() != null ? vo.getPlanQty().toString() : "");
            evo.setUnit(vo.getUnit());
            evo.setStatus(vo.getStatus());
            evo.setPlanStartTime(vo.getPlanStartTime() != null ? vo.getPlanStartTime().toString() : "");
            evo.setPlanEndTime(vo.getPlanEndTime() != null ? vo.getPlanEndTime().toString() : "");
            evo.setCreateTime(vo.getCreateTime() != null ? vo.getCreateTime().toString() : "");
            return evo;
        }).toList();
    }

    @Override
    public List<InventoryReportExcelVO> exportInventoryReport(InventoryReportDTO dto) {
        List<InventoryReportVO> list = queryInventoryReport(dto);
        return list.stream().map(vo -> {
            InventoryReportExcelVO evo = new InventoryReportExcelVO();
            evo.setInventoryId(vo.getInventoryId());
            evo.setItemCode(vo.getItemCode());
            evo.setItemName(vo.getItemName());
            evo.setLocationCode(vo.getLocationCode());
            evo.setLocationName(vo.getLocationName());
            evo.setQuantity(vo.getQuantity() != null ? vo.getQuantity().toString() : "");
            evo.setLockedQuantity(vo.getLockedQuantity() != null ? vo.getLockedQuantity().toString() : "");
            evo.setUnit(vo.getUnit());
            evo.setBatchNo(vo.getBatchNo());
            evo.setUpdateTime(vo.getUpdateTime() != null ? vo.getUpdateTime().toString() : "");
            return evo;
        }).toList();
    }

    @Override
    public List<QualityReportExcelVO> exportQualityReport(QualityReportDTO dto) {
        List<QualityReportVO> list = queryQualityReport(dto);
        return list.stream().map(vo -> {
            QualityReportExcelVO evo = new QualityReportExcelVO();
            evo.setInspectionId(vo.getInspectionId());
            evo.setInspectionNo(vo.getInspectionNo());
            evo.setWorkOrderNo(vo.getWorkOrderNo());
            evo.setItemCode(vo.getItemCode());
            evo.setItemName(vo.getItemName());
            evo.setResult(vo.getResult());
            evo.setInspector(vo.getInspector());
            evo.setInspectionTime(vo.getInspectionTime() != null ? vo.getInspectionTime().toString() : "");
            evo.setStatus(vo.getStatus());
            return evo;
        }).toList();
    }

    @Override
    public List<EquipmentRepairReportExcelVO> exportEquipmentRepairReport(EquipmentRepairReportDTO dto) {
        List<EquipmentRepairReportVO> list = queryEquipmentRepairReport(dto);
        return list.stream().map(vo -> {
            EquipmentRepairReportExcelVO evo = new EquipmentRepairReportExcelVO();
            evo.setRepairId(vo.getRepairId());
            evo.setEquipmentCode(vo.getEquipmentCode());
            evo.setEquipmentName(vo.getEquipmentName());
            evo.setFaultDesc(vo.getFaultDesc());
            evo.setReportUser(vo.getReportUser());
            evo.setRepairUser(vo.getRepairUser());
            evo.setStatus(vo.getStatus());
            evo.setReportTime(vo.getReportTime() != null ? vo.getReportTime().toString() : "");
            evo.setFinishTime(vo.getFinishTime() != null ? vo.getFinishTime().toString() : "");
            evo.setResultDesc(vo.getResultDesc());
            return evo;
        }).toList();
    }

    @Override
    public List<AndonReportExcelVO> exportAndonReport(AndonReportDTO dto) {
        List<AndonReportVO> list = queryAndonReport(dto);
        return list.stream().map(vo -> {
            AndonReportExcelVO evo = new AndonReportExcelVO();
            evo.setAlertId(vo.getAlertId());
            evo.setAlertNo(vo.getAlertNo());
            evo.setAlertType(vo.getAlertType());
            evo.setAlertLevel(vo.getAlertLevel());
            evo.setUnitName(vo.getUnitName());
            evo.setEquipmentId(vo.getEquipmentId());
            evo.setStatus(vo.getStatus());
            evo.setCreateTime(vo.getCreateTime() != null ? vo.getCreateTime().toString() : "");
            evo.setHandleTime(vo.getHandleTime() != null ? vo.getHandleTime().toString() : "");
            return evo;
        }).toList();
    }
}
