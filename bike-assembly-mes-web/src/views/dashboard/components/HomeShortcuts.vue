<template>
  <section class="home-shortcuts" aria-label="常用功能">
    <header class="shortcuts-heading">
      <div>
        <h2>常用功能</h2>
        <p>{{ userStore.nickname || userStore.username }} · {{ roleLabel }} · 个人常用功能</p>
      </div>
      <el-button plain size="small" @click="openSettings"><el-icon><Setting /></el-icon>设置工作台</el-button>
    </header>
    <div v-if="visibleItems.length" class="shortcuts-grid">
      <button v-for="item in visibleItems" :key="item.key" class="shortcut-item" type="button" @click="navigate(item)">
        <span class="shortcut-icon" :style="{ background: item.color }"><el-icon><component :is="item.icon" /></el-icon></span>
        <span class="shortcut-label">{{ item.title }}</span>
        <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
      </button>
    </div>
    <p v-else class="shortcuts-empty">当前账号暂无已授权的常用功能。</p>

    <el-dialog v-model="settingsOpen" title="个性化工作台" width="480px" append-to-body>
      <div class="settings-user"><strong>{{ userStore.nickname || userStore.username }}</strong><span>选择首页常用功能并调整显示顺序</span></div>
      <div class="settings-list">
        <div v-for="item in availableItems" :key="item.key" class="settings-row">
          <el-checkbox :model-value="draftKeys.includes(item.key)" @change="toggle(item.key, $event)">{{ item.title }}</el-checkbox>
          <div v-if="draftKeys.includes(item.key)" class="settings-order">
            <el-button circle size="small" :disabled="draftKeys.indexOf(item.key) === 0" :aria-label="`上移${item.title}`" title="上移" @click="move(item.key, -1)"><el-icon><ArrowUp /></el-icon></el-button>
            <el-button circle size="small" :disabled="draftKeys.indexOf(item.key) === draftKeys.length - 1" :aria-label="`下移${item.title}`" title="下移" @click="move(item.key, 1)"><el-icon><ArrowDown /></el-icon></el-button>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="resetDefaults">恢复默认</el-button>
        <el-button @click="settingsOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown, ArrowRight, ArrowUp, Bell, Box, List, Setting, Tools } from '@element-plus/icons-vue'
import { getHomePreference, saveHomePreference, type ShortcutKey } from '@/api/homePreference'
import { usePermissionStore } from '@/stores/permission'
import { useUserStore } from '@/stores/user'

const catalog = [
  { key: 'workOrder', title: '工单管理', permission: 'admin:work-order:view', icon: List, color: '#eaf1ff' },
  { key: 'workProcess', title: '生产工序', permission: 'admin:work-process:view', icon: Tools, color: '#eaf8ef' },
  { key: 'inspection', title: '质量检验', permission: 'admin:inspection:view', icon: List, color: '#eff6ff' },
  { key: 'andon', title: '安灯告警', permission: 'admin:andon:view', icon: Bell, color: '#fff4e8' },
  { key: 'repair', title: '设备维修', permission: 'admin:repair:view', icon: Tools, color: '#f3f0ff' },
  { key: 'inventory', title: '库存台账', permission: 'admin:inventory:view', icon: Box, color: '#eef8f7' },
] as const
type Item = typeof catalog[number]

const router = useRouter()
const permissionStore = usePermissionStore()
const userStore = useUserStore()
const settingsOpen = ref(false)
const saving = ref(false)
const remoteKeys = ref<ShortcutKey[]>([])
const draftKeys = ref<ShortcutKey[]>([])
const roleLabel = computed(() => ({
  1: '系统管理员', 2: '生产计划员', 3: '生产操作员', 4: '质量检验员',
  5: '设备维修员', 6: '普通查看用户', 7: '仓库管理员',
} as Record<number, string>)[userStore.userInfo?.roleId || 0] || `角色 ${userStore.userInfo?.roleId || '-'}`)
const availableItems = computed(() => catalog.filter(item =>
  permissionStore.hasPermission(item.permission) && router.getRoutes().some(route => route.meta.perms === item.permission)
))
const visibleItems = computed(() => {
  const byKey = new Map(availableItems.value.map(item => [item.key, item]))
  const order = remoteKeys.value.length ? remoteKeys.value : availableItems.value.map(item => item.key)
  return order.flatMap(key => byKey.has(key) ? [byKey.get(key)!] : [])
})

