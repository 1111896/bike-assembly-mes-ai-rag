import { computed, onBeforeUnmount, onMounted, ref, shallowRef, watch } from 'vue'
import { getDashboardScreen, type DashboardScreen } from '@/api/dashboard'
import { useWebSocket } from '@/utils/useWebSocket'

export function useProductionScreen() {
  const days = ref(7)
  const period = ref<'days' | 'month'>('days')
  const workUnitId = ref('')
  const data = shallowRef<DashboardScreen | null>(null)
  const appliedQuery = shallowRef<{ days: number; period: 'days' | 'month'; workUnitId: string } | null>(null)
  const filtersPending = computed(() => appliedQuery.value !== null &&
    (appliedQuery.value.days !== days.value || appliedQuery.value.period !== period.value || appliedQuery.value.workUnitId !== workUnitId.value))
  const loading = ref(false)
  const error = ref('')
  const autoRefresh = ref(true)
  const realtimeConnected = ref(false)
  const countdown = ref(30)
  const clock = ref(new Date())
  let sequence = 0
  let disposed = false
  let timer: number | undefined
  let eventTimer: number | undefined
  let unsubscribe: Array<() => void> = []
  let lastSuccess = 0

  async function refresh() {
    const current = ++sequence
    const query = { days: days.value, period: period.value, workUnitId: workUnitId.value }
    loading.value = true
    try {
      const response = await getDashboardScreen({
        days: query.days,
        ...(query.period === 'month' ? { period: 'month' as const } : {}),
        ...(query.workUnitId ? { workUnitId: Number(query.workUnitId) } : {})
      })
      // Filters can change while requests are in flight. Only the latest response wins.
      if (disposed || current !== sequence) return
      data.value = response
      appliedQuery.value = query
      error.value = ''
      lastSuccess = Date.now()
    } catch (cause) {
      if (disposed || current !== sequence) return
      error.value = cause instanceof Error ? cause.message : '暂时无法更新数据'
    } finally {
      if (!disposed && current === sequence) {
        loading.value = false
        countdown.value = 30
      }
    }
  }

  function onVisible() {
    if (!document.hidden && autoRefresh.value && !loading.value && Date.now() - lastSuccess >= 30000) void refresh()
  }

  watch([days, period, workUnitId], () => void refresh())
  watch(autoRefresh, () => { countdown.value = 30 })
  onMounted(() => {
    void refresh()
    const ws = useWebSocket()
    ws.connect()
    const scheduleRefresh = () => {
      if (eventTimer !== undefined) window.clearTimeout(eventTimer)
      eventTimer = window.setTimeout(() => {
        eventTimer = undefined
        if (!disposed && !document.hidden) void refresh()
      }, 350)
    }
    unsubscribe = ['WORK_ORDER', 'QUALITY', 'ANDON', 'INVENTORY', 'REPAIR']
      .map(type => ws.onWsMessage(type, scheduleRefresh))
    unsubscribe.push(ws.onWsConnectionChange(connected => {
      realtimeConnected.value = connected
      if (connected) scheduleRefresh()
    }))
    timer = window.setInterval(() => {
      clock.value = new Date()
      if (!autoRefresh.value || document.hidden || loading.value) return
      countdown.value -= 1
      if (countdown.value <= 0) void refresh()
    }, 1000)
    document.addEventListener('visibilitychange', onVisible)
  })
  onBeforeUnmount(() => {
    disposed = true
    sequence += 1
    window.clearInterval(timer)
    if (eventTimer !== undefined) window.clearTimeout(eventTimer)
    unsubscribe.forEach(off => off())
    document.removeEventListener('visibilitychange', onVisible)
  })

  return { days, period, workUnitId, data, appliedQuery, filtersPending, loading, error, autoRefresh, realtimeConnected, countdown, clock, refresh }
}
