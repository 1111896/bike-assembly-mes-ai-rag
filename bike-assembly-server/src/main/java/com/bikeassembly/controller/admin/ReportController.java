package com.bikeassembly.controller.admin;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.bikeassembly.dto.report.AndonReportDTO;
import com.bikeassembly.dto.report.EquipmentRepairReportDTO;
import com.bikeassembly.dto.report.InventoryReportDTO;
import com.bikeassembly.dto.report.QualityReportDTO;
import com.bikeassembly.dto.report.WorkOrderReportDTO;
import com.bikeassembly.result.Result;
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
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping("/admin/report")
@Slf4j
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    // ==================== 工单报表 ====================

    @GetMapping("/work-order")
    public Result<List<WorkOrderReportVO>> queryWorkOrder(WorkOrderReportDTO dto) {
        log.info("查询生产工单报表: {}", dto);
        return Result.success(reportService.queryWorkOrderReport(dto));
    }

    @GetMapping("/work-order/export")
    public void exportWorkOrder(WorkOrderReportDTO dto, HttpServletResponse response) {
        try {
            List<WorkOrderReportVO> list = reportService.queryWorkOrderReport(dto);
            List<WorkOrderReportExcelVO> excelList = list.stream().map(vo -> {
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
            setExcelResponse(response, "生产工单报表_" + today());
            EasyExcel.write(response.getOutputStream(), WorkOrderReportExcelVO.class).sheet("工单报表").doWrite(excelList);
        } catch (Exception e) {
            log.error("导出工单报表失败", e);
        }
    }

    // ==================== 库存报表 ====================

    @GetMapping("/inventory")
    public Result<List<InventoryReportVO>> queryInventory(InventoryReportDTO dto) {
        log.info("查询库存报表: {}", dto);
        return Result.success(reportService.queryInventoryReport(dto));
    }

    @GetMapping("/inventory/export")
    public void exportInventory(InventoryReportDTO dto, HttpServletResponse response) {
        try {
            List<InventoryReportVO> list = reportService.queryInventoryReport(dto);
            List<InventoryReportExcelVO> excelList = list.stream().map(vo -> {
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
            setExcelResponse(response, "库存报表_" + today());
            EasyExcel.write(response.getOutputStream(), InventoryReportExcelVO.class).sheet("库存报表").doWrite(excelList);
        } catch (Exception e) {
            log.error("导出库存报表失败", e);
        }
    }

    // ==================== 质检报表 ====================

    @GetMapping("/quality")
    public Result<List<QualityReportVO>> queryQuality(QualityReportDTO dto) {
        log.info("查询质检报表: {}", dto);
        return Result.success(reportService.queryQualityReport(dto));
    }

    @GetMapping("/quality/export")
    public void exportQuality(QualityReportDTO dto, HttpServletResponse response) {
        try {
            List<QualityReportVO> list = reportService.queryQualityReport(dto);
            List<QualityReportExcelVO> excelList = list.stream().map(vo -> {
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
            setExcelResponse(response, "质检报表_" + today());
            EasyExcel.write(response.getOutputStream(), QualityReportExcelVO.class).sheet("质检报表").doWrite(excelList);
        } catch (Exception e) {
            log.error("导出质检报表失败", e);
        }
    }

    // ==================== 设备维修报表 ====================

    @GetMapping("/equipment-repair")
    public Result<List<EquipmentRepairReportVO>> queryEquipmentRepair(EquipmentRepairReportDTO dto) {
        log.info("查询设备维修报表: {}", dto);
        return Result.success(reportService.queryEquipmentRepairReport(dto));
    }

    @GetMapping("/equipment-repair/export")
    public void exportEquipmentRepair(EquipmentRepairReportDTO dto, HttpServletResponse response) {
        try {
            List<EquipmentRepairReportVO> list = reportService.queryEquipmentRepairReport(dto);
            List<EquipmentRepairReportExcelVO> excelList = list.stream().map(vo -> {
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
            setExcelResponse(response, "设备维修报表_" + today());
            EasyExcel.write(response.getOutputStream(), EquipmentRepairReportExcelVO.class).sheet("维修报表").doWrite(excelList);
        } catch (Exception e) {
            log.error("导出设备维修报表失败", e);
        }
    }

    // ==================== 安灯告警报表 ====================

    @GetMapping("/andon")
    public Result<List<AndonReportVO>> queryAndon(AndonReportDTO dto) {
        log.info("查询安灯告警报表: {}", dto);
        return Result.success(reportService.queryAndonReport(dto));
    }

    @GetMapping("/andon/export")
    public void exportAndon(AndonReportDTO dto, HttpServletResponse response) {
        try {
            List<AndonReportVO> list = reportService.queryAndonReport(dto);
            List<AndonReportExcelVO> excelList = list.stream().map(vo -> {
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
            setExcelResponse(response, "安灯告警报表_" + today());
            EasyExcel.write(response.getOutputStream(), AndonReportExcelVO.class).sheet("安灯告警报表").doWrite(excelList);
        } catch (Exception e) {
            log.error("导出安灯告警报表失败", e);
        }
    }

    // ==================== 工具方法 ====================

    private String today() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
    }

    private void setExcelResponse(HttpServletResponse response, String fileName) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename=" + encoded + ".xlsx");
    }
}
