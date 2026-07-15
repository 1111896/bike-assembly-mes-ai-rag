package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.QmsInspectionDTO;
import com.bikeassembly.entity.QmsInspection;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.vo.QmsInspectionVO;

public interface QmsInspectionService extends IService<QmsInspection> {

    QmsInspectionVO saveQmsInspection(QmsInspectionDTO dto);

    QmsInspectionVO updateQmsInspection(Long id, QmsInspectionDTO dto);

    QmsInspectionVO getQmsInspectionById(Long id);

    PageResult<QmsInspectionVO> listQmsInspections(Long page, Long size, String inspectionNo, String itemName, String inspector, String scope);

    void deleteQmsInspection(Long id);

    /** 确认质检：已录入 → 已确认 */
    QmsInspectionVO confirmInspection(Long id);
}
