<template>
  <div id="basic-layout" style="position: relative; min-height: 100vh">
    <ScrollBackdrop />
    <a-layout style="min-height: 100vh">
      <a-layout>
        <a-layout-header class="header frosted-panel">
          <div class="scroll-progress" :style="{ transform: `scaleX(${progress})` }" aria-hidden="true" />
          <GlobalHeader />
        </a-layout-header>
        <a-layout-content class="content">
          <router-view />
        </a-layout-content>
        <a-layout-footer class="footer">拾芳 · 画境</a-layout-footer>
      </a-layout>
    </a-layout>
  </div>
</template>

<script setup lang="ts">
// 登录态由全局路由守卫统一恢复,这里只负责布局
import GlobalHeader from '../components/GlobalHeader.vue'
import { useScrollProgress } from '@/composables/motion'
import ScrollBackdrop from '@/components/ExploreBackdrop.vue'

const progress = useScrollProgress()
</script>

<style scoped>
/* 滚动进度:贴着页头底缘的一道石青墨线,静默反馈位置 */
.scroll-progress {
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  background: var(--azure);
  transform-origin: left center;
  pointer-events: none;
  opacity: 0.72;
}
.header {
  padding-inline: 20px;
  background: var(--panel-bg);
  -webkit-backdrop-filter: blur(12px);
  backdrop-filter: blur(12px);
  border: none;
  color: unset;
  height: 56px;
  line-height: 56px;
  position: sticky;
  top: 0;
  z-index: 100;
  box-shadow: inset 0 -1px 0 var(--panel-border);
  border-radius: 0;
}

/* 顶栏不加左侧石青竖线:画卷感留给检索条和卡片 */
.header::before {
  display: none;
}

.content {
  padding: 32px 24px 72px;
}

.footer {
  background: rgba(247, 246, 241, 0.92);
  border-top: 1px solid var(--line);
  color: var(--mist);
  text-align: center;
  padding: 12px 0;
  font-size: 12px;
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
}
</style>
