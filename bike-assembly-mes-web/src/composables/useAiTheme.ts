import { computed, onBeforeUnmount, onMounted, readonly, ref, watch, type Ref } from 'vue'

const STORAGE_KEY = 'mes.ai.theme.v1'
const theme = ref<'light' | 'dark'>('light')
const workbenchActive = ref(false)

function readTheme() {
  try { return localStorage.getItem(STORAGE_KEY) === 'dark' ? 'dark' : 'light' }
  catch { return 'light' }
}

export function useAiTheme() {
  const isDark = computed(() => theme.value === 'dark')
  const isAppliedDark = computed(() => workbenchActive.value && isDark.value)
  function toggleTheme() {
    theme.value = isDark.value ? 'light' : 'dark'
    try { localStorage.setItem(STORAGE_KEY, theme.value) } catch { /* Session-only theme still works. */ }
  }
  return { theme: readonly(theme), isDark, isAppliedDark, toggleTheme }
}

/** Document scope also reaches teleported menus and dialogs; business routes stay light. */
export function useAiWorkbenchTheme(active: Ref<boolean>) {
  theme.value = readTheme()
  const state = useAiTheme()
  watch([active, state.isDark], ([enabled, dark]) => {
    workbenchActive.value = enabled
    document.documentElement.classList.toggle('ai-workbench-dark', enabled && dark)
  }, { immediate: true, flush: 'sync' })
  function syncStorage(event: StorageEvent) {
    if (event.storageArea === localStorage && (event.key === STORAGE_KEY || event.key === null)) theme.value = readTheme()
  }
  onMounted(() => window.addEventListener('storage', syncStorage))
  onBeforeUnmount(() => {
    workbenchActive.value = false
    window.removeEventListener('storage', syncStorage)
    document.documentElement.classList.remove('ai-workbench-dark')
  })
  return state
}
