package com.bikeassembly.rmi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bikeassembly.entity.BaseItem;
import com.bikeassembly.entity.ProWorkOrder;
import com.bikeassembly.entity.ProWorkProcess;
import com.bikeassembly.mapper.BaseItemMapper;
import com.bikeassembly.mapper.ProWorkOrderMapper;
import com.bikeassembly.mapper.ProWorkProcessMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.rmi.RemoteException;

@Component
@RequiredArgsConstructor
public class WorkOrderQueryRemoteImpl implements WorkOrderQueryRemote {
    private final ProWorkOrderMapper workOrderMapper;
    private final BaseItemMapper itemMapper;
    private final ProWorkProcessMapper processMapper;

    @Override
    public WorkOrderSummary getSummary(Long workOrderId) throws RemoteException {
        if (workOrderId == null || workOrderId <= 0) throw new RemoteException("工单 ID 无效");
        ProWorkOrder order = workOrderMapper.selectById(workOrderId);
        if (order == null) throw new RemoteException("工单不存在");
        BaseItem item = itemMapper.selectById(order.getItemId());
        LambdaQueryWrapper<ProWorkProcess> query = new LambdaQueryWrapper<ProWorkProcess>()
                .eq(ProWorkProcess::getWorkOrderId, workOrderId);
        long total = processMapper.selectCount(query);
        long completed = processMapper.selectCount(new LambdaQueryWrapper<ProWorkProcess>()
                .eq(ProWorkProcess::getWorkOrderId, workOrderId)
                .in(ProWorkProcess::getStatus, "2", "7"));
        return new WorkOrderSummary(order.getWorkOrderId(), order.getWorkOrderNo(),
                item == null ? null : item.getItemName(), order.getStatus(), order.getPlanQty(), completed, total);
    }
}
