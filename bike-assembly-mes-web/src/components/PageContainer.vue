<template>
  <section class="page-container">
    <header v-if="$slots.header || title" class="page-header">
      <div class="page-heading">
        <h1>{{ title }}</h1>
        <p v-if="description">{{ description }}</p>
      </div>
      <div v-if="$slots.header" class="page-header-actions">
        <slot name="header" />
      </div>
    </header>
    <slot name="search" />
    <slot />
  </section>
</template>

<script setup lang="ts">
defineProps<{
  title?: string
  description?: string
}>()
</script>
