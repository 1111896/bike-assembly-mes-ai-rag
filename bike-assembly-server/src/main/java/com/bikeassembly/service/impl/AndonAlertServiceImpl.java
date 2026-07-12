package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.dto.AndonAlertDTO;
import com.bikeassembly.dto.message.AndonMessageDTO;
import com.bikeassembly.entity.AndonAlert;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.result.PageResult;
import com.bikeassembly.mapper.AndonAlertMapper;
import com.bikeassembly.mapper.BaseEquipmentMapper;
import com.bikeassembly.mapper.BaseWorkUnitMapper;
import com.bikeassembly.service.AndonAlertService;
import com.bikeassembly.service.MessageProducerService;
import com.bikeassembly.vo.AndonAlertVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;


@Service
@Slf4j
public class AndonAlertServiceImpl extends ServiceImpl<AndonAlertMapper, AndonAlert> implements AndonAlertService {

    @Autowired
    private AndonAlertMapper andonAlertMapper;
    @Autowired
    private BaseEquipmentMapper baseEquipmentMapper;
    @Autowired
    private BaseWorkUnitMapper baseWorkUnitMapper;
    @Autowired
    private ObjectProvider<MessageProducerService> messageProducerProvider;

    @Override
    public AndonAlertVO saveAndonAlert(AndonAlertDTO dto) {
        // FK 预校验：设备
        if (dto.getEquipmentId() != null
                && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }
        // FK 预校验：生产单元
        if (dto.getUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getUnitId()) == null) {
            throw new BaseException("生产单元不存在");
        }

        AndonAlert entity = toEntity(dto);
        andonAlertMapper.insert(entity);
        log.info("新增安灯告警成功：alertId={}", entity.getAlertId());

        // 发送 RabbitMQ 消息（RabbitMQ 未启用时优雅降级）
        sendAndonMessageSafely(entity);

        return toVO(entity);
    }

    /**
     * 安全发送安灯告警消息。
     * <p>
     * 当 RabbitMQ 未启用（{@code app.rabbitmq.enabled=false}）时，
     * {@code MessageProducerService} Bean 不存在，通过 {@code ObjectProvider} 优雅降级。
     * 发送失败不影响主业务创建结果。
     */
    private void sendAndonMessageSafely(AndonAlert entity) {
        try {
            MessageProducerService producer = messageProducerProvider.getIfAvailable();
            if (producer == null) {
                log.debug("RabbitMQ 未启用，跳过安灯消息发送：alertId={}", entity.getAlertId());
                return;
            }
            AndonMessageDTO message = AndonMessageDTO.builder()
                    .alertId(entity.getAlertId())
                    .alertType(entity.getAlertType())
                    .level(entity.getAlertLevel())
                    .eventType("ALERT_CREATED")
                    .createTime(entity.getCreateTime())
                    .build();
            producer.sendAndonMessage(message);
        } catch (Exception e) {
            log.warn("安灯消息发送失败（不影响主业务）：alertId={}, error={}",
                    entity.getAlertId(), e.getMessage(), e);
        }
    }

    @Override
    public AndonAlertVO updateAndonAlert(Long id, AndonAlertDTO dto) {
        AndonAlert existing = andonAlertMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // FK 预校验：设备
        if (dto.getEquipmentId() != null
                && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }
        // FK 预校验：生产单元
        if (dto.getUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getUnitId()) == null) {
            throw new BaseException("生产单元不存在");
        }

        AndonAlert entity = toEntity(dto);
        entity.setAlertId(id);
        andonAlertMapper.updateById(entity);
        log.info("修改安灯告警成功：alertId={}", id);

        AndonAlert updated = andonAlertMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    public AndonAlertVO getAndonAlertById(Long id) {
        AndonAlert entity = andonAlertMapper.selectById(id);
        if (entity == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        return toVO(entity);
    }

    @Override
    public PageResult<AndonAlertVO> listAndonAlerts(Long page, Long size) {
        Page<AndonAlert> pageParam = new Page<>(page, size);
        IPage<AndonAlert> pageResult = andonAlertMapper.selectPage(pageParam, null);
        List<AndonAlertVO> records = pageResult.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(records, pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public void deleteAndonAlert(Long id) {
        AndonAlert existing = andonAlertMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        andonAlertMapper.deleteById(id);
        log.info("删除安灯告警成功：alertId={}", id);
    }

    private AndonAlert toEntity(AndonAlertDTO dto) {
        AndonAlert entity = new AndonAlert();
        BeanUtils.copyProperties(dto, entity);
        return entity;
    }

    private AndonAlertVO toVO(AndonAlert entity) {
        AndonAlertVO vo = new AndonAlertVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
