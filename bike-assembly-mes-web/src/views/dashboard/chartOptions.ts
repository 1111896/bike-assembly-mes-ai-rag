import type { EChartsCoreOption } from 'echarts/core'
import type { DashboardScreen } from '@/api/dashboard'

const ink = '#64748b'
const blue = '#2563eb'
const grid = '#e9eef4'
const font = 'Inter, "Segoe UI", "Microsoft YaHei", sans-serif'
const tooltip = { trigger: 'axis', backgroundColor: '#ffffff', borderColor: '#dbe6f2', textStyle: { color: '#172033', fontFamily: font } }

export function productionOption(data: DashboardScreen): EChartsCoreOption {
  return {
    color: [blue, '#8bb4f5'],
    textStyle: { fontFamily: font },
    tooltip,
    grid: { left: 38, right: 16, top: 16, bottom: 30 },
    xAxis: { type: 'category', boundaryGap: true, data: data.trend.map(p => p.date.slice(5).replace('-', '/')), axisLine: { lineStyle: { color: grid } }, axisTick: { show: false }, axisLabel: { color: ink, fontSize: 11 } },
    yAxis: { type: 'value', minInterval: 1, min: 0, max: (range: { max: number }) => Math.max(1, range.max), splitLine: { lineStyle: { color: grid, type: 'dashed' } }, axisLabel: { color: ink, fontSize: 11 } },
    series: [
      { name: '实际完工（单）', type: 'bar', data: data.trend.map(p => p.completed), barMaxWidth: 16, itemStyle: { color: blue } },
      { name: '计划完工（单）', type: 'line', data: data.trend.map(p => p.planned), symbol: 'circle', symbolSize: 5, lineStyle: { color: '#8bb4f5', width: 2, type: 'dashed' }, itemStyle: { color: '#8bb4f5' } }
    ]
  }
}

export function qualityOption(data: DashboardScreen): EChartsCoreOption {
  return {
    tooltip: { ...tooltip, valueFormatter: (value: number | string) => `${value}%` },
    grid: { left: 43, right: 16, top: 15, bottom: 28 },
    textStyle: { fontFamily: font },
    xAxis: { type: 'category', data: data.trend.map(p => p.date.slice(5).replace('-', '/')), axisLine: { lineStyle: { color: grid } }, axisTick: { show: false }, axisLabel: { color: ink, fontSize: 10, interval: 'auto' } },
    yAxis: { type: 'value', min: 0, max: 100, interval: 50, axisLabel: { color: ink, fontSize: 10, formatter: '{value}%' }, splitLine: { lineStyle: { color: grid, type: 'dashed' } } },
    series: [{ name: '初检合格率', type: 'line', connectNulls: false, smooth: false, symbolSize: 6,
      data: data.trend.map(p => p.inspected ? Number((p.passed / p.inspected * 100).toFixed(1)) : null),
      lineStyle: { color: blue, width: 2 }, itemStyle: { color: blue }, areaStyle: { color: 'rgba(37,99,235,0.08)' } }]
  }
}

export function equipmentOption(data: DashboardScreen): EChartsCoreOption {
  const e = data.equipment
  return {
    tooltip: { trigger: 'item', backgroundColor: '#ffffff', borderColor: '#dbe6f2', textStyle: { color: '#172033' }, formatter: '{b}: {c} 台' },
    series: [{ type: 'pie', radius: ['72%', '88%'], center: ['50%', '50%'], avoidLabelOverlap: true, label: { show: false }, emphasis: { scale: false },
      data: [{ value: e.available, name: '可用', itemStyle: { color: blue } }, { value: e.fault, name: '故障 / 维修', itemStyle: { color: '#f59e0b' } }, { value: e.disabled, name: '停用', itemStyle: { color: '#cbd5e1' } }],
      emptyCircleStyle: { color: grid }, itemStyle: { borderColor: '#ffffff', borderWidth: 4 } }]
  }
}
