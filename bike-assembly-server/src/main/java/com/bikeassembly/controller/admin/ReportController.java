package com.bikeassembly.controller.admin;

import com.bikeassembly.annotation.RequirePermission;
import com.bikeassembly.constant.PermissionConstant;
import com.alibaba.excel.EasyExcel;
import com.bikeassembly.dto.report.AndonReportDTO;
import com.bikeassembly.dto.report.EquipmentRepairReportDTO;
import com.bikeassembly.dto.report.InventoryReportDTO;
import com.bikeassembly.dto.report.QualityReportDTO;
import com.bikeassembly.dto.report.WorkOrderReportDTO;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.result.Result;
import com.bikeassembly.service.ReportService;
import com.bikeassembly.service.ReportExcelArtifactWriter;
import com.bikeassembly.service.ReportArchiveService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.bikeassembly.vo.MesReportArchiveVO;

import java.io.IOException;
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
    @Autowired
    private ReportExcelArtifactWriter artifactWriter;
    @Autowired
    private ReportArchiveService archiveService;

    // ==================== 工单报表 ====================

    @GetMapping("/work-order")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_VIEW)
    public Result<PageResult<WorkOrderReportVO>> queryWorkOrder(WorkOrderReportDTO dto) {
        log.info("查询生产工单报表: {}", dto);
        return Result.success(reportService.queryWorkOrderReport(dto));
    }

    @GetMapping("/work-order/export")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_EXPORT)
    public void exportWorkOrder(WorkOrderReportDTO dto, HttpServletResponse response) throws IOException {
        export("work-order", "生产工单报表_" + today() + ".xlsx", dto,
                "工单报表", WorkOrderReportExcelVO.class, reportService.exportWorkOrderReport(dto), response);
    }

    // ==================== 库存报表 ====================

    @GetMapping("/inventory")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_VIEW)
    public Result<PageResult<InventoryReportVO>> queryInventory(InventoryReportDTO dto) {
        log.info("查询库存报表: {}", dto);
        return Result.success(reportService.queryInventoryReport(dto));
    }

    @GetMapping("/inventory/export")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_EXPORT)
    public void exportInventory(InventoryReportDTO dto, HttpServletResponse response) throws IOException {
        export("inventory", "库存报表_" + today() + ".xlsx", dto,
                "库存报表", InventoryReportExcelVO.class, reportService.exportInventoryReport(dto), response);
    }

    // ==================== 质检报表 ====================

    @GetMapping("/quality")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_VIEW)
    public Result<PageResult<QualityReportVO>> queryQuality(QualityReportDTO dto) {
        log.info("查询质检报表: {}", dto);
        return Result.success(reportService.queryQualityReport(dto));
    }

    @GetMapping("/quality/export")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_EXPORT)
    public void exportQuality(QualityReportDTO dto, HttpServletResponse response) throws IOException {
        export("quality", "质检报表_" + today() + ".xlsx", dto,
                "质检报表", QualityReportExcelVO.class, reportService.exportQualityReport(dto), response);
    }

    // ==================== 设备维修报表 ====================

    @GetMapping("/equipment-repair")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_VIEW)
    public Result<PageResult<EquipmentRepairReportVO>> queryEquipmentRepair(EquipmentRepairReportDTO dto) {
        log.info("查询设备维修报表: {}", dto);
        return Result.success(reportService.queryEquipmentRepairReport(dto));
    }

    @GetMapping("/equipment-repair/export")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_EXPORT)
    public void exportEquipmentRepair(EquipmentRepairReportDTO dto, HttpServletResponse response) throws IOException {
        export("equipment-repair", "设备维修报表_" + today() + ".xlsx", dto,
                "维修报表", EquipmentRepairReportExcelVO.class, reportService.exportEquipmentRepairReport(dto), response);
    }

    // ==================== 安灯告警报表 ====================

    @GetMapping("/andon")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_VIEW)
    public Result<PageResult<AndonReportVO>> queryAndon(AndonReportDTO dto) {
        log.info("查询安灯告警报表: {}", dto);
        return Result.success(reportService.queryAndonReport(dto));
    }

    @GetMapping("/andon/export")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_EXPORT)
    public void exportAndon(AndonReportDTO dto, HttpServletResponse response) throws IOException {
        export("andon", "安灯告警报表_" + today() + ".xlsx", dto,
                "安灯告警报表", AndonReportExcelVO.class, reportService.exportAndonReport(dto), response);
    }

    @GetMapping("/archives")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_EXPORT)
    public Result<List<MesReportArchiveVO>> listArchives() {
        return Result.success(archiveService.listMine());
    }

    @GetMapping("/archives/{archiveId}/download")
    @RequirePermission(PermissionConstant.ADMIN_REPORT_EXPORT)
    public ResponseEntity<byte[]> downloadArchive(@PathVariable Long archiveId) {
        ReportArchiveService.Download download = archiveService.download(archiveId);
        String encoded = URLEncoder.encode(download.fileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .header("X-Report-SHA256", java.util.HexFormat.of().formatHex(sha256(download.content())))
                .contentLength(download.content().length)
                .body(download.content());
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

    private <T> void export(String type, String fileName, Object filters, String sheet,
                            Class<T> rowType, List<T> rows, HttpServletResponse response) throws IOException {
        byte[] content = artifactWriter.write(sheet, rowType, rows);
        try {
            archiveService.archive(type, fileName, filters, content);
        } catch (RuntimeException archiveFailure) {
            // Keep the existing synchronous download available if the archive service is temporarily down.
            log.error("即时报表可生成，但历史归档失败：type={}, error={}", type, archiveFailure.toString());
        }
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename=" + encoded);
        response.setHeader("X-Report-SHA256", java.util.HexFormat.of().formatHex(sha256(content)));
        response.setHeader("X-Report-Size", Integer.toString(content.length));
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
    }

    private static byte[] sha256(byte[] content) {
        try { return java.security.MessageDigest.getInstance("SHA-256").digest(content); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
