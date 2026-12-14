<template>
  <PageContainer title="厂区与地图配置">
    <template #header>
      <el-button type="primary" @click="openCreate">新增厂区</el-button>
      <el-button :loading="loading" @click="reload">刷新</el-button>
    </template>

    <el-alert type="info" :closable="false" show-icon title="请录入真实厂区位置。经纬度采用 GCJ-02；不确定的位置留空。车间布局坐标使用 0–100 示意比例。" />
    <el-table :data="factories" border stripe v-loading="loading" empty-text="尚未配置厂区">
      <el-table-column prop="factoryCode" label="编码" width="150" />
      <el-table-column prop="factoryName" label="厂区名称" min-width="180" />
      <el-table-column label="GCJ-02 坐标" min-width="210">
        <template #default="{ row }">{{ row.latitude ?? '待配置' }}, {{ row.longitude ?? '待配置' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="row.status === '0' ? 'success' : 'info'">{{ row.status === '0' ? '启用' : '停用' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该厂区？已绑定生产单元时无法删除。" @confirm="removeFactory(row.factoryId)"><template #reference><el-button link type="danger">删除</el-button></template></el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

    <el-divider content-position="left">车间、产线与工位归属</el-divider>
    <el-table :data="units" border stripe v-loading="unitLoading" empty-text="暂无工作单元">
      <el-table-column prop="unitCode" label="编码" width="140" />
      <el-table-column prop="unitName" label="生产单元" min-width="170" />
      <el-table-column label="类型" width="90"><template #default="{ row }">{{ unitLabel(row.unitType) }}</template></el-table-column>
      <el-table-column label="所属厂区" min-width="200">
        <template #default="{ row }"><el-select :model-value="row.factoryId ?? ''" clearable placeholder="待分配" @change="(value: number | '') => updateUnit(row, value)"><el-option v-for="factory in factories" :key="factory.factoryId" :label="factory.factoryName" :value="factory.factoryId" /></el-select></template>
      </el-table-column>
      <el-table-column label="布局 X / Y" width="190"><template #default="{ row }"><div class="layout-fields"><el-input-number v-model="row.layoutX" :min="0" :max="100" :controls="false" placeholder="X" /><el-input-number v-model="row.layoutY" :min="0" :max="100" :controls="false" placeholder="Y" /><el-button link type="primary" @click="saveUnit(row)">保存</el-button></div></template></el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑厂区' : '新增厂区'" width="520px">
      <el-form :model="form" label-width="115px">
        <el-form-item label="厂区编码"><el-input v-model="form.factoryCode" maxlength="64" /></el-form-item>
        <el-form-item label="厂区名称"><el-input v-model="form.factoryName" maxlength="128" /></el-form-item>
        <el-form-item label="纬度（GCJ-02）"><el-input v-model="form.latitude" placeholder="留空表示待配置" /></el-form-item>
        <el-form-item label="经度（GCJ-02）"><el-input v-model="form.longitude" placeholder="留空表示待配置" /></el-form-item>
        <el-form-item label="状态"><el-radio-group v-model="form.status"><el-radio value="0">启用</el-radio><el-radio value="1">停用</el-radio></el-radio-group></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="saveFactory">保存</el-button></template>
    </el-dialog>
  </PageContainer>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageContainer from '@/components/PageContainer.vue'
import type { BaseWorkUnit } from '@/types/api'
import { assignFactoryUnit, createFactory, deleteFactory, listFactories, listFactoryUnits, updateFactory, type MesFactory } from '@/api/factory'

const factories = ref<MesFactory[]>([])
const units = ref<BaseWorkUnit[]>([])
const loading = ref(false)
const unitLoading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editing = ref<number>()
const form = reactive({ factoryCode: '', factoryName: '', latitude: '', longitude: '', status: '0' })
const labels: Record<string, string> = { W: '车间', L: '产线', S: '工位' }
const unitLabel = (type: string) => labels[type] ?? type

onMounted(reload)

async function reload() {
  loading.value = true; unitLoading.value = true
  try { factories.value = await listFactories(); units.value = await listFactoryUnits() }
  finally { loading.value = false; unitLoading.value = false }
}
function resetForm() { form.factoryCode = ''; form.factoryName = ''; form.latitude = ''; form.longitude = ''; form.status = '0' }
function openCreate() { editing.value = undefined; resetForm(); dialogVisible.value = true }
function openEdit(factory: MesFactory) {
  editing.value = factory.factoryId
  form.factoryCode = factory.factoryCode; form.factoryName = factory.factoryName
  form.latitude = factory.latitude == null ? '' : String(factory.latitude)
  form.longitude = factory.longitude == null ? '' : String(factory.longitude)
  form.status = factory.status; dialogVisible.value = true
}
function payload() {
  return { factoryCode: form.factoryCode.trim(), factoryName: form.factoryName.trim(),
    latitude: form.latitude.trim() ? Number(form.latitude) : null,
    longitude: form.longitude.trim() ? Number(form.longitude) : null, status: form.status }
}
async function saveFactory() {
  if (!form.factoryCode.trim() || !form.factoryName.trim()) return ElMessage.warning('请填写厂区编码和名称')
  if ((form.latitude.trim() === '') !== (form.longitude.trim() === '')) return ElMessage.warning('经纬度须同时填写或同时留空')
  if (form.latitude && (!Number.isFinite(Number(form.latitude)) || Math.abs(Number(form.latitude)) > 90)) return ElMessage.warning('纬度范围为 -90 到 90')
  if (form.longitude && (!Number.isFinite(Number(form.longitude)) || Math.abs(Number(form.longitude)) > 180)) return ElMessage.warning('经度范围为 -180 到 180')
  saving.value = true
  try { editing.value ? await updateFactory(editing.value, payload()) : await createFactory(payload()); dialogVisible.value = false; await reload(); ElMessage.success('厂区已保存') }
  finally { saving.value = false }
}
async function removeFactory(id: number) { await deleteFactory(id); await reload(); ElMessage.success('厂区已删除') }
async function updateUnit(unit: BaseWorkUnit, factoryId: number | '' | null) {
  unit.factoryId = factoryId === '' ? null : factoryId
  await saveUnit(unit)
}
async function saveUnit(unit: BaseWorkUnit) {
  await assignFactoryUnit(unit.unitId!, { factoryId: unit.factoryId ?? null, layoutX: unit.layoutX ?? null, layoutY: unit.layoutY ?? null })
  ElMessage.success('生产单元归属与坐标已保存')
  await reload()
}
</script>

<style scoped>
.layout-fields { display: flex; align-items: center; gap: 6px; }
.layout-fields :deep(.el-input-number) { width: 62px; }
</style>
