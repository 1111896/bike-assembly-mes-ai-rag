<template>
  <div class="task-report"><template v-for="(block, i) in blocks" :key="i">
    <pre v-if="block.kind === 'code'"><code>{{ block.text }}</code></pre>
    <h2 v-else-if="block.kind === 'heading'"><ReportInline :text="block.text" /></h2>
    <ul v-else-if="block.kind === 'list'"><li v-for="(line, j) in block.text.split('\n')" :key="j"><ReportInline :text="line" /></li></ul>
    <div v-else-if="block.kind === 'table'" class="report-table"><table><tbody><tr v-for="(row, j) in tableRows(block.text)" :key="j"><td v-for="(cell, k) in row" :key="k"><ReportInline :text="cell" /></td></tr></tbody></table></div>
    <p v-else><ReportInline :text="block.text" /></p>
  </template></div>
</template>
<script setup lang="ts">
import { computed, defineComponent, h } from 'vue'
const props = defineProps<{ content: string }>()
const ReportInline = defineComponent({
  props: { text: { type: String, required: true } },
  setup: props => () => h('span', props.text.split(/(\*\*[^*]+\*\*|`[^`]+`)/g).map(part =>
    part.startsWith('**') && part.endsWith('**') ? h('strong', part.slice(2, -2)) : part.startsWith('`') && part.endsWith('`') ? h('code', part.slice(1, -1)) : part))
})
function tableRows(text: string) {
  return text.split('\n').filter(line => !/^\s*\|?[\s:|-]+\|?\s*$/.test(line)).map(line => line.trim().replace(/^\||\|$/g, '').split('|').map(cell => cell.trim()))
}
// Model output is always inert text, including HTML and scripts.
const blocks = computed(() => {
  const result: { kind: string; text: string }[] = []
  let code = false
  for (const line of props.content.split('\n')) {
    if (line.trim().startsWith('```')) { code = !code; if (code) result.push({ kind: 'code', text: '' }); continue }
    if (code) { result[result.length - 1].text += line + '\n'; continue }
    if (!line.trim()) { result.push({ kind: 'space', text: '' }); continue }
    const heading = line.match(/^#{1,6}\s+(.+)/), list = line.match(/^\s*(?:[-*+] |\d+[.)] )(.+)/)
    const kind = heading ? 'heading' : list ? 'list' : line.trim().startsWith('|') ? 'table' : 'paragraph', text = heading?.[1] || list?.[1] || line
    const last = result[result.length - 1]
    if (last?.kind === kind && kind !== 'heading') last.text += '\n' + text
    else result.push({ kind, text })
  }
  return result.filter(b => b.kind !== 'space')
})
</script>
<style scoped>
.task-report{font-size:15px;line-height:1.85;overflow-wrap:anywhere;color:var(--ai-text,#3d453c)}.task-report h2{font-size:18px;font-weight:600;letter-spacing:-.2px;color:var(--ai-ink,#262a28);margin:28px 0 12px;line-height:1.6}.task-report h2:first-child{margin-top:0}.task-report p{white-space:pre-wrap;margin:0 0 18px}.task-report ul{padding-left:23px;margin:12px 0 20px}.task-report li{margin:8px 0}.task-report pre{white-space:pre-wrap;overflow-wrap:anywhere;background:var(--ai-soft,#f5f6f2);padding:17px;border-radius:5px;font-size:13px;line-height:1.75}.task-report :deep(strong){font-weight:600;color:var(--ai-ink,#30392b)}.task-report :deep(p code),.task-report :deep(li code){background:var(--ai-soft,#f1f3ed);padding:2px 5px;border-radius:3px;font-size:13px}.report-table{overflow:auto;margin:20px 0;max-width:100%}table{border-collapse:collapse;min-width:100%;font-size:13px}td{padding:12px 14px;border:0;border-bottom:1px solid var(--ai-line,#e7e9e5);min-width:90px;vertical-align:top}tr:first-child{font-weight:500;background:var(--ai-soft,#f7f8f4)}td:first-child{padding-left:9px}
@media(max-width:767px){.task-report{font-size:14px;line-height:1.9}.task-report h2{font-size:17px}td{padding:10px;min-width:85px}}
</style>
