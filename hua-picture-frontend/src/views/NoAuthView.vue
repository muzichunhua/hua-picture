<template>
  <div class="no-auth-page">
    <div class="no-auth-mark">
      <LockOutlined />
    </div>
    <h1 class="no-auth-title">你没有权限</h1>
    <p class="no-auth-sub">当前账号无法访问该页面,如需权限请联系管理员</p>
    <a-button type="primary" shape="round" @click="router.push('/')">返回首页</a-button>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { LockOutlined } from '@ant-design/icons-vue'

const router = useRouter()
</script>

<style scoped>
.no-auth-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 96px 24px;
  text-align: center;
  animation: no-auth-in 0.5s ease both;
}

/* 印章:印泥红只属于印章与危险动作,无权限提示正合适 */
.no-auth-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border: 1px solid var(--seal);
  border-radius: 50%;
  color: var(--seal);
  font-size: 24px;
  background: rgba(166, 59, 47, 0.06);
}

.no-auth-title {
  margin: 20px 0 0;
  font-family: var(--font-display);
  font-size: 28px;
  letter-spacing: 0.06em;
  color: var(--ink);
}

.no-auth-sub {
  margin: 10px 0 28px;
  color: var(--mist);
}

@keyframes no-auth-in {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
