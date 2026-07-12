package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.WmsStockDocDTO;
import com.bikeassembly.dto.message.InventoryMessageDTO;
import com.bikeassembly.entity.WmsStockDoc;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.WmsStockDocMapper;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.service.MessageProducerService;
import com.bikeassembly.service.WmsStockDocService;
import com.bikeassembly.vo.WmsStockDocVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import java.util.List;

import java.util.stream.Collectors;

@Service
@Slf4j
public class WmsStockDocServiceImpl extends ServiceImpl<WmsStockDocMapper, WmsStockDoc> implements WmsStockDocService {

    @Autowired
    private WmsStockDocMapper wmsStockDocMapper;
    @Autowired
    private ObjectProvider<MessageProducerService> messageProducerProvider;

    @Override
    public WmsStockDocVO saveWmsStockDoc(WmsStockDocDTO dto) {
        WmsStockDoc entity = toEntity(dto);
        wmsStockDocMapper.insert(entity);
        log.info("新增库存单据成功：docId={}, docNo={}", entity.getDocId(), entity.getDocNo());

        // 发送 RabbitMQ 库存消息（RabbitMQ 未启用时优雅降级）
        sendInventoryMessageSafely(entity);

        return toVO(entity);
    }

    @Override
    public WmsStockDocVO updateWmsStockDoc(Long id, WmsStockDocDTO dto) {
        WmsStockDoc existing = wmsStockDocMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        WmsStockDoc entity = toEntity(dto);
        entity.setDocId(id);
        wmsStockDocMapper.updateById(entity);
        log.info("修改库存单据成功：docId={}", id);

        WmsStockDoc updated = wmsStockDocMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public WmsStockDocVO getWmsStockDocById(Long id) {
        WmsStockDoc entity = wmsStockDocMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<WmsStockDocVO> listWmsStockDocs(Long page, Long size,
                                                       String docNo, String docType,
                                                       String status, String keyword) {
        Page<WmsStockDoc> pageParam = new Page<>(page, size);
        IPage<WmsStockDoc> pageResult = wmsStockDocMapper.selectPageByCondition(
                pageParam, docNo, docType, status, keyword);
        List<WmsStockDocVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteWmsStockDoc(Long id) {
        WmsStockDoc existing = wmsStockDocMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        wmsStockDocMapper.deleteById(id);
        log.info("删除库存单据成功：docId={}", id);
    }

    private WmsStockDoc toEntity(WmsStockDocDTO dto) {
        WmsStockDoc entity = new WmsStockDoc();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private WmsStockDocVO toVO(WmsStockDoc entity) {
        WmsStockDocVO vo = new WmsStockDocVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    /**
     * 安全发送库存单据创建消息。
     * <p>
     * 当 RabbitMQ 未启用（{@code app.rabbitmq.enabled=false}）时，
     * {@code MessageProducerService} Bean 不存在，通过 {@code ObjectProvider} 优雅降级。
     * 发送失败不影响主业务创建结果。
     */
    private void sendInventoryMessageSafely(WmsStockDoc entity) {
        try {
            MessageProducerService producer = messageProducerProvider.getIfAvailable();
            if (producer == null) {
                log.debug("RabbitMQ 未启用，跳过库存消息发送：docId={}, docNo={}, docType={}",
                        entity.getDocId(), entity.getDocNo(), entity.getDocType());
                return;
            }
            InventoryMessageDTO message = InventoryMessageDTO.builder()
                    .inventoryId(entity.getDocId())
                    .itemId(null)
                    .locationId(null)
                    .quantity(null)
                    .eventType("STOCK_DOC_CREATED")
                    .createTime(entity.getCreateTime() != null
                            ? entity.getCreateTime() : LocalDateTime.now())
                    .build();
            producer.sendInventoryMessage(message);
        } catch (Exception e) {
            log.warn("库存消息发送失败（不影响主业务）：docId={}, docNo={}, docType={}, error={}",
                    entity.getDocId(), entity.getDocNo(), entity.getDocType(), e.getMessage(), e);
        }
    }
}
