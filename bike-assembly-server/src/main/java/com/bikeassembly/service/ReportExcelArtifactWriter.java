package com.bikeassembly.service;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.time.temporal.TemporalAccessor;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Apache POI writer and read-back integrity check for report exports. */
@Component
@Slf4j
public class ReportExcelArtifactWriter {
    private record Column(Field field, String name, int order) {}

    public <T> byte[] write(String sheetName, Class<T> rowType, List<T> rows) {
        List<Column> columns = Arrays.stream(rowType.getDeclaredFields())
                .filter(field -> field.isAnnotationPresent(ExcelProperty.class))
                .map(field -> {
                    ExcelProperty property = field.getAnnotation(ExcelProperty.class);
                    field.setAccessible(true);
                    String[] value = property.value();
                    return new Column(field, value.length == 0 ? field.getName() : value[0], property.index());
                }).sorted(Comparator.comparingInt(column -> column.order() < 0 ? Integer.MAX_VALUE : column.order()))
                .toList();
        if (columns.isEmpty()) throw new IllegalArgumentException("报表没有可导出的 Excel 列");
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(sheetName);
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            Row header = sheet.createRow(0);
            for (int i = 0; i < columns.size(); i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(columns.get(i).name());
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 18 * 256);
            }
            int rowIndex = 1;
            for (T source : rows) {
                Row row = sheet.createRow(rowIndex++);
                for (int i = 0; i < columns.size(); i++) {
                    Object value = columns.get(i).field().get(source);
                    if (value == null) continue;
                    Cell cell = row.createCell(i);
                    if (value instanceof Number number) cell.setCellValue(number.doubleValue());
                    else if (value instanceof Boolean bool) cell.setCellValue(bool);
                    else cell.setCellValue(value instanceof TemporalAccessor ? value.toString() : value.toString());
                }
            }
            workbook.write(output);
            byte[] bytes = output.toByteArray();
            verify(bytes, columns.size(), rows.size());
            return bytes;
        } catch (Exception e) {
            throw new IllegalStateException("POI 生成或回读报表失败", e);
        }
    }

    private static void verify(byte[] bytes, int expectedColumns, int expectedRows) throws Exception {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            if (header == null || header.getLastCellNum() != expectedColumns
                    || sheet.getLastRowNum() != expectedRows)
                throw new IllegalStateException("Excel 回读行列数与导出数据不一致");
        }
    }
}
