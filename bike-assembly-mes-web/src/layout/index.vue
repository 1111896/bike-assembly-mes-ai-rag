<template>
  <div class="layout-container">
    <!-- 顶部栏 -->
    <header class="layout-header">
      <div class="header-left">🚲 自行车装配 MES 系统 <span style="font-size:12px;color:#909399;margin-left:8px">V2.3</span></div>
      <div class="header-right">
        <el-icon><User /></el-icon>
        <span>{{ nickname }}</span>
        <el-button type="danger" link size="small" style="margin-left:12px" @click="handleLogout">退出</el-button>
      </div>
    </header>

    <!-- 主体区 -->
    <div class="layout-body">
      <!-- 左侧菜单 -->
      <aside class="layout-aside">
        <el-menu
          :default-active="activeMenu"
          background-color="#1f2d3d"
          text-color="#bfcbd9"
          active-text-color="#409EFF"
          router
          :collapse="false"
          style="border-right: none"
        >
          <el-menu-item index="/dashboard">
            <el-icon><HomeFilled /></el-icon>
            <span>首页</span>
          </el-menu-item>


          <el-menu-item index="/ai/chat">
            <el-icon><MagicStick /></el-icon>
            <span>AI 助手</span>
          </el-menu-item>
          <el-sub-menu index="system">
            <template #title>
              <el-icon><Setting /></el-icon>
              <span>系统管理</span>
            </template>
            <el-menu-item index="/system/user">
              <el-icon><User /></el-icon>
              <span>用户管理</span>
            </el-menu-item>
            <el-menu-item index="/system/config">
              <el-icon><Tools /></el-icon>
              <span>参数配置</span>
            </el-menu-item>
            <el-menu-item index="/system/role">
              <el-icon><UserFilled /></el-icon>
              <span>角色管理</span>
            </el-menu-item>
            <el-menu-item index="/system/menu">
              <el-icon><Menu /></el-icon>
              <span>菜单管理</span>
            </el-menu-item>
            <el-menu-item index="/system/oper-log">
              <el-icon><Notebook /></el-icon>
              <span>操作日志</span>
            </el-menu-item>
            <el-menu-item index="/system/erp-sync-log">
              <el-icon><Refresh /></el-icon>
              <span>ERP 同步日志</span>
            </el-menu-item>
          </el-sub-menu>

          <el-sub-menu index="base">
            <template #title>
              <el-icon><Collection /></el-icon>
              <span>基础数据</span>
            </template>
            <el-menu-item index="/base/item">
              <el-icon><Box /></el-icon>
              <span>物料管理</span>
            </el-menu-item>
            <el-menu-item index="/base/equipment">
              <el-icon><Monitor /></el-icon>
              <span>设备台账</span>
            </el-menu-item>
            <el-menu-item index="/base/process">
              <el-icon><SetUp /></el-icon>
              <span>工序管理</span>
            </el-menu-item>
            <el-menu-item index="/base/work-unit">
              <el-icon><Grid /></el-icon>
              <span>工作单元</span>
            </el-menu-item>
            <el-menu-item index="/base/bom">
              <el-icon><Files /></el-icon>
              <span>BOM 管理</span>
            </el-menu-item>
            <el-menu-item index="/base/route">
              <el-icon><Share /></el-icon>
              <span>工艺路线</span>
            </el-menu-item>
          </el-sub-menu>

          <el-sub-menu index="production">
            <template #title>
              <el-icon><Operation /></el-icon>
              <span>生产执行</span>
            </template>
            <el-menu-item index="/production/work-order">
              <el-icon><Document /></el-icon>
              <span>工单管理</span>
            </el-menu-item>
            <el-menu-item index="/production/work-process">
              <el-icon><Connection /></el-icon>
              <span>生产工序</span>
            </el-menu-item>
            <el-menu-item index="/production/andon-alert">
              <el-icon><Bell /></el-icon>
              <span>安灯告警管理</span>
            </el-menu-item>
            <el-menu-item index="/production/maintenance">
              <el-icon><Tool /></el-icon>
              <span>设备保养</span>
            </el-menu-item>
            <el-menu-item index="/production/repair-order">
              <el-icon><Wrench /></el-icon>
              <span>设备维修工单</span>
            </el-menu-item>
            <el-menu-item index="/production/safety-event">
              <el-icon><WarningFilled /></el-icon>
              <span>安全事件</span>
            </el-menu-item>
            <el-menu-item index="/production/safety-training">
              <el-icon><School /></el-icon>
              <span>安全培训</span>
            </el-menu-item>
          </el-sub-menu>

          <el-sub-menu index="warehouse">
            <template #title>
              <el-icon><Goods /></el-icon>
              <span>仓储管理</span>
            </template>
            <el-menu-item index="/warehouse/location">
              <el-icon><Location /></el-icon>
              <span>库位管理</span>
            </el-menu-item>
            <el-menu-item index="/warehouse/inventory">
              <el-icon><List /></el-icon>
              <span>库存台账</span>
            </el-menu-item>
            <el-menu-item index="/warehouse/stock-doc">
              <el-icon><Tickets /></el-icon>
              <span>出入库单</span>
            </el-menu-item>
          </el-sub-menu>

          <el-sub-menu index="quality">
            <template #title>
              <el-icon><Checked /></el-icon>
              <span>质量管理</span>
            </template>
            <el-menu-item index="/quality/inspection">
              <el-icon><Search /></el-icon>
              <span>质检单</span>
            </el-menu-item>
            <el-menu-item index="/quality/defect">
              <el-icon><Warning /></el-icon>
              <span>缺陷管理</span>
            </el-menu-item>
            <el-menu-item index="/quality/inspection-item">
              <el-icon><List /></el-icon>
              <span>质检项管理</span>
            </el-menu-item>
          </el-sub-menu>

          <el-sub-menu index="report">
            <template #title>
              <el-icon><DataAnalysis /></el-icon>
              <span>报表中心</span>
            </template>
            <el-menu-item index="/report/work-order">
              <el-icon><Document /></el-icon>
              <span>生产工单报表</span>
            </el-menu-item>
            <el-menu-item index="/report/inventory">
              <el-icon><Goods /></el-icon>
              <span>库存报表</span>
            </el-menu-item>
            <el-menu-item index="/report/quality">
              <el-icon><Checked /></el-icon>
              <span>质量检验报表</span>
            </el-menu-item>
            <el-menu-item index="/report/equipment-repair">
              <el-icon><Monitor /></el-icon>
              <span>设备维修报表</span>
            </el-menu-item>
            <el-menu-item index="/report/andon">
              <el-icon><Warning /></el-icon>
              <span>安灯告警报表</span>
            </el-menu-item>
          </el-sub-menu>
        </el-menu>
      </aside>

      <!-- 主体内容 -->
      <main class="layout-main">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import axios from 'axios'

const route = useRoute()
const router = useRouter()

const activeMenu = computed(() => route.path)
const nickname = computed(() => {
  try {
    const raw = localStorage.getItem('userInfo')
    return raw ? JSON.parse(raw).nickname : '管理员'
  } catch { return '管理员' }
})

async function handleLogout() {
  try {
    await axios.post('/admin/user/logout')
  } catch { /* ignore */ }
  localStorage.removeItem('token')
  localStorage.removeItem('userInfo')
  router.replace('/login')
}
</script>