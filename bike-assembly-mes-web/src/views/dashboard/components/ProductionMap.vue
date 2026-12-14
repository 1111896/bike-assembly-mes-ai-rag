<template>
  <section class="map-stage" aria-label="生产位置和工位状态">
    <div v-if="mode === 'floor'" class="floor-canvas">
      <div class="floor-watermark" aria-hidden="true">ASSEMBLY FLOOR</div>
      <div v-if="groups.length" class="workshop-grid">
        <article v-for="group in groups" :key="group.root.unitId" class="workshop-zone">
          <button class="zone-heading" type="button" :class="unitClass(group.root)" :aria-pressed="selectedUnitId === String(group.root.unitId)" @click="$emit('select', group.root.unitId)">
            <span class="zone-mark"><el-icon><OfficeBuilding /></el-icon></span>
            <span class="zone-copy"><small>车间区域</small><strong>{{ group.root.unitName }}</strong></span>
            <span class="zone-total"><b>{{ aggregate(group.root).activeWorkOrders }}</b><small>在制工单</small></span>
            <i class="state-lamp" :class="unitClass(group.root)" />
          </button>
          <div v-if="group.lines.length" class="line-stack" :class="{ 'has-layout': group.lines.every(line => line.layoutX != null && line.layoutY != null) }">
            <section v-for="(line, lineIndex) in group.lines" :key="line.unitId" class="production-line" :style="lineStyle(line, lineIndex, group.lines.length)">
              <button class="line-node" type="button" :class="unitClass(line)" :aria-pressed="selectedUnitId === String(line.unitId)" @click="$emit('select', line.unitId)">
                <strong>{{ line.unitName }}</strong>
                <span class="node-stat"><b>{{ aggregate(line).activeWorkOrders }}</b>在制</span>
                <span v-if="aggregate(line).faultEquipment" class="node-fault"><b>{{ aggregate(line).faultEquipment }}</b>设备故障</span>
                <span v-if="aggregate(line).openAlerts" class="node-alert"><b>{{ aggregate(line).openAlerts }}</b>安灯</span>
                <i class="state-lamp" :class="unitClass(line)" />
              </button>
              <div v-if="stations(line).length" class="station-rail" aria-label="工位状态">
                <button v-for="station in stations(line)" :key="station.unitId" class="station-node" type="button" :class="unitClass(station)" :aria-pressed="selectedUnitId === String(station.unitId)" @click="$emit('select', station.unitId)">
                  <span class="station-symbol"><el-icon><Tools /></el-icon></span>
                  <strong :title="station.unitName">{{ station.unitName }}</strong>
                  <span class="station-count">{{ aggregate(station).activeWorkOrders }} 在制</span>
                  <span v-if="aggregate(station).faultEquipment" class="station-fault">{{ aggregate(station).faultEquipment }} 设备故障</span>
                  <i class="state-lamp" :class="unitClass(station)" />
                </button>
              </div>
            </section>
          </div>
          <div v-else-if="stations(group.root).length" class="station-rail root-stations">
            <button v-for="station in stations(group.root)" :key="station.unitId" class="station-node" type="button" :class="unitClass(station)" :aria-pressed="selectedUnitId === String(station.unitId)" @click="$emit('select', station.unitId)">
              <span class="station-symbol"><el-icon><Tools /></el-icon></span><strong :title="station.unitName">{{ station.unitName }}</strong>
              <span class="station-count">{{ aggregate(station).activeWorkOrders }} 在制</span><span v-if="aggregate(station).faultEquipment" class="station-fault">{{ aggregate(station).faultEquipment }} 设备故障</span><i class="state-lamp" :class="unitClass(station)" />
            </button>
          </div>
        </article>
      </div>
      <div v-else class="map-empty"><el-icon><OfficeBuilding /></el-icon><strong>当前范围没有可定位的生产单元</strong><span>工位地图仅依据 MES 生产单元层级生成</span></div>
      <div class="map-legend"><span><i class="legend-ok" />运行</span><span><i class="legend-warn" />有在制工单</span><span><i class="legend-fault" />设备故障</span><span><i class="legend-alert" />存在安灯</span><span><i class="legend-off" />空闲</span><span class="map-legend-note">示意布局 · 非地理定位</span></div>
    </div>

    <div v-else class="china-stage">
      <div ref="chinaMapElement" class="china-map" role="application" aria-label="中国厂区地图，可缩放和平移" />
      <div v-if="mapStatus === 'loading'" class="map-loading"><span class="loading-mark" />正在连接地图服务</div>
      <div v-if="mapStatus === 'unconfigured' || mapStatus === 'error'" class="map-unavailable">
        <el-icon><LocationInformation /></el-icon><strong>{{ mapStatus === 'unconfigured' ? '中国地图服务未配置' : '暂时无法载入中国地图' }}</strong>
        <span>{{ mapStatus === 'unconfigured' ? '配置 Web Key 和对应的开发安全码 / 生产代理密钥后可显示厂区点位' : '地图服务不可用；车间工位视图仍可正常使用' }}</span>
      </div>
      <div v-if="!mappedFactories.length && !factoryLocation" class="map-location-empty"><el-icon><LocationInformation /></el-icon><span>厂区位置待配置</span><small>由管理员维护真实厂区坐标；未配置地点不会生成地图点位</small></div>
      <div v-if="mapStatus === 'ready' && !mappedFactories.length && factoryLocation" class="factory-label"><i /><span><strong>{{ factoryLocation.name }}</strong><small>系统厂区配置</small></span></div>
      <div v-if="unlocatedFactories" class="unlocated-list"><strong>待定位厂区（{{ unlocatedFactories }}）</strong><button v-for="factory in unmappedFactories" :key="factory.factoryId" type="button" @click="$emit('selectFactory', factory.factoryId)">{{ factory.factoryName }} · 在制 {{ factory.activeWorkOrders }} 单</button></div>
      <div class="china-note">地图显示真实厂区坐标与 MES 在制工单、质量、安灯及设备统计。未配置坐标的厂区不会绘制虚构点位。</div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { LocationInformation, OfficeBuilding, Tools } from '@element-plus/icons-vue'
