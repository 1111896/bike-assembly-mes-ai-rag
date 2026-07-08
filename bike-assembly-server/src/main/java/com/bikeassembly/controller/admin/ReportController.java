package com.bikeassembly.controller.admin;

import com.alibaba.excel.EasyExcel;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping("/admin/report")
@Slf4j
public class ReportController {

    @Autowired
    private ReportService reportService;

    // ==================== 工单报表 ====================

    @GetMapping("/work-order")
    public Result<List<WorkOrderReportVO>> queryWorkOrder(WorkOrderReportDTO dto) {
        log.info("查询生产工单报表: {}", dto);
        return Result.success(reportService.queryWorkOrderReport(dto));
    }

    @GetMapping("/work-order/export")
    public void exportWorkOrder(WorkOrderReportDTO dto, HttpServletResponse response) {
        try {
            List<WorkOrderReportExcelVO> excelList = reportService.exportWorkOrderReport(dto);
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
            List<InventoryReportExcelVO> excelList = reportService.exportInventoryReport(dto);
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
            List<QualityReportExcelVO> excelList = reportService.exportQualityReport(dto);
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
            List<EquipmentRepairReportExcelVO> excelList = reportService.exportEquipmentRepairReport(dto);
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
            List<AndonReportExcelVO> excelList = reportService.exportAndonReport(dto);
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
