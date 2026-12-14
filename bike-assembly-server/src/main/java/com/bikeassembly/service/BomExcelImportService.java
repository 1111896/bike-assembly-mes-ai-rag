package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.dto.BaseBomDTO;
import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.BaseBomMapper;
import com.bikeassembly.mapper.BaseItemMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class BomExcelImportService {
    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_ROWS = 500;
    private static final List<String> HEADERS = List.of("产品物料ID", "BOM编码", "版本", "子件明细JSON", "状态");

    private final BaseBomMapper bomMapper;
    private final BaseItemMapper itemMapper;
    private final BaseBomService bomService;
    private final ObjectMapper objectMapper;

    public BomExcelImportService(BaseBomMapper bomMapper, BaseItemMapper itemMapper,
                                 BaseBomService bomService, ObjectMapper objectMapper) {
        this.bomMapper = bomMapper;
        this.itemMapper = itemMapper;
        this.bomService = bomService;
        this.objectMapper = objectMapper;
    }

    public Preview preview(MultipartFile file) {
        Parsed parsed = parse(file);
        return new Preview(parsed.rows, parsed.validRows.stream()
                .map(row -> new PreviewRow(row.rowNumber, row.dto.getItemId(), row.dto.getBomCode(),
                        row.dto.getVersion(), row.componentCount)).toList(), parsed.errors);
    }

    @Transactional(rollbackFor = Exception.class)
    public int confirm(MultipartFile file) {
        Parsed parsed = parse(file);
        if (!parsed.errors.isEmpty()) throw new BaseException("BOM 文件存在校验错误，请先修正后重新预览");
        parsed.validRows.forEach(row -> bomService.saveBom(row.dto));
        return parsed.validRows.size();
    }

    private Parsed parse(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BaseException("请上传 Excel 文件");
        if (file.getSize() > MAX_BYTES) throw new BaseException("BOM 文件不能超过 5 MiB");
        List<PreviewError> errors = new ArrayList<>();
        List<ValidRow> validRows = new ArrayList<>();
        Set<String> fileCodes = new HashSet<>();
        int rows = 0;
        try (InputStream input = file.getInputStream(); Workbook workbook = WorkbookFactory.create(input)) {
            if (workbook.getNumberOfSheets() == 0) throw new BaseException("Excel 文件没有工作表");
            var sheet = workbook.getSheetAt(0);
            if (sheet.getLastRowNum() > MAX_ROWS) throw new BaseException("单次导入最多支持 500 行 BOM");
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            Row header = sheet.getRow(0);
            if (header == null || HEADERS.size() != header.getLastCellNum()) {
                throw new BaseException("表头必须为：" + String.join("、", HEADERS));
            }
            for (int i = 0; i < HEADERS.size(); i++) {
                if (!HEADERS.get(i).equals(cell(formatter, header, i))) {
                    throw new BaseException("第 " + (i + 1) + " 列表头应为“" + HEADERS.get(i) + "”");
                }
            }
            for (int index = 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index);
                if (row == null || isBlank(formatter, row)) continue;
                rows++;
                int rowNumber = index + 1;
                try {
                    BaseBomDTO dto = readRow(formatter, row, fileCodes);
                    int componentCount = validateDetails(dto);
                    fileCodes.add(dto.getBomCode().toLowerCase(Locale.ROOT));
                    validRows.add(new ValidRow(rowNumber, dto, componentCount));
                } catch (IllegalArgumentException | IllegalStateException e) {
                    errors.add(new PreviewError(rowNumber, e.getMessage()));
                }
            }
        } catch (BaseException e) {
            throw e;
        } catch (Exception e) {
            throw new BaseException("Excel 文件无法读取，请确认文件格式正确");
        }
        if (rows == 0) errors.add(new PreviewError(0, "文件没有可导入的数据行"));
        return new Parsed(rows, validRows, errors);
    }

    private BaseBomDTO readRow(DataFormatter formatter, Row row, Set<String> fileCodes) {
        String itemIdText = cell(formatter, row, 0);
        String code = cell(formatter, row, 1);
        String version = StringUtils.defaultIfBlank(cell(formatter, row, 2), "V1.0");
        String details = cell(formatter, row, 3);
        String status = StringUtils.defaultIfBlank(cell(formatter, row, 4), "0");
        long itemId;
        try { itemId = Long.parseLong(itemIdText); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("产品物料ID必须是正整数"); }
        if (itemId <= 0 || itemMapper.selectById(itemId) == null) throw new IllegalArgumentException("产品物料不存在");
        if (StringUtils.isBlank(code) || code.length() > 64) throw new IllegalArgumentException("BOM编码不能为空且最多 64 个字符");
        String normalizedCode = code.toLowerCase(Locale.ROOT);
        if (fileCodes.contains(normalizedCode)) throw new IllegalArgumentException("文件内 BOM 编码重复：" + code);
        if (bomMapper.selectCount(new LambdaQueryWrapper<com.bikeassembly.entity.BaseBom>()
                .eq(com.bikeassembly.entity.BaseBom::getBomCode, code)) > 0) {
            throw new IllegalArgumentException("BOM 编码已存在：" + code);
        }
        if (version.length() > 32) throw new IllegalArgumentException("版本最多 32 个字符");
        if (!"0".equals(status) && !"1".equals(status)) throw new IllegalArgumentException("状态只能填写 0（启用）或 1（停用）");
        if (StringUtils.isBlank(details)) throw new IllegalArgumentException("子件明细 JSON 不能为空");
        BaseBomDTO dto = new BaseBomDTO();
        dto.setItemId(itemId);
        dto.setBomCode(code);
        dto.setVersion(version);
        dto.setDetailsJson(details);
        dto.setStatus(status);
        return dto;
    }

    private int validateDetails(BaseBomDTO dto) {
        try {
            JsonNode root = objectMapper.readTree(dto.getDetailsJson());
            if (!root.isArray() || root.isEmpty()) throw new IllegalArgumentException("子件明细必须是非空 JSON 数组");
            for (JsonNode part : root) {
                long itemId = part.path("itemId").asLong(-1);
                BigDecimal qty = part.path("qty").decimalValue();
                String unit = StringUtils.trimToNull(part.path("unit").asText(null));
                BaseItem item = itemId > 0 ? itemMapper.selectById(itemId) : null;
                if (item == null) throw new IllegalArgumentException("子件物料不存在：itemId=" + itemId);
                if (qty.signum() <= 0) throw new IllegalArgumentException("子件数量必须大于 0：" + item.getItemCode());
                if (unit == null || !unit.equals(item.getUnit())) throw new IllegalArgumentException("子件单位与物料主数据不一致：" + item.getItemCode());
            }
            return root.size();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("子件明细 JSON 格式错误");
        }
    }

    private static String cell(DataFormatter formatter, Row row, int column) {
        return StringUtils.trimToEmpty(formatter.formatCellValue(row.getCell(column)));
    }

    private static boolean isBlank(DataFormatter formatter, Row row) {
        for (int i = 0; i < HEADERS.size(); i++) if (StringUtils.isNotBlank(cell(formatter, row, i))) return false;
        return true;
    }

    private record ValidRow(int rowNumber, BaseBomDTO dto, int componentCount) { }
    private record Parsed(int rows, List<ValidRow> validRows, List<PreviewError> errors) { }
    public record Preview(int rowCount, List<PreviewRow> rows, List<PreviewError> errors) { }
    public record PreviewRow(int rowNumber, Long itemId, String bomCode, String version, int componentCount) { }
    public record PreviewError(int rowNumber, String message) { }
}