import type { DashboardScreen } from '@/api/dashboard'

declare global {
  interface Window {
    _AMapSecurityConfig?: { securityJsCode?: string; serviceHost?: string }
    AMap?: AMapSdk
  }
}

interface AMapInstance {
  add(overlay: unknown): void
  clearMap(): void
  destroy(): void
  on(event: 'complete', handler: () => void): void
  setCenter(position: [number, number]): void
  setZoom(zoom: number): void
  resize(): void
}

interface AMapSdk {
  Map: new (container: HTMLElement, options: Record<string, unknown>) => AMapInstance
  Marker: new (options: Record<string, unknown>) => unknown
}

type Unit = DashboardScreen['workUnits'][number]
type Location = NonNullable<DashboardScreen['factoryLocation']>
const props = defineProps<{
  mode: 'floor' | 'china'
  workUnits: Unit[]
  factories: NonNullable<DashboardScreen['factories']>
  selectedUnitId: string
  selectedFactoryId: string
  factoryLocation: Location | null
}>()
const emit = defineEmits<{ select: [unitId: number]; selectFactory: [factoryId: number] }>()

const chinaMapElement = ref<HTMLDivElement>()
const mapStatus = ref<'idle' | 'loading' | 'ready' | 'unconfigured' | 'error'>('idle')
const unitsById = computed(() => new Map(props.workUnits.map(unit => [unit.unitId, unit])))
const childrenByParent = computed(() => {
  const map = new Map<number, Unit[]>()
  for (const unit of props.workUnits) {
    const parentUnitId = unit.parentUnitId ?? 0
    const children = map.get(parentUnitId) || []
    children.push(unit)
    map.set(parentUnitId, children)
  }
  return map
})
const mappedFactories = computed(() => props.factories.filter(factory => factory.latitude !== null && factory.longitude !== null))
const unmappedFactories = computed(() => props.factories.filter(factory => factory.latitude === null || factory.longitude === null))
const unlocatedFactories = computed(() => unmappedFactories.value.length)
const groups = computed(() => {
  const items = props.workUnits
  const roots = items.filter(unit => unit.unitType === 'W' || !unitsById.value.has(unit.parentUnitId ?? 0))
  const grouped = roots.map(root => {
    const direct = childrenByParent.value.get(root.unitId) || []
    const lines = direct.filter(unit => unit.unitType === 'L')
    const stations = direct.filter(unit => unit.unitType === 'S')
    return { root, lines, stations }
  })
  return grouped.length ? grouped : items.filter(unit => unit.unitType === 'L').map(root => ({ root, lines: [], stations: childrenByParent.value.get(root.unitId) || [] }))
})

