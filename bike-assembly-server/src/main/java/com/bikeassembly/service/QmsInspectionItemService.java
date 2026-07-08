package com.bikeassembly.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.bikeassembly.dto.QmsInspectionItemDTO;
import com.bikeassembly.entity.QmsInspectionItem;
import com.bikeassembly.vo.QmsInspectionItemVO;

import java.util.List;

public interface QmsInspectionItemService extends IService<QmsInspectionItem> {

    QmsInspectionItemVO saveQmsInspectionItem(QmsInspectionItemDTO dto);

    QmsInspectionItemVO updateQmsInspectionItem(Long id, QmsInspectionItemDTO dto);

    QmsInspectionItemVO getQmsInspectionItemById(Long id);

    List<QmsInspectionItemVO> listQmsInspectionItems();

    void deleteQmsInspectionItem(Long id);
}
