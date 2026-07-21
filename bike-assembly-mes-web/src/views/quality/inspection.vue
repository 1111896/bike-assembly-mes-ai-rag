<template>
  <PageContainer title="质检单">
    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input v-model="searchForm.inspectionNo" placeholder="质检单号" clearable />
      <el-input v-model="searchForm.itemName" placeholder="物料名称" clearable />
      <el-input v-model="searchForm.inspector" placeholder="检验员" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="inspectionId" label="ID" width="80" />
      <el-table-column prop="inspectionNo" label="质检单号" width="180" />
      <el-table-column prop="workOrderId" label="关联工单ID" width="120" />
      <el-table-column prop="processId" label="工序ID" width="100" />
      <el-table-column prop="result" label="检验结果" width="100">
        <template #default="{ row }">
          <el-tag :type="resultTagType(row.result)" size="small">
            {{ resultLabel(row.result) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="inspector" label="检验员" width="120" />
      <el-table-column prop="inspectionTime" label="检验时间" width="180" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
    </el-table>

    <!-- V2.3 分页 -->
    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[15, 30, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="fetchList"
        @size-change="fetchList"
      />
    </div>

  </PageContainer>
</template>

<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import PageContainer from '@/components/PageContainer.vue'
import { getQmsInspectionList } from '@/api/qmsInspection'
import type { QmsInspection } from '@/types/api'

const tableData = ref<QmsInspection[]>([])
const loading = ref(false)
const total = ref(0)

const query = reactive({
  page: 1,
  size: 15
})

const searchForm = reactive({
  inspectionNo: '',
  itemName: '',
  inspector: ''
})

function resultTagType(result: string): 'success' | 'danger' | 'warning' | 'info' {
  if (result === 'P') return 'success'
  if (result === 'F') return 'danger'
  return 'info'
}

function resultLabel(result: string): string {
  if (result === 'P') return '合格'
  if (result === 'F') return '不合格'
  return result || '未检验'
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getQmsInspectionList({ page: query.page, size: query.size, ...searchForm })
    tableData.value = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.inspectionNo = ''
  searchForm.itemName = ''
  searchForm.inspector = ''
  query.page = 1
  fetchList()
}

function handleSearch() {
  query.page = 1
  fetchList()
}
</script>
