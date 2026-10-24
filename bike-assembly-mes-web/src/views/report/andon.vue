<template>
  <PageContainer title="安灯告警报表">
    <div class="search-bar">
      <el-date-picker v-model="form.startTime" type="datetime" placeholder="开始时间" value-format="YYYY-MM-DD HH:mm:ss" />
      <el-date-picker v-model="form.endTime" type="datetime" placeholder="结束时间" value-format="YYYY-MM-DD HH:mm:ss" />
      <el-input v-model="form.alertType" placeholder="告警类型" clearable style="width:110px" />
      <el-input v-model="form.level" placeholder="告警等级" clearable style="width:100px" />
      <el-input v-model="form.status" placeholder="状态" clearable style="width:90px" />
      <el-button type="primary" @click="fetchData">查询</el-button>
      <el-button @click="reset">重置</el-button>
      <el-button type="success" :loading="exporting" @click="doExport">导出 Excel</el-button>
    </div>
    <el-table :data="tableData" v-loading="loading" border stripe empty-text="暂无数据">
      <el-table-column prop="alertId" label="ID" width="70" />
      <el-table-column prop="alertNo" label="告警编号" min-width="140" />
      <el-table-column prop="alertType" label="告警类型" width="110" />
      <el-table-column prop="alertLevel" label="告警等级" width="90" />
      <el-table-column prop="unitName" label="生产单元" width="120" />
      <el-table-column prop="equipmentId" label="设备ID" width="80" />
      <el-table-column prop="status" label="状态" width="70" />
      <el-table-column prop="createTime" label="告警时间" width="160" />
      <el-table-column prop="handleTime" label="处理时间" width="160" />
    </el-table>
    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[15, 30, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="fetchData"
        @size-change="fetchData"
      />
    </div>
  </PageContainer>
</template>

<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import PageContainer from '@/components/PageContainer.vue'
import { getAndonReport, exportAndonReport, type AndonReportRow } from '@/api/report'

const tableData = ref<AndonReportRow[]>([])
const loading = ref(false)
const exporting = ref(false)
const total = ref(0)
const query = reactive({ page: 1, size: 20 })
const form = reactive<Record<string, unknown>>({ startTime: '', endTime: '', alertType: '', level: '', status: '' })

onMounted(() => fetchData())

async function fetchData() {
  loading.value = true
  try {
    const params = { ...form } as Record<string, unknown>
    Object.keys(params).forEach(k => { if (!params[k]) delete params[k] })
    params.page = query.page
    params.size = query.size
    const res = await getAndonReport(params)
    tableData.value = res.records ?? []
    total.value = res.total ?? 0
  } catch { /* handled */ }
  finally { loading.value = false }
}

function reset() { form.startTime = ''; form.endTime = ''; form.alertType = ''; form.level = ''; form.status = ''; query.page = 1; fetchData() }

async function doExport() {
  exporting.value = true
  try {
    const params = { ...form } as Record<string, unknown>
    Object.keys(params).forEach(k => { if (!params[k]) delete params[k] })
    const res = await exportAndonReport(params)
    downloadBlob(res.data as Blob, '安灯告警报表.xlsx')
    ElMessage.success('导出成功')
  } catch { /* handled */ }
  finally { exporting.value = false }
}

function downloadBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url; a.download = fileName; a.click()
  URL.revokeObjectURL(url)
}
</script>
