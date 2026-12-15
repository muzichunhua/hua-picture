<template>
  <div id="basic-layout">
    <a-layout style="min-height: 100vh">
      <a-layout>
        <a-layout-header class="header">
          <GlobalHeader />
        </a-layout-header>
        <a-layout-content class="content">
          <router-view />
        </a-layout-content>
        <a-layout-footer class="footer">李华</a-layout-footer>
      </a-layout>
    </a-layout>
  </div>
</template>

<script setup lang="ts">
// 登录态由全局路由守卫统一恢复,这里只负责布局
import GlobalHeader from '../components/GlobalHeader.vue'
</script>

<style scoped>
.header {
  padding-inline: 20px;
  background: rgba(247, 246, 241, 0.82);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
  backdrop-filter: saturate(180%) blur(20px);
  color: unset;
  height: 56px;
  line-height: 56px;
  position: sticky;
  top: 0;
  z-index: 100;
  box-shadow: inset 0 -1px 0 var(--line);
}

.content {
  padding: 32px 24px;
  margin-bottom: 48px;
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
