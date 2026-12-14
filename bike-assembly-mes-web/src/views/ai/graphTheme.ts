import { useAiTheme } from '@/composables/useAiTheme'

/** Canvas text and tooltips cannot inherit CSS colors. Keep their theme reactive. */
export function graphAppearance() {
  const { isAppliedDark: isDark } = useAiTheme()
  return {
    textStyle: { color: isDark.value ? '#c1c4b9' : '#333' },
    tooltip: {
      trigger: 'item' as const,
      backgroundColor: isDark.value ? '#252824' : '#fff',
      borderColor: isDark.value ? '#484d42' : '#e7e9e5',
      textStyle: { color: isDark.value ? '#e8e7e0' : '#262a28' },
    },
  }
}
