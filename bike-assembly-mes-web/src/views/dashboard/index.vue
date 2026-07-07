<template>
  <PageContainer title="首页">
    <div class="dashboard-cards">
      <div class="stat-card">
        <div class="stat-icon" style="background-color: #409EFF">
          <el-icon><User /></el-icon>
        </div>
        <div class="stat-info">
          <div class="stat-label">用户数量</div>
          <div class="stat-value">{{ stats.userCount }}</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background-color: #67C23A">
          <el-icon><Box /></el-icon>
        </div>
        <div class="stat-info">
          <div class="stat-label">物料数量</div>
          <div class="stat-value">{{ stats.itemCount }}</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background-color: #E6A23C">
          <el-icon><Monitor /></el-icon>
        </div>
        <div class="stat-info">
          <div class="stat-label">设备数量</div>
          <div class="stat-value">{{ stats.equipmentCount }}</div>
        </div>
      </div>

      <div class="stat-card">
        <div class="stat-icon" style="background-color: #F56C6C">
          <el-icon><Document /></el-icon>
        </div>
        <div class="stat-info">
          <div class="stat-label">工单数量</div>
          <div class="stat-value">{{ stats.orderCount }}</div>
        </div>
      </div>
    </div>

    <el-card>
      <template #header>
        <span>系统信息</span>
      </template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="系统名称">自行车装配 MES 系统</el-descriptions-item>
        <el-descriptions-item label="版本">v1.0.0</el-descriptions-item>
        <el-descriptions-item label="技术栈">Spring Boot + Vue 3 + Element Plus</el-descriptions-item>
        <el-descriptions-item label="当前状态">
          <el-tag type="success">运行中</el-tag>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>
  </PageContainer>
</template>

<script setup lang="ts">
import { reactive, onMounted } from 'vue'
import PageContainer from '@/components/PageContainer.vue'
import { getSysUserList } from '@/api/sysUser'
import { getBaseItemList } from '@/api/baseItem'
import { getBaseEquipmentList } from '@/api/baseEquipment'
import { getProWorkOrderList } from '@/api/proWorkOrder'

const stats = reactive({
  userCount: 0,
  itemCount: 0,
  equipmentCount: 0,
  orderCount: 0
})

onMounted(async () => {
  // 用户数量
  try {
    const users = await getSysUserList()
    stats.userCount = Array.isArray(users) ? users.length : (users?.records?.length || users?.total || 0)
  } catch { /* 忽略错误，保持默认值 */ }

  // 物料数量
  try {
    const items = await getBaseItemList()
    stats.itemCount = Array.isArray(items) ? items.length : (items?.records?.length || items?.total || 0)
  } catch { /* 忽略错误 */ }

  // 设备数量
  try {
    const equipments = await getBaseEquipmentList()
    stats.equipmentCount = Array.isArray(equipments) ? equipments.length : (equipments?.records?.length || equipments?.total || 0)
  } catch { /* 忽略错误 */ }

  // 工单数量
  try {
    const orders = await getProWorkOrderList()
    stats.orderCount = Array.isArray(orders) ? orders.length : (orders?.records?.length || orders?.total || 0)
  } catch { /* 忽略错误 */ }
})
</script>