let mapInstance: AMapInstance | undefined
let mapObserver: ResizeObserver | undefined
let mapLoadTimer: number | undefined
let mapSequence = 0
let mapLoader: Promise<AMapSdk> | undefined

watch(() => [props.mode, props.factoryLocation, props.factories, props.selectedFactoryId] as const, () => { void renderChinaMap() }, { deep: true })
onBeforeUnmount(() => {
  mapSequence++
  if (mapLoadTimer !== undefined) window.clearTimeout(mapLoadTimer)
  mapObserver?.disconnect()
  mapInstance?.destroy()
  mapInstance = undefined
})

function descendants(unitId: number, seen = new Set<number>()): Unit[] {
  if (seen.has(unitId)) return []
  seen.add(unitId)
  const children = childrenByParent.value.get(unitId) || []
  return [...children, ...children.flatMap(child => descendants(child.unitId, seen))]
}

function aggregate(unit: Unit) {
  return [unit, ...descendants(unit.unitId)].reduce((totals, current) => ({
    activeWorkOrders: totals.activeWorkOrders + (current.activeWorkOrders || 0),
    openAlerts: totals.openAlerts + (current.openAlerts || 0),
    availableEquipment: totals.availableEquipment + (current.availableEquipment || 0),
    faultEquipment: totals.faultEquipment + (current.faultEquipment || 0)
  }), { activeWorkOrders: 0, openAlerts: 0, availableEquipment: 0, faultEquipment: 0 })
}

function stations(unit: Unit) {
  return (childrenByParent.value.get(unit.unitId) || []).filter(child => child.unitType === 'S')
}

function lineStyle(unit: Unit, index: number, count: number) {
  if (unit.layoutX == null || unit.layoutY == null) return undefined
  const x = Math.max(0, Math.min(100, Number(unit.layoutX)))
  const y = Math.max(0, Math.min(100, Number(unit.layoutY)))
  return { left: String(x) + '%', top: String(y) + '%', '--line-index': index, '--line-count': count }
}

function unitClass(unit: Unit) {
  const totals = aggregate(unit)
  return {
    'is-selected': props.selectedUnitId === String(unit.unitId),
    'has-alert': totals.openAlerts > 0,
    'is-fault': totals.openAlerts === 0 && totals.faultEquipment > 0,
    'is-running': totals.openAlerts === 0 && totals.faultEquipment === 0 && totals.activeWorkOrders > 0,
    'is-idle': totals.openAlerts === 0 && totals.faultEquipment === 0 && totals.activeWorkOrders === 0
  }
}

