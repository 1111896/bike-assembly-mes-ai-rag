import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', noAuth: true }
  },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '首页', icon: 'HomeFilled' }
      },

      // AI 助手
      {
        path: 'ai/chat',
        name: 'AiChat',
        component: () => import('@/views/ai/chat.vue'),
        meta: { title: 'AI 助手', icon: 'Cpu' }
      },
      // 系统管理
      {
        path: 'system/user',
        name: 'SystemUser',
        component: () => import('@/views/system/user.vue'),
        meta: { title: '用户管理', icon: 'User' }
      },
      {
        path: 'system/config',
        name: 'SystemConfig',
        component: () => import('@/views/system/config.vue'),
        meta: { title: '参数配置', icon: 'Setting' }
      },
      {
        path: 'system/role',
        name: 'SystemRole',
        component: () => import('@/views/system/role.vue'),
        meta: { title: '角色管理', icon: 'UserFilled' }
      },
      {
        path: 'system/menu',
        name: 'SystemMenu',
        component: () => import('@/views/system/menu.vue'),
        meta: { title: '菜单管理', icon: 'Menu' }
      },
      {
        path: 'system/oper-log',
        name: 'SystemOperLog',
        component: () => import('@/views/system/operLog.vue'),
        meta: { title: '操作日志', icon: 'Notebook' }
      },
      {
        path: 'system/erp-sync-log',
        name: 'SystemErpSyncLog',
        component: () => import('@/views/system/erpSyncLog.vue'),
        meta: { title: 'ERP 同步日志', icon: 'Refresh' }
      },
      // 基础数据
      {
        path: 'base/item',
        name: 'BaseItem',
        component: () => import('@/views/base/item.vue'),
        meta: { title: '物料管理', icon: 'Box' }
      },
      {
        path: 'base/equipment',
        name: 'BaseEquipment',
        component: () => import('@/views/base/equipment.vue'),
        meta: { title: '设备台账', icon: 'Monitor' }
      },
      {
        path: 'base/process',
        name: 'BaseProcess',
        component: () => import('@/views/base/process.vue'),
        meta: { title: '工序管理', icon: 'SetUp' }
      },
      {
        path: 'base/work-unit',
        name: 'BaseWorkUnit',
        component: () => import('@/views/base/workUnit.vue'),
        meta: { title: '工作单元', icon: 'Grid' }
      },
      {
        path: 'base/bom',
        name: 'BaseBom',
        component: () => import('@/views/base/bom.vue'),
        meta: { title: 'BOM 管理', icon: 'Files' }
      },
      {
        path: 'base/route',
        name: 'BaseRoute',
        component: () => import('@/views/base/route.vue'),
        meta: { title: '工艺路线', icon: 'Share' }
      },
      // 生产执行
      {
        path: 'production/work-order',
        name: 'ProWorkOrder',
        component: () => import('@/views/production/workOrder.vue'),
        meta: { title: '工单管理', icon: 'Document' }
      },
      {
        path: 'production/work-process',
        name: 'ProWorkProcess',
        component: () => import('@/views/production/workProcess.vue'),
        meta: { title: '生产工序', icon: 'Connection' }
      },
      {
        path: 'production/andon-alert',
        name: 'AndonAlert',
        component: () => import('@/views/production/andonAlert.vue'),
        meta: { title: '安灯告警管理', icon: 'Bell' }
      },
      {
        path: 'production/maintenance',
        name: 'EqmMaintenance',
        component: () => import('@/views/production/maintenance.vue'),
        meta: { title: '设备保养', icon: 'Tool' }
      },
      {
        path: 'production/repair-order',
        name: 'EqmRepairOrder',
        component: () => import('@/views/production/repairOrder.vue'),
        meta: { title: '设备维修工单', icon: 'Wrench' }
      },
      {
        path: 'production/safety-event',
        name: 'SafSafetyEvent',
        component: () => import('@/views/production/safetyEvent.vue'),
        meta: { title: '安全事件', icon: 'WarningFilled' }
      },
      {
        path: 'production/safety-training',
        name: 'SafTraining',
        component: () => import('@/views/production/safetyTraining.vue'),
        meta: { title: '安全培训', icon: 'School' }
      },
      // 仓储管理
      {
        path: 'warehouse/location',
        name: 'WmsLocation',
        component: () => import('@/views/warehouse/location.vue'),
        meta: { title: '库位管理', icon: 'Location' }
      },
      {
        path: 'warehouse/inventory',
        name: 'WmsInventory',
        component: () => import('@/views/warehouse/inventory.vue'),
        meta: { title: '库存台账', icon: 'Goods' }
      },
      {
        path: 'warehouse/stock-doc',
        name: 'WmsStockDoc',
        component: () => import('@/views/warehouse/stockDoc.vue'),
        meta: { title: '出入库单', icon: 'Tickets' }
      },
      // 质量管理
      {
        path: 'quality/inspection',
        name: 'QmsInspection',
        component: () => import('@/views/quality/inspection.vue'),
        meta: { title: '质检单', icon: 'Checked' }
      },
      {
        path: 'quality/defect',
        name: 'QmsDefect',
        component: () => import('@/views/quality/defect.vue'),
        meta: { title: '缺陷管理', icon: 'Warning' }
      },
      {
        path: 'quality/inspection-item',
        name: 'QmsInspectionItem',
        component: () => import('@/views/quality/inspectionItem.vue'),
        meta: { title: '质检项管理', icon: 'List' }
      },
      // 报表中心
      {
        path: 'report/work-order',
        name: 'ReportWorkOrder',
        component: () => import('@/views/report/workOrder.vue'),
        meta: { title: '生产工单报表', icon: 'Document' }
      },
      {
        path: 'report/inventory',
        name: 'ReportInventory',
        component: () => import('@/views/report/inventory.vue'),
        meta: { title: '库存报表', icon: 'Goods' }
      },
      {
        path: 'report/quality',
        name: 'ReportQuality',
        component: () => import('@/views/report/quality.vue'),
        meta: { title: '质量检验报表', icon: 'Checked' }
      },
      {
        path: 'report/equipment-repair',
        name: 'ReportEquipmentRepair',
        component: () => import('@/views/report/equipmentRepair.vue'),
        meta: { title: '设备维修报表', icon: 'Monitor' }
      },
      {
        path: 'report/andon',
        name: 'ReportAndon',
        component: () => import('@/views/report/andon.vue'),
        meta: { title: '安灯告警报表', icon: 'Warning' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach((to, _from, next) => {
  const token = localStorage.getItem('token')

  // 登录页：已有 token → 跳转首页
  if (to.path === '/login') {
    if (token) return next('/dashboard')
    return next()
  }

  // 其他页面：无 token → 跳转登录
  if (!to.meta.noAuth && !token) {
    return next('/login')
  }

  next()
})

export default router