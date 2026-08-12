<template>
  <PageContainer title="生产工单报表">
    <div class="search-bar">
      <el-date-picker v-model="form.startTime" type="datetime" placeholder="开始时间" value-format="YYYY-MM-DD HH:mm:ss" />
      <el-date-picker v-model="form.endTime" type="datetime" placeholder="结束时间" value-format="YYYY-MM-DD HH:mm:ss" />
      <el-input v-model="form.status" placeholder="状态" clearable style="width:100px" />
      <el-input v-model="form.itemId" placeholder="物料ID" clearable style="width:120px" />
      <el-button type="primary" @click="fetchData">查询</el-button>
      <el-button @click="reset">重置</el-button>
      <el-button type="success" :loading="exporting" @click="doExport">导出 Excel</el-button>
    </div>
    <el-table :data="tableData" v-loading="loading" border stripe empty-text="暂无数据">
      <el-table-column prop="workOrderId" label="工单ID" width="80" />
      <el-table-column prop="workOrderNo" label="工单编号" min-width="150" />
      <el-table-column prop="orderNo" label="订单号" min-width="130" />
      <el-table-column prop="itemCode" label="物料编码" width="110" />
      <el-table-column prop="itemName" label="物料名称" min-width="120" />
      <el-table-column prop="planQty" label="计划数量" width="90" />
      <el-table-column prop="unit" label="单位" width="70" />
      <el-table-column prop="status" label="状态" width="70" />
      <el-table-column prop="planStartTime" label="计划开始" width="160" />
      <el-table-column prop="planEndTime" label="计划结束" width="160" />
      <el-table-column prop="createTime" label="创建时间" width="160" />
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
import { getWorkOrderReport, exportWorkOrderReport, type WorkOrderReportRow } from '@/api/report'

const tableData = ref<WorkOrderReportRow[]>([])
const loading = ref(false)
const exporting = ref(false)
const total = ref(0)
const query = reactive({ page: 1, size: 20 })

const form = reactive<Record<string, unknown>>({ startTime: '', endTime: '', status: '', itemId: '' })

onMounted(() => fetchData())

async function fetchData() {
  loading.value = true
  try {
    const params = { ...form } as Record<string, unknown>
    Object.keys(params).forEach(k => { if (!params[k]) delete params[k] })
    params.page = query.page
    params.size = query.size
    const res = await getWorkOrderReport(params)
    tableData.value = res.records ?? []
    total.value = res.total ?? 0
  } catch { /* handled in request */ }
  finally { loading.value = false }
}

function reset() {
  form.startTime = ''; form.endTime = ''; form.status = ''; form.itemId = ''
  query.page = 1
  fetchData()
}

async function doExport() {
  exporting.value = true
  try {
    const params = { ...form } as Record<string, unknown>
    Object.keys(params).forEach(k => { if (!params[k]) delete params[k] })
    const res = await exportWorkOrderReport(params)
    downloadBlob(res.data as Blob, '生产工单报表.xlsx')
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
