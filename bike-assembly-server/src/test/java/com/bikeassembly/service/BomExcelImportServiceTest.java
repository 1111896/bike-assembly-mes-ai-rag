package com.bikeassembly.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.mapper.BaseBomMapper;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.service.BomExcelImportService.Preview;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BomExcelImportServiceTest {
    @Test
    void rejectsInvalidRowsDuringPreviewAndDoesNotWriteAnythingOnConfirm() throws Exception {
        BaseBomMapper bomMapper = mock(BaseBomMapper.class);
        BaseItemMapper itemMapper = mock(BaseItemMapper.class);
        BaseBomService bomService = mock(BaseBomService.class);
        when(bomMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(itemMapper.selectById(1L)).thenReturn(item(1L, "成品", "台"));
        when(itemMapper.selectById(2L)).thenReturn(item(2L, "车架", "件"));
        BomExcelImportService importer = new BomExcelImportService(
                bomMapper, itemMapper, bomService, new ObjectMapper());
        MockMultipartFile file = new MockMultipartFile("file", "bom.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", workbook("0"));

        Preview preview = importer.preview(file);
        assertEquals(1, preview.rowCount());
        assertTrue(preview.rows().isEmpty());
        assertEquals(1, preview.errors().size());
        assertTrue(preview.errors().get(0).message().contains("数量必须大于 0"));
        assertThrows(RuntimeException.class, () -> importer.confirm(file));
        verifyNoInteractions(bomService);
    }

    @Test
    void previewsAndConfirmsAValidBomRow() throws Exception {
        BaseBomMapper bomMapper = mock(BaseBomMapper.class);
        BaseItemMapper itemMapper = mock(BaseItemMapper.class);
        BaseBomService bomService = mock(BaseBomService.class);
        when(bomMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(itemMapper.selectById(1L)).thenReturn(item(1L, "成品", "台"));
        when(itemMapper.selectById(2L)).thenReturn(item(2L, "车架", "件"));
        BomExcelImportService importer = new BomExcelImportService(
                bomMapper, itemMapper, bomService, new ObjectMapper());
        MockMultipartFile file = new MockMultipartFile("file", "bom.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", workbook("1"));

        Preview preview = importer.preview(file);
        assertEquals(1, preview.rowCount());
        assertEquals(1, preview.rows().size());
        assertTrue(preview.errors().isEmpty());
        assertEquals(1, preview.rows().get(0).componentCount());
        assertEquals(1, importer.confirm(file));
        verify(bomService, times(1)).saveBom(any());
    }

    private static BaseItem item(Long id, String name, String unit) {
        BaseItem item = new BaseItem();
        item.setItemId(id);
        item.setItemName(name);
        item.setItemCode("I-" + id);
        item.setUnit(unit);
        return item;
    }

    private static byte[] workbook(String quantity) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("BOM");
            var header = sheet.createRow(0);
            String[] headers = {"产品物料ID", "BOM编码", "版本", "子件明细JSON", "状态"};
            for (int i = 0; i < headers.length; i++) header.createCell(i).setCellValue(headers[i]);
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("1");
            row.createCell(1).setCellValue("BOM-001");
            row.createCell(2).setCellValue("V1.0");
            row.createCell(3).setCellValue("[{\"itemId\":2,\"qty\":" + quantity + ",\"unit\":\"件\"}]");
            row.createCell(4).setCellValue("0");
            workbook.write(output);
            return output.toByteArray();
        }
    }
}