onMounted(async () => {
  try { remoteKeys.value = (await getHomePreference()).shortcutKeys || [] } catch { /* Use permission-based defaults offline. */ }
})

function navigate(item: Item) {
  const route = router.getRoutes().find(candidate => candidate.meta.perms === item.permission)
  if (route) void router.push(route.path)
}

function openSettings() {
  const allowed = new Set(availableItems.value.map(item => item.key))
  const savedVisible = remoteKeys.value.filter(key => allowed.has(key))
  draftKeys.value = savedVisible.length ? [...savedVisible] : availableItems.value.map(item => item.key)
  settingsOpen.value = true
}

function toggle(key: ShortcutKey, checked: string | number | boolean) {
  if (checked) {
    if (!draftKeys.value.includes(key)) draftKeys.value = [...draftKeys.value, key]
  } else {
    draftKeys.value = draftKeys.value.filter(itemKey => itemKey !== key)
  }
}

function move(key: ShortcutKey, offset: number) {
  const index = draftKeys.value.indexOf(key)
  const target = index + offset
  if (index < 0 || target < 0 || target >= draftKeys.value.length) return
  const keys = [...draftKeys.value]
  ;[keys[index], keys[target]] = [keys[target], keys[index]]
  draftKeys.value = keys
}

function resetDefaults() {
  draftKeys.value = availableItems.value.map(item => item.key)
}

async function save() {
  if (!draftKeys.value.length) {
    ElMessage.warning('请至少保留一个常用功能')
    return
  }
  const allowed = new Set(availableItems.value.map(item => item.key))
  const hiddenForThisClient = remoteKeys.value.filter(key => !allowed.has(key))
  saving.value = true
  try {
    const saved = await saveHomePreference([...draftKeys.value, ...hiddenForThisClient])
    remoteKeys.value = saved.shortcutKeys
    settingsOpen.value = false
    ElMessage.success('工作台设置已保存')
  } catch {
    ElMessage.error('保存失败，请重试')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.home-shortcuts { padding: 16px 18px; margin: 14px 0 6px; border: 1px solid var(--mes-border, #e1e7ef); border-radius: 8px; background: var(--mes-bg-card, #fff); }
.shortcuts-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.shortcuts-heading h2 { color: var(--mes-text-primary, #172033); font-size: 15px; font-weight: 600; }
.shortcuts-heading p { margin-top: 3px; color: #78869a; font-size: 12px; }
.shortcuts-grid { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.shortcut-item { display: flex; min-width: 150px; align-items: center; gap: 10px; padding: 9px 12px; border: 1px solid #e8edf3; border-radius: 6px; background: #fff; text-align: left; }
.shortcut-item:hover { border-color: #9bbcf3; background: #f8fbff; }
.shortcut-icon { display: grid; width: 30px; height: 30px; flex: 0 0 auto; place-items: center; border-radius: 6px; color: #295ca8; }
.shortcut-label { flex: 1; color: #263348; font-size: 13px; }
.shortcut-arrow { color: #9aa6b5; }
.shortcuts-empty { padding: 16px 0 2px; color: #778497; font-size: 12px; }
.settings-user { display: flex; flex-direction: column; gap: 4px; margin-bottom: 14px; }
.settings-user strong { color: #202c3d; font-size: 14px; }
.settings-user span { color: #768397; font-size: 12px; }
.settings-list { max-height: 360px; overflow: auto; border-top: 1px solid #e8edf3; }
.settings-row { display: flex; min-height: 48px; align-items: center; justify-content: space-between; border-bottom: 1px solid #edf1f5; }
.settings-order { display: flex; gap: 6px; }
@media (max-width: 700px) { .home-shortcuts { padding: 13px; } .shortcut-item { min-width: calc(50% - 4px); } }
</style>
