<template>
  <el-button size="small" :disabled="loading" @click="open">LLM API 配置</el-button>

  <el-dialog
    v-model="visible"
    title="LLM API 配置"
    width="min(520px, calc(100vw - 32px))"
    :close-on-click-modal="!testing"
    :close-on-press-escape="!testing"
    :show-close="!testing"
  >
    <el-skeleton v-if="loading" :rows="4" animated />
    <template v-else-if="settings">
      <el-alert
        :type="settings.configured ? 'success' : 'warning'"
        :title="settings.configured ? 'LLM API 已配置' : 'LLM API 尚未配置完整'"
        :closable="false"
        show-icon
      />
      <el-form class="settings-form" label-position="top">
        <el-form-item label="API 地址">
          <el-input v-model="form.baseUrl" placeholder="https://api.example.com/v1" autocomplete="url" />
        </el-form-item>
        <el-form-item label="模型名称">
          <el-input v-model="form.model" placeholder="例如 deepseek-chat" autocomplete="off" />
        </el-form-item>
        <el-form-item label="API 密钥">
          <el-input
            v-model="form.apiKey"
            type="password"
            show-password
            autocomplete="new-password"
            :placeholder="settings.hasApiKey ? '留空以保留当前密钥' : '请输入 API 密钥'"
          />
        </el-form-item>
      </el-form>
      <p class="deployment-note">
        密钥加密后保存在服务端，不会回显到页面。LLM API 启用状态由部署配置控制；私有知识不会发送到云端。
      </p>
    </template>
    <template #footer>
      <el-button :disabled="testing || saving" @click="visible = false">关闭</el-button>
      <el-button :loading="testing" :disabled="saving || !settings?.configured" @click="testConnection">
        保存并测试
      </el-button>
      <el-button type="primary" :loading="saving" :disabled="testing" @click="saveSettings">
        保存配置
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAiLlmSettings, saveAiLlmSettings, testAiLlm, type AiLlmSettings } from '@/api/ai'

const emit = defineEmits<{ (event: 'saved'): void }>()

const visible = ref(false)
const loading = ref(false)
const testing = ref(false)
const saving = ref(false)
const settings = ref<AiLlmSettings>()
const form = ref({ baseUrl: '', model: '', apiKey: '' })

async function open() {
  visible.value = true
  loading.value = true
  settings.value = undefined
  try {
    settings.value = await getAiLlmSettings()
    form.value = { baseUrl: settings.value.baseUrl, model: settings.value.model, apiKey: '' }
  } catch {
    // The shared request handler displays the error.
  } finally {
    loading.value = false
  }
}

async function testConnection() {
  if (testing.value) return
  testing.value = true
  try {
    if (!await persistSettings()) return
    ElMessage.success(await testAiLlm())
  } catch {
    // The shared request handler displays the error.
  } finally {
    testing.value = false
  }
}

async function saveSettings() {
  if (saving.value) return
  saving.value = true
  try {
    if (await persistSettings()) ElMessage.success('LLM API 配置已保存')
  } finally {
    saving.value = false
  }
}

async function persistSettings() {
  if (!form.value.baseUrl.trim() || !form.value.model.trim()) {
    ElMessage.warning('请填写 API 地址和模型名称')
    return false
  }
  if (!settings.value?.hasApiKey && !form.value.apiKey.trim()) {
    ElMessage.warning('首次配置请填写 API 密钥')
    return false
  }
  settings.value = await saveAiLlmSettings({
    baseUrl: form.value.baseUrl.trim(),
    model: form.value.model.trim(),
    apiKey: form.value.apiKey.trim()
  })
  form.value.apiKey = ''
  emit('saved')
  return true
}
</script>

<style scoped>
.settings-form {
  margin-top: 16px;
}

.deployment-note {
  color: var(--el-text-color-secondary);
  line-height: 1.6;
  margin: 16px 0 0;
}
</style>
