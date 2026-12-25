<template>
  <div id="user-layout">
    <!-- 一张卡片:品牌故事与表单同处一面,不再分栏割裂 -->
    <a-card class="auth-card frosted-panel" :bordered="false" v-pointer-glow>
      <div class="card-head">
        <RouterLink to="/" class="brand">
          <img class="brand-logo" src="@/assets/logo.jpg" alt="logo" />
          <span class="brand-name">华图</span>
        </RouterLink>
      </div>
      <div class="card-body">
        <!-- 品牌主张 -->
        <section class="story">
          <h1 class="story-title">好图,值得被看见</h1>
          <p class="story-sub">记录、分享,让每一张作品被更多人欣赏。</p>
          <ul class="story-points">
            <li>
              <span class="point-icon"><CloudUploadOutlined /></span>
              <div>
                <div class="point-title">分享作品</div>
                <div class="point-desc">把你的照片展示给更多人</div>
              </div>
            </li>
            <li>
              <span class="point-icon"><CompassOutlined /></span>
              <div>
                <div class="point-title">发现好图</div>
                <div class="point-desc">浏览大家的镜头与视角</div>
              </div>
            </li>
            <li>
              <span class="point-icon"><TeamOutlined /></span>
              <div>
                <div class="point-title">结识同好</div>
                <div class="point-desc">因为一张图,认识一个人</div>
              </div>
            </li>
          </ul>
        </section>
        <!-- 登录 / 注册表单 -->
        <section class="form-area">
          <router-view />
        </section>
      </div>
    </a-card>
    <div class="footer">拾芳 · 画境</div>
    <!-- 底部远山,横贯整页 -->
    <div class="watermark" aria-hidden="true">
      <BrandMountains />
    </div>
  </div>
</template>

<script setup lang="ts">
import { RouterLink } from 'vue-router'
import { CloudUploadOutlined, CompassOutlined, TeamOutlined } from '@ant-design/icons-vue'
import BrandMountains from '@/components/BrandMountains.vue'
</script>

<style scoped>
#user-layout {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background: var(--silk);
  padding: 32px 16px;
}

.auth-card {
  position: relative;
  z-index: 1;
  width: 880px;
  max-width: 100%;
  border-radius: 16px;
  border: 1px solid var(--line);
  background: var(--panel-bg);
  box-shadow: none;
  overflow: hidden;
  animation: cardIn 0.6s cubic-bezier(0.22, 0.61, 0.36, 1) both;
}

/* 登录卡片:极淡的绢面聚光,只跟精细指针 */
.auth-card::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: calc(var(--glow-active, 0) * 0.5);
  background: radial-gradient(
    320px circle at var(--glow-x, 50%) var(--glow-y, 50%),
    rgba(46, 95, 143, 0.045),
    transparent 70%
  );
  transition: opacity 0.5s ease;
}

@keyframes cardIn {
  from {
    opacity: 0;
    transform: translateY(16px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.card-head {
  padding: 28px 40px 0;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  text-decoration: none;
}

.brand-logo {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  object-fit: cover;
  box-shadow: 0 2px 8px rgba(34, 48, 58, 0.12);
}

.brand-name {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--ink);
}

/* 同一张白纸上,故事与表单只用留白分隔 */
.card-body {
  display: flex;
  gap: 64px;
  padding: 36px 40px 40px;
}

.story {
  flex: 0 0 40%;
  max-width: 320px;
}

.story-title {
  margin: 0;
  font-family: var(--font-display);
  font-size: 34px;
  font-weight: 600;
  letter-spacing: 0.04em;
  line-height: 1.3;
  color: var(--ink);
}

.story-sub {
  margin: 12px 0 0;
  line-height: 1.7;
  color: var(--mist);
}

.story-points {
  list-style: none;
  margin: 32px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.story-points li {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.point-icon {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: var(--silk);
  color: var(--azure);
  font-size: 15px;
}

.point-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.point-desc {
  margin-top: 2px;
  font-size: 12px;
  color: var(--mist);
}

.form-area {
  flex: 1 1 auto;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 登录 / 注册页根节点:限定表单宽度 */
.form-area :deep(> *) {
  width: 100%;
  max-width: 380px;
}

/* 表单字段:标签 + 间距 */
.form-area :deep(.ant-form-item) {
  margin-bottom: 20px;
}

.form-area :deep(.ant-form-item-label > label) {
  color: var(--ink);
  font-weight: 500;
}

.footer {
  position: relative;
  z-index: 1;
  margin-top: 24px;
  color: var(--mist);
  font-size: 12px;
}

.watermark {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 220px;
  opacity: 0.16;
  pointer-events: none;
}

/* 窄屏:故事与表单上下排布,故事区居中收窄 */
@media (max-width: 900px) {
  .card-body {
    flex-direction: column;
    gap: 28px;
  }

  .story {
    flex: none;
    max-width: none;
    text-align: center;
  }

  .story-points {
    flex-direction: row;
    justify-content: center;
    flex-wrap: wrap;
    gap: 12px 28px;
    margin-top: 24px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .auth-card {
    animation: none;
  }

  .auth-card::after {
    display: none;
  }
}
</style>
