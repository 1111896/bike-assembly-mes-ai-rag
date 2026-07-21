<template>
  <div class="page-container">
    <div class="page-header" v-if="$slots.header || title">
      <h2>{{ title }}</h2>
      <slot name="header" />
    </div>
    <slot name="search" />
    <slot />
  </div>
</template>

<script setup lang="ts">
defineProps<{
  title?: string
}>()
</script>
