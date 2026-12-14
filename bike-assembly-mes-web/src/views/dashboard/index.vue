<template>
  <main ref="screenElement" class="production-screen" :data-mode="sceneMode" :aria-busy="loading">
    <header class="command-header">
      <div class="brand-lockup">
        <span class="brand-mark" aria-hidden="true"><i /><i /><i /></span>
        <div class="brand-copy"><span>BIKE MANUFACTURING · MES</span><h1>自行车制造智能指挥中心</h1></div>
      </div>

      <div class="header-clock"><strong>{{ timeText }}</strong><span>{{ dateText }} · 北京时间</span></div>

      <div class="header-controls">
        <label class="command-select"><span>生产范围</span><select v-model="workUnitId" aria-label="选择生产单元">
          <option value="">{{ data?.dataScope === 'SELF' ? '本人授权范围' : '全厂生产单元' }}</option>
          <option v-for="unit in selectableUnits" :key="unit.unitId" :value="String(unit.unitId)">{{ unit.unitName }}</option>
        </select></label>
        <div class="scene-switch" role="group" aria-label="指挥模式">
          <button v-for="scene in scenes" :key="scene.id" type="button" :aria-pressed="sceneMode === scene.id" :class="{ active: sceneMode === scene.id }" @click="setScene(scene.id)">{{ scene.label }}</button>
        </div>
      </div>

      <div class="header-actions">
        <span class="connection-state" :class="realtimeConnected ? 'is-live' : 'is-polling'"><i />{{ realtimeConnected ? '实时通知已连接' : '轮询保障' }}</span>
        <span class="snapshot-time">快照 {{ data ? formatTime(data.generatedAt) : '--:--:--' }}</span>
        <button class="tool-button" type="button" :disabled="loading" title="刷新数据" aria-label="刷新数据" @click="refresh"><Refresh :class="{ spinning: loading }" /></button>
        <button class="tool-button" type="button" :title="autoRefresh ? '暂停自动刷新' : '恢复自动刷新'" :aria-label="autoRefresh ? '暂停自动刷新' : '恢复自动刷新'" :aria-pressed="autoRefresh" @click="autoRefresh = !autoRefresh"><VideoPause v-if="autoRefresh" /><VideoPlay v-else /></button>
        <button class="tool-button fullscreen-button" type="button" :title="isFullscreen ? '退出全屏' : '进入大屏'" :aria-label="isFullscreen ? '退出全屏' : '进入大屏'" @click="toggleFullscreen"><FullScreen /></button>
      </div>
    </header>

    <div class="scope-line" role="status">
      <span><i class="scope-marker" />{{ appliedUnitName }} <b>·</b> {{ data?.startDate || '--' }} 至 {{ data?.endDate || '--' }}<em v-if="period === 'month'">· 本月截至今日</em></span>
      <span v-if="data?.dataScope === 'SELF'" class="scope-private">按账号数据权限过滤</span>
      <span v-if="filtersPending" class="scope-warning">筛选更新中，暂显示上一份授权快照</span>
      <span v-if="data" class="scope-note">按业务事件刷新 · {{ autoRefresh ? `${countdown}s 后轮询` : '自动轮询暂停' }}</span>
    </div>

    <div v-if="error" class="screen-error" role="alert"><Warning /><span>{{ data ? `快照更新失败，当前仍显示 ${formatTime(data.generatedAt)} 的数据。` : '暂时无法加载生产指挥数据。' }} {{ error }}</span><button type="button" :disabled="loading" @click="refresh">重试</button></div>
    <div v-if="!data" class="screen-initial" role="status"><Refresh v-if="loading" class="spinning" /><strong>{{ loading ? '正在读取授权生产快照' : '当前没有可展示的数据' }}</strong><span>工单、工序、质检、库存和安灯将按当前账号权限汇总</span></div>

    <template v-else>
      <section class="screen-metrics" aria-label="运营核心指标">
        <button class="metric-tile metric-cyan" type="button" @click="jumpTo('screen-orders')">
          <span class="metric-label">在制工单</span><strong>{{ number(data.summary.activeWorkOrders) }}<small>单</small></strong>
          <span class="metric-foot"><b>{{ number(data.summary.overdueWorkOrders) }} 单逾期</b><span>下达 / 生产中 / 暂停</span></span>
        </button>
        <button class="metric-tile metric-green" type="button" @click="jumpTo('screen-progress')">
          <span class="metric-label">今日完工工单</span><strong>{{ number(data.summary.todayCompletedWorkOrders) }}<small>单</small></strong>
          <span class="metric-foot"><b>按实际完工时间统计</b><span>{{ data.endDate }}</span></span>
        </button>
        <button class="metric-tile metric-blue" type="button" @click="jumpTo('screen-quality')">
          <span class="metric-label">初检合格率</span><strong>{{ rate(data.quality.firstPassRate) }}<small v-if="data.quality.firstPassRate !== null">%</small></strong>
          <span class="metric-foot"><b>{{ number(data.quality.passed) }} / {{ number(data.quality.inspected) }} 单</b><span>待检 {{ number(data.summary.pendingInspections) }}</span></span>
        </button>
        <button class="metric-tile metric-amber" type="button" @click="jumpTo('screen-equipment')">
          <span class="metric-label">设备台账可用率</span><strong>{{ rate(data.equipment.availabilityRate) }}<small v-if="data.equipment.availabilityRate !== null">%</small></strong>
          <span class="metric-foot"><b>{{ number(data.equipment.available) }} 台可用</b><span>{{ number(data.equipment.fault) }} 台故障 / 维修</span></span>
        </button>
        <div class="metric-tile metric-unavailable" aria-label="设备综合效率未接入">
          <span class="metric-label">设备综合效率 OEE</span><strong>未接入</strong>
          <span class="metric-foot"><b>不以台账状态代替 OEE</b><span>缺少设备运行时长与理想节拍</span></span>
        </div>
      </section>

      <div class="dashboard-main">
        <section class="screen-panel topology-panel" aria-labelledby="topology-title">
          <header class="panel-heading topology-heading">
            <div><span class="panel-kicker">生产单元 · 实时汇总</span><h2 id="topology-title">生产层级拓扑</h2><p>按 MES 车间 / 产线 / 工位层级构建 · 非空间定位</p></div>
            <div class="map-mode-switch" role="group" aria-label="拓扑显示方式">
              <button type="button" :aria-pressed="mapMode === 'floor'" :class="{ active: mapMode === 'floor' }" @click="mapMode = 'floor'"><OfficeBuilding />层级拓扑</button>
              <button type="button" :aria-pressed="mapMode === 'china'" :class="{ active: mapMode === 'china' }" @click="mapMode = 'china'"><MapLocation />厂区位置</button>
            </div>
          </header>
          <ProductionMap :mode="mapMode" :work-units="data.workUnits" :selected-unit-id="workUnitId" :factory-location="data.factoryLocation ?? null" @select="selectUnit" />
          <footer class="panel-footnote topology-legend"><span><i class="status-chip chip-ok" />运行中</span><span><i class="status-chip chip-warn" />设备故障</span><span><i class="status-chip chip-alert" />有安灯</span><span><i class="status-chip chip-idle" />空闲</span><span>点击单元筛选该范围</span></footer>
        </section>

        <section class="center-column" aria-label="生产执行分析">
          <section id="screen-progress" class="screen-panel progress-panel">
            <header class="panel-heading"><div><span class="panel-kicker">DAILY PLAN · WORK ORDER BASIS</span><h2>计划完成进度</h2></div><span class="panel-tag">今日计划完工</span></header>
            <div class="progress-content">
              <div class="progress-ring" :class="progressTone" :style="{ '--progress-value': `${progressRate}%` }" role="img" :aria-label="plannedToday ? `今日计划完工工单达成率 ${progressRate}%` : '今日没有计划完工工单样本'">
                <div><strong>{{ plannedToday ? `${progressRate}%` : '—' }}</strong><span>工单达成率</span></div>
              </div>
              <div class="progress-stats">
                <div><span>今日实际完工工单</span><strong>{{ number(completedToday) }} <small>单</small></strong></div>
                <div><span>今日计划完工工单</span><strong>{{ number(plannedToday) }} <small>单</small></strong></div>
                <div><span>计划内未完工</span><strong>{{ number(remainingToday) }} <small>单</small></strong></div>
                <p>计划按工单计划结束日期统计；不代表单车产量或下班预测。</p>
              </div>
            </div>
          </section>

          <section id="screen-trend" class="screen-panel trend-panel">
            <header class="panel-heading"><div><span class="panel-kicker">COMPLETED WORK ORDERS</span><h2>{{ period === 'month' ? '本月计划与完工趋势' : '生产计划与完工趋势' }}</h2></div><span class="panel-total">{{ number(completedInPeriod) }}<small>单完工</small></span></header>
            <div class="chart-legend"><span><i class="legend-line legend-actual" />实际完工工单</span><span><i class="legend-line legend-planned" />计划完工工单</span></div>
            <div class="production-chart"><ScreenChart :option="productionChart" :label="`${period === 'month' ? '本月' : `近${displayDays}天`}计划与实际完工工单趋势`" /></div>
          </section>

          <section id="screen-processes" class="screen-panel process-panel">
            <header class="panel-heading"><div><span class="panel-kicker">PROCESS LOAD · ACTIVE ORDERS</span><h2>工序在制记录与实测周期</h2></div><button v-if="modulePath('工序')" class="text-action" type="button" @click="openModule('工序')">工序管理 <ArrowRight /></button></header>
            <div v-if="!data.processes.length" class="empty-inline"><CircleCheck /><span>当前范围没有在制工序记录</span></div>
            <div v-else class="process-load-list">
              <button v-for="process in data.processes" :key="process.processId" type="button" class="process-load-row" :class="{ selected: selectedProcess === process.processId, abnormal: process.abnormal > 0, overloaded: process.total >= maxProcessRecords * .8 }" :aria-pressed="selectedProcess === process.processId" @click="selectedProcess = process.processId">
                <span class="process-name"><i :class="process.abnormal ? 'dot-danger' : process.running ? 'dot-live' : 'dot-idle'" />{{ process.processName }}</span>
                <span class="process-count"><b>{{ number(process.total) }}</b> 条在制记录</span>
                <span class="process-bar" aria-hidden="true"><i :style="{ width: `${Math.max(4, process.total / maxProcessRecords * 100)}%` }" /></span>
                <span class="process-duration"><b>{{ process.averageMinutes === null ? '—' : `${number(process.averageMinutes)} 分` }}</b><small>实测周期</small></span>
                <span class="process-standard"><b>{{ process.standardMinutes ? `${number(process.standardMinutes)} 分` : '—' }}</b><small>标准工时</small></span>
                <span v-if="process.abnormal" class="process-abnormal">异常 {{ number(process.abnormal) }}</span>
              </button>
            </div>
            <footer class="panel-footnote">实测周期仅统计具有完整开始/结束时间的已完成工序记录；在制数为工序记录条数，不是自行车台数。</footer>
          </section>
        </section>

        <aside class="right-column" aria-label="质量、物料与设备">
          <section id="screen-quality" class="screen-panel quality-panel">
            <header class="panel-heading"><div><span class="panel-kicker">QUALITY · VERIFIED INSPECTIONS</span><h2>质量与缺陷分析</h2></div><span class="panel-tag">{{ number(data.summary.pendingInspections) }} 单待检</span></header>
            <div class="quality-summary">
              <div><strong>{{ rate(data.quality.firstPassRate) }}<small v-if="data.quality.firstPassRate !== null">%</small></strong><span>初检合格率</span></div>
              <div><strong>{{ number(data.quality.inspected) }}</strong><span>初检样本</span></div>
              <div><strong>{{ number(totalDefectQuantity) }}</strong><span>不良数量</span></div>
            </div>
            <div v-if="data.defects.length" class="defect-chart"><ScreenChart :option="defectChart" label="不良类型 Pareto 分析，显示各类不良数量及累计占比" /></div>
            <div v-else class="empty-inline"><CircleCheck /><span>当前统计范围没有不良记录</span></div>
            <footer class="panel-footnote">不良数量按质检缺陷记录的 qty 汇总；分类名称来自实际缺陷记录。</footer>
          </section>

          <section id="screen-materials" class="screen-panel material-panel">
            <header class="panel-heading"><div><span class="panel-kicker">BOM · INVENTORY SNAPSHOT</span><h2>重点物料计划覆盖</h2></div><span class="panel-tag">账面库存</span></header>
            <div v-if="data.dataScope !== 'ALL'" class="empty-inline material-empty"><span>库存汇总未开放到个人数据范围</span></div>
            <div v-else-if="!data.materialCoverage.length" class="empty-inline material-empty"><span>未找到可计算的启用 BOM 与在制工单</span></div>
            <div v-else class="material-list">
              <div v-for="material in data.materialCoverage" :key="material.itemId" class="material-row" :class="materialTone(material.coverageRate)">
                <div class="material-heading"><strong :title="material.itemName">{{ material.itemName }}</strong><span>{{ material.coverageRate === null ? '—' : `${number(material.coverageRate)}%` }}</span></div>
                <div class="material-bar" aria-hidden="true"><i :style="{ width: `${Math.min(100, Math.max(0, material.coverageRate || 0))}%` }" /></div>
                <div class="material-amounts"><span>计划需求 {{ number(material.requiredQty) }} {{ material.unit }}</span><span>可用 {{ number(material.availableQty) }} {{ material.unit }}</span></div>
              </div>
            </div>
            <footer class="panel-footnote">覆盖率 = 启用库位账面可用量 ÷ 在制工单完整计划量对应 BOM 需求；不代表线边库存或剩余需求。</footer>
          </section>
        </aside>
      </div>

      <section class="bottom-band" aria-label="现场状态与重点工单">
        <section class="screen-panel alerts-panel">
          <header class="panel-heading"><div><span class="panel-kicker">ANDON · OPEN EVENTS</span><h2>实时异常</h2></div><strong class="alert-total" :class="{ 'signal-danger': data.summary.openAlerts > 0 }">{{ number(data.summary.openAlerts) }}</strong></header>
          <ul v-if="data.alerts.length" class="alert-stream">
            <li v-for="alert in data.alerts.slice(0, 4)" :key="alert.alertId" :class="{ severe: alert.alertLevel === '3' }">
              <i class="alert-accent" /><div class="alert-content"><div class="alert-top"><strong>{{ alert.alertType }}</strong><time>{{ elapsed(alert.createTime) }}</time></div><span class="alert-unit">{{ alert.unitName || '未关联生产单元' }}<template v-if="alert.equipmentName"> · {{ alert.equipmentName }}</template></span><span class="alert-meta"><b>{{ alert.status === '0' ? '待响应' : '处理中' }}</b><small>{{ alert.alertNo }}</small></span></div>
            </li>
          </ul>
          <div v-else class="empty-inline"><CircleCheck /><span>当前范围没有未关闭安灯</span></div>
          <footer class="panel-footnote"><button v-if="modulePath('安灯')" class="text-action" type="button" @click="openModule('安灯')">进入安灯管理 <ArrowRight /></button><span>显示当前未关闭事件</span></footer>
        </section>

        <section id="screen-equipment" class="screen-panel equipment-panel">
          <header class="panel-heading"><div><span class="panel-kicker">EQUIPMENT · REGISTER STATUS</span><h2>设备台账状态</h2></div><span class="panel-tag">{{ equipmentTotal }} 台</span></header>
          <div class="equipment-overview">
            <div class="equipment-visual"><ScreenChart :option="equipmentChart" label="设备台账可用、故障和停用数量" /><div class="equipment-center"><strong>{{ equipmentTotal }}</strong><span>台账设备</span></div></div>
            <div class="equipment-legend"><span><i class="status-chip chip-ok" />可用<b>{{ number(data.equipment.available) }}</b></span><span><i class="status-chip chip-alert" />故障 / 维修<b>{{ number(data.equipment.fault) }}</b></span><span><i class="status-chip chip-idle" />停用<b>{{ number(data.equipment.disabled) }}</b></span></div>
          </div>
          <ul class="equipment-assets"><li v-for="asset in data.equipmentAssets.slice(0, 5)" :key="asset.equipmentId" :class="assetState(asset)"><i /><span><strong>{{ asset.equipmentName }}</strong><small>{{ asset.equipmentCode }} · {{ asset.unitName || '未分配' }}</small></span><b>{{ equipmentState(asset) }}</b></li><li v-if="!data.equipmentAssets.length" class="asset-empty">当前授权范围没有可列出的设备</li></ul>
          <footer class="panel-footnote">来自设备台账与维修工单；非 PLC 实时遥测，OEE 未接入。</footer>
        </section>

        <section id="screen-orders" class="screen-panel order-panel">
          <header class="panel-heading"><div><span class="panel-kicker">WORK ORDER · LIVE QUEUE</span><h2>重点工单</h2></div><div class="order-tools"><span class="panel-tag">逾期与暂停优先 · {{ number(data.workOrders.length) }} 条</span><button v-if="modulePath('工单')" class="text-action" type="button" @click="openModule('工单')">全部工单 <ArrowRight /></button></div></header>
          <div class="orders-table-wrap"><table class="orders-table"><thead><tr><th>工单 / 产品</th><th>生产单元</th><th>工序进度</th><th>计划完成</th><th>状态</th><th><span class="sr-only">详情</span></th></tr></thead><tbody>
            <tr v-for="order in data.workOrders.slice(0, 5)" :key="order.workOrderId" tabindex="0" @click="showOrder(order)" @keydown.enter="showOrder(order)"><td><strong class="order-code">{{ order.workOrderNo }}</strong><span class="order-product">{{ order.itemName || '未关联产品' }} · {{ number(order.planQty) }} {{ order.unit || '' }}</span></td><td>{{ order.unitName || '未分配' }}</td><td><div class="order-progress"><span><i :style="{ width: `${progress(order)}%` }" /></span><b>{{ order.totalSteps ? `${progress(order)}%` : '—' }}</b></div><small>{{ number(order.completedSteps) }} / {{ number(order.totalSteps) }} 道工序</small></td><td :class="{ 'signal-danger': order.overdue }">{{ shortDate(order.planEndTime) }}<small v-if="order.overdue">已逾期</small></td><td><span class="order-status" :class="`status-${order.status}`">{{ orderStatuses[order.status] || '未知状态' }}</span></td><td><button class="table-detail" type="button" :aria-label="`查看${order.workOrderNo}详情`" @click.stop="showOrder(order)"><ArrowRight /></button></td></tr>
            <tr v-if="!data.workOrders.length"><td colspan="6" class="table-empty">当前范围暂无在制或近期完工工单</td></tr>
          </tbody></table></div>
        </section>
      </section>

      <footer class="screen-footer"><span><i class="live-dot" :class="{ 'is-offline': !realtimeConnected }" />{{ realtimeConnected ? 'WebSocket 通知在线' : 'REST 轮询保障' }} · 数据更新时间 {{ formatTime(data.generatedAt) }}</span><span>统计时区 Asia/Shanghai <b>·</b> 账号数据范围 {{ data.dataScope }}</span></footer>
    </template>

    <dialog ref="orderDialog" class="screen-order-dialog" aria-labelledby="order-dialog-title" @click="onDialogClick" @close="selectedOrder = null">
      <template v-if="selectedOrder"><header><div><span class="muted">工单详情</span><h2 id="order-dialog-title">{{ selectedOrder.workOrderNo }}</h2></div><button class="tool-button" type="button" aria-label="关闭详情" @click="orderDialog?.close()"><Close /></button></header><dl class="order-detail-grid"><div><dt>产品</dt><dd>{{ selectedOrder.itemName || '未关联产品' }}</dd></div><div><dt>生产单元</dt><dd>{{ selectedOrder.unitName || '未分配' }}</dd></div><div><dt>计划数量</dt><dd>{{ number(selectedOrder.planQty) }} {{ selectedOrder.unit }}</dd></div><div><dt>工单状态</dt><dd>{{ orderStatuses[selectedOrder.status] || '未知状态' }}</dd></div><div><dt>计划完成</dt><dd>{{ selectedOrder.planEndTime || '未设置' }}</dd></div><div><dt>工序进度</dt><dd>{{ number(selectedOrder.completedSteps) }} / {{ number(selectedOrder.totalSteps) }} 道</dd></div></dl><p class="dialog-note">页面仅呈现 MES 已记录的工单与工序数据；没有单车序列号时不生成单车追溯履历。</p><button v-if="modulePath('工单')" class="screen-primary" type="button" @click="openModule('工单')">前往工单管理 <ArrowRight /></button></template>
    </dialog>
  </main>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, CircleCheck, Close, FullScreen, MapLocation, OfficeBuilding, Refresh, VideoPause, VideoPlay, Warning } from '@element-plus/icons-vue'