async function renderChinaMap() {
  const sequence = ++mapSequence
  await nextTick()
  if (props.mode !== 'china') {
    if (mapLoadTimer !== undefined) window.clearTimeout(mapLoadTimer)
    mapLoadTimer = undefined
    mapObserver?.disconnect()
    mapObserver = undefined
    mapInstance?.destroy()
    mapInstance = undefined
    mapStatus.value = 'idle'
    return
  }
  if (!chinaMapElement.value) return
  const key = import.meta.env.VITE_AMAP_KEY?.trim()
  const devSecurityCode = import.meta.env.DEV ? import.meta.env.VITE_AMAP_DEV_SECURITY_CODE?.trim() : ''
  if (!key || (import.meta.env.DEV && !devSecurityCode)) {
    mapStatus.value = 'unconfigured'
    return
  }
  mapStatus.value = 'loading'
  try {
    const sdk = await loadAmap(key, devSecurityCode)
    if (sequence !== mapSequence || props.mode !== 'china' || !chinaMapElement.value) return
    const points = mappedFactories.value
    const location = props.factoryLocation
    const center: [number, number] = points.length
      ? [points[0].longitude as number, points[0].latitude as number]
      : location ? [location.longitude, location.latitude] : [104, 35]
    const needsMapReady = !mapInstance
    if (needsMapReady) {
      mapInstance = new sdk.Map(chinaMapElement.value, {
        center,
        zoom: points.length > 1 ? 4.4 : (points.length || location ? 6 : 4.4),
        viewMode: '2D',
        mapStyle: 'amap://styles/darkblue',
        showLabel: true,
        resizeEnable: true,
        doubleClickZoom: false,
        zoomEnable: true,
        dragEnable: true
      })
      const currentMap = mapInstance
      currentMap.on('complete', () => {
        if (sequence !== mapSequence || currentMap !== mapInstance) return
        if (mapLoadTimer !== undefined) window.clearTimeout(mapLoadTimer)
        mapLoadTimer = undefined
        mapStatus.value = 'ready'
      })
      mapLoadTimer = window.setTimeout(() => {
        mapLoadTimer = undefined
        if (sequence === mapSequence && currentMap === mapInstance && mapStatus.value === 'loading') mapStatus.value = 'error'
      }, 12000)
      mapObserver = new ResizeObserver(() => mapInstance?.resize())
      mapObserver.observe(chinaMapElement.value)
    }
    const activeMap = mapInstance
    if (!activeMap) throw new Error('地图实例未创建')
    if (!needsMapReady) {
      activeMap.clearMap()
      activeMap.setCenter(center)
      activeMap.setZoom(points.length > 1 ? 4.4 : (points.length || location ? 6 : 4.4))
    }
    for (const factory of points) {
      const marker = new sdk.Marker({
        position: [factory.longitude as number, factory.latitude as number],
        title: `${factory.factoryName} · 在制 ${factory.activeWorkOrders} · 初检 ${factory.firstPassRate ?? '—'}% · 安灯 ${factory.openAlerts} · 故障 ${factory.faultEquipment}`,
        anchor: 'bottom', animation: 'AMAP_ANIMATION_DROP'
      }) as { on?: (event: string, handler: () => void) => void }
      marker.on?.('click', () => emit('selectFactory', factory.factoryId))
      activeMap.add(marker)
    }
    if (!points.length && location) activeMap.add(new sdk.Marker({ position: center, title: location.name, anchor: 'bottom', animation: 'AMAP_ANIMATION_DROP' }))
    if (!needsMapReady) mapStatus.value = 'ready'
  } catch {
    if (mapLoadTimer !== undefined) window.clearTimeout(mapLoadTimer)
    mapLoadTimer = undefined
    if (sequence === mapSequence) mapStatus.value = 'error'
  }
}

function loadAmap(key: string, devSecurityCode: string): Promise<AMapSdk> {
  if (window.AMap) return Promise.resolve(window.AMap)
  if (mapLoader) return mapLoader
  window._AMapSecurityConfig = import.meta.env.DEV
    ? { securityJsCode: devSecurityCode }
    : { serviceHost: `${window.location.origin}/_AMapService` }
  const loader = new Promise<AMapSdk>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `https://webapi.amap.com/maps?v=2.0&key=${encodeURIComponent(key)}`
    script.async = true
    script.onload = () => window.AMap ? resolve(window.AMap) : reject(new Error('地图 SDK 未初始化'))
    script.onerror = () => reject(new Error('地图 SDK 加载失败'))
    document.head.appendChild(script)
  }).catch(error => {
    mapLoader = undefined
    throw error
  })
  mapLoader = loader
  return loader
}
</script>

