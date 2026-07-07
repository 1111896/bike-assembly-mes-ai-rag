import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

const routes: RouteRecordRaw[] = [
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
        path: 'production/work-order',
        name: 'ProWorkOrder',
        component: () => import('@/views/production/workOrder.vue'),
        meta: { title: '工单管理', icon: 'Document' }
      },
      {
        path: 'warehouse/inventory',
        name: 'WmsInventory',
        component: () => import('@/views/warehouse/inventory.vue'),
        meta: { title: '库存管理', icon: 'Goods' }
      },
      {
        path: 'quality/inspection',
        name: 'QmsInspection',
        component: () => import('@/views/quality/inspection.vue'),
        meta: { title: '质检单', icon: 'Checked' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
