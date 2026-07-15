package com.bikeassembly.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bikeassembly.constant.MessageConstant;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.dto.AndonAlertDTO;
import com.bikeassembly.dto.message.AndonMessageDTO;
import com.bikeassembly.entity.AndonAlert;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.exception.ForbiddenException;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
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

    /**
     * 告警状态机：
     * 0 = 待处理 → 1 = 处理中 → 2 = 已关闭
     */
    private static final String STATUS_PENDING = "0";
    private static final String STATUS_HANDLING = "1";
    private static final String STATUS_CLOSED = "2";

    @Override
    public AndonAlertVO saveAndonAlert(AndonAlertDTO dto) {
        if (dto.getEquipmentId() != null
                && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }
        if (dto.getUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getUnitId()) == null) {
            throw new BaseException("生产单元不存在");
        }

        AndonAlert entity = toEntity(dto);
        andonAlertMapper.insert(entity);
        log.info("新增安灯告警成功：alertId={}, status={}", entity.getAlertId(), entity.getStatus());

        sendAndonMessageSafely(entity);

        return toVO(entity);
    }

    @Override
    public AndonAlertVO updateAndonAlert(Long id, AndonAlertDTO dto) {
        AndonAlert existing = andonAlertMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }
        // 已关闭的记录不允许修改
        if (STATUS_CLOSED.equals(existing.getStatus())) {
            throw new BaseException("已关闭的告警不可修改");
        }

        if (dto.getEquipmentId() != null
                && baseEquipmentMapper.selectById(dto.getEquipmentId()) == null) {
            throw new BaseException("设备不存在");
        }
        if (dto.getUnitId() != null
                && baseWorkUnitMapper.selectById(dto.getUnitId()) == null) {
            throw new BaseException("生产单元不存在");
        }

        // 禁止前端传入 user_id 覆盖
        dto.setReporterUserId(null);
        dto.setHandlerUserId(null);

        AndonAlert entity = toEntity(dto);
        entity.setAlertId(id);
        andonAlertMapper.updateById(entity);
        log.info("修改安灯告警成功：alertId={}", id);

        AndonAlert updated = andonAlertMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AndonAlertVO acceptAndonAlert(Long id) {
        AndonAlert existing = andonAlertMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从待处理变为处理中
        if (!STATUS_PENDING.equals(existing.getStatus())) {
            if (STATUS_HANDLING.equals(existing.getStatus())) {
                throw new BaseException("该告警已被受理，请勿重复操作");
            }
            if (STATUS_CLOSED.equals(existing.getStatus())) {
                throw new BaseException("已关闭的告警不可再次受理");
            }
            throw new BaseException("当前状态不允许受理操作");
        }

        Long currentUserId = BaseContext.getCurrentId();
        AndonAlert entity = new AndonAlert();
        entity.setAlertId(id);
        entity.setStatus(STATUS_HANDLING);
        entity.setHandlerUserId(currentUserId);
        entity.setHandleTime(LocalDateTime.now());
        andonAlertMapper.updateById(entity);
        log.info("受理告警成功：alertId={}, handlerUserId={}", id, currentUserId);

        AndonAlert updated = andonAlertMapper.selectById(id);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AndonAlertVO closeAndonAlert(Long id) {
        AndonAlert existing = andonAlertMapper.selectById(id);
        if (existing == null) {
            throw new BaseException(MessageConstant.DATA_NOT_FOUND);
        }

        // 状态机校验：只能从处理中变为已关闭
        if (!STATUS_HANDLING.equals(existing.getStatus())) {
            if (STATUS_CLOSED.equals(existing.getStatus())) {
                throw new BaseException("该告警已关闭，请勿重复操作");
            }
            if (STATUS_PENDING.equals(existing.getStatus())) {
                throw new BaseException("待处理的告警请先受理");
            }
            throw new BaseException("当前状态不允许关闭操作");
        }

        Long currentUserId = BaseContext.getCurrentId();
        AndonAlert entity = new AndonAlert();
        entity.setAlertId(id);
        entity.setStatus(STATUS_CLOSED);
        entity.setHandlerUserId(currentUserId);
        andonAlertMapper.updateById(entity);
        log.info("关闭告警成功：alertId={}, handlerUserId={}", id, currentUserId);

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
    public PageResult<AndonAlertVO> listAndonAlerts(Long page, Long size, String scope, String relation) {
        Page<AndonAlert> pageParam = new Page<>(page, size);
        IPage<AndonAlert> pageResult;

        Long reporterUserId = null;
        Long handlerUserId = null;
        Boolean isPending = null;

        // dataScope=ALL 的用户（管理员等），mine 等同于 all
        boolean isMine = "mine".equals(scope) && !"ALL".equals(BaseContext.getCurrentDataScope());

        if ("pending".equals(relation)) {
            isPending = true;
        } else if ("handled".equals(relation)) {
            handlerUserId = BaseContext.getCurrentId();
        } else if (isMine) {
            reporterUserId = BaseContext.getCurrentId();
        }

        boolean hasFilter = reporterUserId != null || handlerUserId != null || isPending != null;

        if (hasFilter) {
            pageResult = andonAlertMapper.selectPageByCondition(pageParam, reporterUserId, handlerUserId, isPending);
        } else {
            pageResult = andonAlertMapper.selectPage(pageParam, null);
        }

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