<style scoped>
.map-stage { position: relative; min-width: 0; min-height: 0; height: 100%; overflow: hidden; }
.floor-canvas { position: relative; display: flex; min-height: 340px; height: 100%; flex-direction: column; justify-content: center; overflow: auto; padding: 12px; background: #0f171f; }
.floor-watermark { display: none; }
.workshop-grid { display: grid; grid-template-columns: minmax(0, 1fr); align-content: start; gap: 10px; width: 100%; }
.workshop-zone { min-width: 0; overflow: hidden; border: 1px solid #2c414d; background: #111b24; }
.zone-heading { display: flex; width: 100%; min-height: 54px; align-items: center; gap: 9px; padding: 8px 10px; border: 0; border-bottom: 1px solid #2a3c46; color: #f1f5f9; background: #18232c; text-align: left; }
.zone-heading:hover, .line-node:hover, .station-node:hover { background-color: #1d2b35; }
.zone-mark { display: grid; width: 30px; height: 30px; flex: 0 0 30px; place-items: center; color: #8eeaf1; background: #18323c; }
.zone-mark :deep(svg) { width: 16px; height: 16px; }
.zone-copy { display: flex; min-width: 0; flex: 1; flex-direction: column; }
.zone-copy small { color: #94a3b8; font-size: 8px; }
.zone-copy strong { overflow: hidden; color: #f1f5f9; font-size: 11px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.zone-total { display: flex; flex-direction: column; align-items: flex-end; }
.zone-total b { color: #d9f9fb; font: 600 17px/1.1 ui-monospace, Consolas, monospace; }
.zone-total small { color: #94a3b8; font-size: 8px; }
.state-lamp { width: 7px; height: 7px; flex: 0 0 7px; border: 1px solid #70808d; border-radius: 50%; background: #52606c; }
.state-lamp.is-running { border-color: #73e7a1; background: #2ed573; }
.state-lamp.has-alert { border-color: #ff8989; background: #ff5252; }
.state-lamp.is-fault { border-color: #ffc27c; background: #ff9f43; }
.line-stack { display: grid; gap: 8px; padding: 9px; }
.production-line { min-width: 0; padding-left: 10px; border-left: 1px solid #3a5663; }
.line-stack.has-layout { position: relative; display: block; min-height: 290px; padding: 0; background-image: linear-gradient(#20313b 1px, transparent 1px), linear-gradient(90deg, #20313b 1px, transparent 1px); background-size: 10% 10%; }
.line-stack.has-layout .production-line { position: absolute; width: min(240px, 30%); padding: 0; border: 1px solid #3a5663; background: #111b24f2; transform: translate(-50%, -50%); }
.line-node { display: flex; width: 100%; min-height: 39px; align-items: center; gap: 7px; padding: 6px 8px; border: 1px solid #2e414c; color: #e2e8f0; background: #151f28; text-align: left; }
.line-node.is-running { border-left: 2px solid #2ed573; }.line-node.is-fault { border-left: 2px solid #ff9f43; }.line-node.has-alert { border-left: 2px solid #ff5252; }
.line-node.is-selected, .station-node.is-selected, .zone-heading.is-selected { outline: 2px solid #16c2d5; outline-offset: -2px; }
.line-node strong { min-width: 0; flex: 1; overflow: hidden; font-size: 10px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.node-stat, .node-alert { flex: 0 0 auto; color: #aebdca; font-size: 8px; white-space: nowrap; }.node-stat b { margin-right: 3px; color: #f1f5f9; font: 600 10px ui-monospace, Consolas, monospace; }
.node-alert { color: #ff9292; }.node-alert b { margin-right: 3px; font: 600 9px ui-monospace, Consolas, monospace; }
.node-fault { color: #ffbd71; font-size: 8px; white-space: nowrap; }.node-fault b { margin-right: 3px; font: 600 9px ui-monospace, Consolas, monospace; }
.line-node .state-lamp { margin-left: 1px; }
.station-rail { position: relative; display: flex; gap: 7px; overflow-x: auto; padding: 9px 5px 3px 10px; scrollbar-color: #344c58 transparent; scrollbar-width: thin; }
.station-rail::before { position: absolute; top: 0; left: 0; width: calc(100% - 14px); height: 9px; border-bottom: 1px solid #344c58; border-left: 1px solid #344c58; content: ''; pointer-events: none; }
.station-node { display: grid; min-width: 106px; max-width: 170px; min-height: 52px; grid-template-columns: 22px minmax(0, 1fr) 7px; grid-template-rows: auto auto auto; align-items: center; column-gap: 6px; padding: 6px; border: 1px solid #2e414c; color: #e2e8f0; background: #121d26; text-align: left; }
.station-node.is-running { border-bottom: 2px solid #2ed573; }.station-node.is-fault { border-bottom: 2px solid #ff9f43; }.station-node.has-alert { border-bottom: 2px solid #ff5252; }
.station-symbol { display: grid; grid-row: 1 / 4; width: 22px; height: 22px; place-items: center; color: #9aeaf0; background: #19313a; }
.station-symbol :deep(svg) { width: 13px; height: 13px; }
.station-node strong { overflow: hidden; color: #f1f5f9; font-size: 9px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.station-count { color: #aebdca; font-size: 8px; }.station-fault { color: #ffbd71; font-size: 8px; }.station-node .state-lamp { grid-column: 3; grid-row: 1; }
.root-stations { padding: 8px; }
.map-legend { display: flex; flex-wrap: wrap; align-items: center; gap: 6px 12px; padding: 9px 2px 0; color: #aebdca; font-size: 8px; }
.map-legend span { display: inline-flex; align-items: center; gap: 5px; }.map-legend i { width: 6px; height: 6px; border: 1px solid #71808d; border-radius: 50%; }
.legend-ok { background: #2ed573; }.legend-warn, .legend-fault { background: #ff9f43; }.legend-alert { background: #ff5252; }.legend-off { background: #64748b; }
.map-legend .map-legend-note { margin-left: auto; color: #94a3b8; }
.map-empty { display: grid; min-height: 200px; align-content: center; justify-items: center; gap: 8px; color: #aebdca; text-align: center; }
.map-empty :deep(svg) { width: 26px; height: 26px; color: var(--cyan); }.map-empty strong { color: #f1f5f9; font-size: 12px; }.map-empty span { font-size: 10px; }
.china-stage { position: relative; min-height: 340px; height: 100%; background: #0f171f; }.china-map { position: absolute; inset: 0; width: 100%; height: 100%; }
.map-loading { position: absolute; top: 10px; left: 12px; display: flex; align-items: center; gap: 7px; color: #d4dde4; font-size: 10px; pointer-events: none; }
.loading-mark { width: 6px; height: 6px; border-radius: 50%; background: var(--cyan); }
.map-location-empty, .map-unavailable { border: 1px solid #3b525e; color: #d4dde4; background: #111a22f2; }
.map-location-empty { position: absolute; top: 12px; right: 12px; display: flex; max-width: 210px; flex-direction: column; gap: 3px; padding: 8px 10px; pointer-events: none; }
.map-location-empty :deep(svg), .map-unavailable :deep(svg) { color: var(--orange); }.map-location-empty span { font-size: 10px; font-weight: 600; }.map-location-empty small { color: var(--muted); font-size: 8px; line-height: 1.45; }
.map-unavailable { position: absolute; top: 50%; left: 50%; display: flex; width: min(300px, calc(100% - 28px)); flex-direction: column; align-items: center; gap: 7px; padding: 17px; transform: translate(-50%, -50%); text-align: center; }
.map-unavailable :deep(svg) { width: 23px; height: 23px; }.map-unavailable strong { color: var(--text); font-size: 11px; }.map-unavailable span { font-size: 9px; line-height: 1.5; }
.factory-label { position: absolute; top: 9px; left: 10px; display: flex; align-items: center; gap: 7px; padding: 6px 8px; border: 1px solid #75613e; background: #111a22e8; pointer-events: none; }
.factory-label > i { width: 7px; height: 7px; border-radius: 50%; background: var(--orange); }.factory-label span { display: flex; flex-direction: column; }.factory-label strong { color: var(--text); font-size: 10px; }.factory-label small { color: var(--muted); font-size: 8px; }
.china-note { position: absolute; right: 10px; bottom: 8px; max-width: 75%; color: #aebdca; font-size: 8px; text-align: right; pointer-events: none; }
@media (min-width: 2500px) and (min-height: 1200px) {
  .floor-canvas, .china-stage { min-height: 500px; }
  .workshop-grid { gap: 13px; }
  .zone-heading { min-height: 68px; padding: 11px 14px; }.zone-copy strong { font-size: 18px; }.zone-copy small { font-size: 12px; }
  .zone-mark { width: 38px; height: 38px; flex-basis: 38px; }.zone-total b { font-size: 25px; }.zone-total small { font-size: 14px; }
  .line-stack { gap: 11px; padding: 12px; }.line-node { min-height: 50px; padding: 8px 11px; }.line-node strong { font-size: 15px; }
  .node-stat, .node-alert, .node-fault { font-size: 12px; }.node-stat b, .node-alert b, .node-fault b { font-size: 14px; }
  .station-node { min-width: 150px; min-height: 66px; padding: 8px; }.station-node strong { font-size: 13px; }.station-count, .station-fault { font-size: 11px; }
  .map-legend { font-size: 12px; }
}
@media (min-width: 5000px) and (min-height: 2000px) {
  .floor-canvas, .china-stage { min-height: 1000px; padding: 28px; }
  .workshop-grid { gap: 22px; }.workshop-zone { border-radius: 8px; }
  .zone-heading { min-height: 120px; gap: 20px; padding: 22px 26px; }.zone-mark { width: 68px; height: 68px; flex-basis: 68px; }.zone-mark :deep(svg) { width: 32px; height: 32px; }
  .zone-copy small { font-size: 18px; }.zone-copy strong { font-size: 30px; }.zone-total b { font-size: 42px; }.zone-total small { font-size: 18px; }.state-lamp { width: 14px; height: 14px; flex-basis: 14px; }
  .line-stack { gap: 20px; padding: 24px; }.production-line { padding-left: 25px; border-left-width: 3px; }.line-node { min-height: 94px; gap: 20px; padding: 18px 22px; }.line-node strong { font-size: 25px; }
  .node-stat, .node-alert, .node-fault { font-size: 19px; }.node-stat b, .node-alert b, .node-fault b { font-size: 22px; }
  .station-rail { gap: 16px; padding: 24px 16px 8px 25px; }.station-rail::before { height: 24px; }.station-node { min-width: 250px; max-width: 360px; min-height: 122px; grid-template-columns: 48px minmax(0,1fr) 14px; gap: 14px; padding: 16px; }
  .station-symbol { width: 48px; height: 48px; }.station-symbol :deep(svg) { width: 26px; height: 26px; }.station-node strong { font-size: 21px; }.station-count, .station-fault { font-size: 17px; }
  .map-legend { gap: 12px 24px; padding-top: 22px; font-size: 18px; }.map-legend i { width: 12px; height: 12px; }
}
@media (max-width: 700px) {
  .floor-canvas { justify-content: flex-start; min-height: 350px; padding: 9px; }
  .workshop-grid { gap: 8px; }.zone-heading { min-height: 48px; padding: 7px 8px; }
  .line-stack { gap: 6px; padding: 7px; }.line-node { flex-wrap: wrap; gap: 5px 7px; padding: 7px; }.line-node strong { flex-basis: 40%; }
  .node-stat, .node-alert, .node-fault { font-size: 7px; }.station-node { min-width: 100px; }.map-legend { gap: 5px 8px; font-size: 7px; }.map-legend .map-legend-note { width: 100%; margin-left: 0; }
  .china-stage { min-height: 340px; }.china-note { max-width: 76%; font-size: 8px; }
}
</style>
