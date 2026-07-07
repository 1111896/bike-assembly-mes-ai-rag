<template>
  <div class="layout-container">
    <!-- 顶部栏 -->
    <header class="layout-header">
      <div class="header-left">🚲 自行车装配 MES 系统</div>
      <div class="header-right">
        <el-icon><User /></el-icon>
        <span>{{ userStore.nickname }}</span>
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
          </el-sub-menu>

          <el-sub-menu index="warehouse">
            <template #title>
              <el-icon><Goods /></el-icon>
              <span>仓储库存</span>
            </template>
            <el-menu-item index="/warehouse/inventory">
              <el-icon><List /></el-icon>
              <span>库存管理</span>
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
import { useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const userStore = useUserStore()

const activeMenu = computed(() => route.path)
</script>
