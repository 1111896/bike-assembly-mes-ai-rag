<template>
  <AiWorkbench>
    <template #tools><AiServiceTools /></template>
  </AiWorkbench>
</template>

<script setup lang="ts">
import { defineAsyncComponent } from 'vue'
import AiWorkbench from './AiWorkbench.vue'
const AiServiceTools = defineAsyncComponent(() => import('./AiServiceTools.vue'))
</script>
