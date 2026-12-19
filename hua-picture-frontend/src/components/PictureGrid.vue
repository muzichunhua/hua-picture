<template>
  <!-- 统一尺寸的画作网格:卡片等高,列数随宽度自适应 -->
  <div class="picture-grid" :style="{ '--pic-min': minWidth }">
    <slot />
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    /** 单列最小宽度,决定列数;默认 4 列(1120 容器下) */
    minWidth?: string
  }>(),
  { minWidth: '220px' },
)
</script>

<style scoped>
.picture-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(var(--pic-min, 220px), 1fr));
  gap: 28px 20px;
  align-items: start;
}

@media (max-width: 640px) {
  .picture-grid {
    grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
    gap: 18px 10px;
  }
}
</style>