import type { ScreenEquipmentAsset, ScreenWorkOrder } from '@/api/dashboard'
import ProductionMap from './components/ProductionMap.vue'
import ScreenChart from './components/ScreenChart.vue'
import { defectOption, equipmentOption, productionOption } from './chartOptions'
import { useProductionScreen } from './useProductionScreen'
import { findModulePath, type DashboardModule } from './moduleNavigation'

type SceneMode = 'production' | 'quality' | 'equipment' | 'review'
const scenes: Array<{ id: SceneMode; label: string }> = [
  { id: 'production', label: '生产运营' }, { id: 'quality', label: '质量分析' },
  { id: 'equipment', label: '设备运维' }, { id: 'review', label: '月度复盘' }
]
const router = useRouter()
const { days, period, workUnitId, data, appliedQuery, filtersPending, loading, error, autoRefresh, realtimeConnected, countdown, clock, refresh } = useProductionScreen()
const displayDays = computed(() => appliedQuery.value?.days ?? days.value)
const appliedUnitName = computed(() => {
  const id = appliedQuery.value?.workUnitId
  return id ? data.value?.workUnits.find(unit => String(unit.unitId) === id)?.unitName || `生产单元 ${id}`
    : data.value?.dataScope === 'SELF' ? '本人授权范围' : '全厂生产单元'
})
const screenElement = ref<HTMLElement>()
const orderDialog = ref<HTMLDialogElement>()
const selectedOrder = ref<ScreenWorkOrder | null>(null)
const selectedProcess = ref<number | null>(null)
const sceneMode = ref<SceneMode>('production')
const mapMode = ref<'floor' | 'china'>('floor')
const isFullscreen = ref(false)
const orderStatuses: Record<string, string> = { '0': '已创建', '1': '生产中', '2': '已完工', '3': '已关闭', '4': '已下达', '5': '已暂停', '6': '已取消' }
const timeText = computed(() => new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', hour12: false, hour: '2-digit', minute: '2-digit', second: '2-digit' }).format(clock.value))
const dateText = computed(() => new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit', weekday: 'long' }).format(clock.value))
const selectableUnits = computed(() => [...(data.value?.workUnits || [])].sort((a, b) => a.unitType.localeCompare(b.unitType) || a.unitName.localeCompare(b.unitName, 'zh-CN')))
const productionChart = computed(() => data.value ? productionOption(data.value) : {})
const defectChart = computed(() => data.value ? defectOption(data.value) : {})
const equipmentChart = computed(() => data.value ? equipmentOption(data.value) : {})
const equipmentTotal = computed(() => data.value ? data.value.equipment.available + data.value.equipment.fault + data.value.equipment.disabled : 0)
const completedInPeriod = computed(() => data.value?.trend.reduce((sum, point) => sum + point.completed, 0) || 0)
const today = computed(() => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit' }).format(clock.value))
const plannedToday = computed(() => data.value?.trend.find(point => point.date === today.value)?.planned || 0)
const completedToday = computed(() => data.value?.summary.todayCompletedWorkOrders || 0)
const progressRate = computed(() => plannedToday.value ? Math.min(100, Math.round(completedToday.value * 100 / plannedToday.value)) : 0)
const remainingToday = computed(() => Math.max(0, plannedToday.value - completedToday.value))
const progressTone = computed(() => !plannedToday.value ? 'is-empty' : progressRate.value < 80 ? 'is-danger' : progressRate.value < 95 ? 'is-warning' : 'is-good')
const maxProcessRecords = computed(() => Math.max(1, ...(data.value?.processes.map(process => process.total) || [1])))
const totalDefectQuantity = computed(() => data.value?.defects.reduce((sum, defect) => sum + defect.quantity, 0) || 0)

watch(() => data.value?.processes, processes => {
  if (!processes?.some(process => process.processId === selectedProcess.value)) selectedProcess.value = processes?.[0]?.processId ?? null
})

function setScene(scene: SceneMode) {
  sceneMode.value = scene
  period.value = scene === 'review' ? 'month' : 'days'
}
function number(value: number | null | undefined) {
  return value === null || value === undefined ? '—' : new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 1 }).format(value)
}
function rate(value: number | null) { return value === null ? '—' : value.toFixed(1) }
function progress(order: ScreenWorkOrder) { return order.totalSteps ? Math.min(100, Math.round(order.completedSteps / order.totalSteps * 100)) : 0 }
function formatTime(value: string) { return value.replace('T', ' ').slice(11, 19) }
function shortDate(value: string | null) { return value ? value.replace('T', ' ').slice(5, 16) : '未设置' }
function elapsed(value: string) {
  const timestamp = Date.parse(value.includes('T') ? value : `${value.replace(' ', 'T')}+08:00`)
  const minutes = Math.max(0, Math.floor((clock.value.getTime() - timestamp) / 60000))
  if (!Number.isFinite(minutes)) return '时间未知'
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  if (minutes < 1440) return `${Math.floor(minutes / 60)} 小时前`
  return `${Math.floor(minutes / 1440)} 天前`
}
function materialTone(coverage: number | null) {
  return coverage === null ? 'is-unmeasured' : coverage < 80 ? 'is-critical' : coverage < 100 ? 'is-warning' : 'is-covered'
}
function equipmentState(asset: ScreenEquipmentAsset) {
  if (asset.status !== '0') return '停用'
  if (asset.runningStatus === '1' || asset.openRepairs > 0) return '故障 / 维修'
  return '台账可用'
}
function assetState(asset: ScreenEquipmentAsset) {
  return { 'is-disabled': asset.status !== '0', 'is-fault': asset.status === '0' && (asset.runningStatus === '1' || asset.openRepairs > 0), 'is-available': asset.status === '0' && asset.runningStatus === '0' && asset.openRepairs === 0 }
}
function selectUnit(unitId: number) { workUnitId.value = String(unitId) === workUnitId.value ? '' : String(unitId) }
function jumpTo(id: string) { document.getElementById(id)?.scrollIntoView({ behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth', block: 'nearest' }) }
function modulePath(keyword: DashboardModule) { return findModulePath(router.getRoutes(), keyword) }
function openModule(keyword: DashboardModule) {
  const path = modulePath(keyword)
  if (path) { orderDialog.value?.close(); void router.push(path) }
}
async function showOrder(order: ScreenWorkOrder) { selectedOrder.value = order; await nextTick(); orderDialog.value?.showModal() }
function onDialogClick(event: MouseEvent) {
  const dialog = orderDialog.value
  if (!dialog || event.target !== dialog) return
  const rect = dialog.getBoundingClientRect()
  if (event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom) dialog.close()
}
async function toggleFullscreen() {
  try {
    if (document.fullscreenElement) await document.exitFullscreen()
    else if (screenElement.value?.requestFullscreen) await screenElement.value.requestFullscreen()
    else ElMessage.info('当前浏览器不支持全屏，请使用浏览器的全屏功能')
  } catch { ElMessage.warning('暂时无法进入全屏，请重试') }
}
function syncFullscreen() { isFullscreen.value = document.fullscreenElement === screenElement.value }
onMounted(() => document.addEventListener('fullscreenchange', syncFullscreen))
onBeforeUnmount(() => document.removeEventListener('fullscreenchange', syncFullscreen))
</script>

<style lang="scss" src="./screen.scss" />
