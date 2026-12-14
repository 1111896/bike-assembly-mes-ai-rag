import type { EChartsCoreOption } from 'echarts/core'
import type { DashboardScreen } from '@/api/dashboard'

const ink = '#aab8ba'
const cyan = '#16c2d5'
const green = '#2ed573'
const blue = '#7388ff'
const line = '#344249'
const font = 'Inter, "Segoe UI", "Microsoft YaHei", sans-serif'
const tooltip = {
  trigger: 'axis',
  backgroundColor: '#171e26',
  borderColor: '#465660',
  textStyle: { color: '#f1f5f9', fontFamily: font }
}

export function productionOption(data: DashboardScreen): EChartsCoreOption {
  return {
    color: [cyan, blue],
    textStyle: { fontFamily: font },
    tooltip,
    grid: { left: 42, right: 18, top: 18, bottom: 32 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: data.trend.map(point => point.date.slice(5).replace('-', '/')),
      axisLine: { lineStyle: { color: line } },
      axisTick: { show: false },
      axisLabel: { color: ink, fontSize: 11, hideOverlap: true }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      min: 0,
      max: (range: { max: number }) => Math.max(1, range.max),
      name: '完工工单',
      nameTextStyle: { color: ink, fontSize: 10, padding: [0, 0, 0, 6] },
      splitLine: { lineStyle: { color: line, type: 'dashed', opacity: .65 } },
      axisLabel: { color: ink, fontSize: 10 }
    },
    series: [
      {
        name: '实际完工工单',
        type: 'line',
        data: data.trend.map(point => point.completed),
        smooth: .2,
        symbol: 'circle',
        symbolSize: 5,
        lineStyle: { color: cyan, width: 3 },
        itemStyle: { color: cyan },
        areaStyle: { color: 'rgba(22,194,213,.10)' }
      },
      {
        name: '计划完工工单',
        type: 'line',
        data: data.trend.map(point => point.planned),
        symbol: 'none',
        lineStyle: { color: blue, width: 2, type: 'dashed' }
      }
    ]
  }
}

export function qualityOption(data: DashboardScreen): EChartsCoreOption {
  return {
    tooltip: { ...tooltip, valueFormatter: (value: number | string) => `${value}%` },
    grid: { left: 43, right: 18, top: 18, bottom: 30 },
    textStyle: { fontFamily: font },
    xAxis: {
      type: 'category',
      data: data.trend.map(point => point.date.slice(5).replace('-', '/')),
      axisLine: { lineStyle: { color: line } },
      axisTick: { show: false },
      axisLabel: { color: ink, fontSize: 10, interval: 'auto', hideOverlap: true }
    },
    yAxis: {
      type: 'value', min: 0, max: 100, interval: 50,
      axisLabel: { color: ink, fontSize: 10, formatter: '{value}%' },
      splitLine: { lineStyle: { color: line, type: 'dashed', opacity: .65 } }
    },
    series: [{
      name: '初检合格率', type: 'line', connectNulls: false, smooth: false, symbolSize: 5,
      data: data.trend.map(point => point.inspected ? Number((point.passed / point.inspected * 100).toFixed(1)) : null),
      lineStyle: { color: green, width: 2.5 }, itemStyle: { color: green },
      areaStyle: { color: 'rgba(46,213,115,.08)' }
    }]
  }
}

export function defectOption(data: DashboardScreen): EChartsCoreOption {
  const defects = data.defects
  let cumulative = 0
  const total = defects.reduce((sum, defect) => sum + defect.quantity, 0)
  const percent = defects.map(defect => {
    cumulative += defect.quantity
    return total ? Number((cumulative * 100 / total).toFixed(1)) : 0
  })
  return {
    color: ['#ff9f43', cyan],
    textStyle: { fontFamily: font },
    tooltip: {
      ...tooltip,
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: Array<{ seriesName: string; name: string; value: number }>) => {
        const [qty, running] = params
        return `${qty?.name || ''}<br/>不良数量：${qty?.value ?? 0}<br/>累计占比：${running?.value ?? 0}%`
      }
    },
    grid: { left: 118, right: 42, top: 14, bottom: 12 },
    xAxis: [
      { type: 'value', min: 0, minInterval: 1, axisLabel: { color: ink, fontSize: 10 }, splitLine: { lineStyle: { color: line, opacity: .55 } } },
      { type: 'value', min: 0, max: 100, show: false }
    ],
    yAxis: {
      type: 'category', inverse: true, data: defects.map(defect => defect.name),
      axisTick: { show: false }, axisLine: { show: false },
      axisLabel: { color: '#d9e2e8', fontSize: 11, width: 106, overflow: 'truncate' }
    },
    series: [
      { name: '不良数量', type: 'bar', xAxisIndex: 0, data: defects.map(defect => defect.quantity), barMaxWidth: 15, itemStyle: { borderRadius: [0, 2, 2, 0] } },
      { name: '累计占比', type: 'line', xAxisIndex: 1, data: percent, symbol: 'circle', symbolSize: 5, lineStyle: { width: 2 }, itemStyle: { color: cyan } }
    ]
  }
}

export function equipmentOption(data: DashboardScreen): EChartsCoreOption {
  const equipment = data.equipment
  return {
    tooltip: { trigger: 'item', backgroundColor: '#171e26', borderColor: '#465660', textStyle: { color: '#f1f5f9' }, formatter: '{b}: {c} 台账设备' },
    series: [{
      type: 'pie', radius: ['68%', '86%'], center: ['50%', '50%'], avoidLabelOverlap: true,
      label: { show: false }, emphasis: { scale: false },
      data: [
        { value: equipment.available, name: '台账可用', itemStyle: { color: green } },
        { value: equipment.fault, name: '故障 / 维修', itemStyle: { color: '#ff5252' } },
        { value: equipment.disabled, name: '停用', itemStyle: { color: '#64748b' } }
      ],
      emptyCircleStyle: { color: line }, itemStyle: { borderColor: '#111820', borderWidth: 3 }
    }]
  }
}
