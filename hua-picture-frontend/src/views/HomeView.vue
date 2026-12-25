<template>
  <div class="home">
    <!-- 英雄区:左文右画,山水画卷沿用 -->
    <section class="hero">
      <div class="hero-text">
        <h1 class="hero-title">
          <span class="title-line"><span>好图，值得被看见</span></span>
        </h1>
        <p class="hero-sub">
          <span class="sub-line"><span>华图是一个图片分享社区。上传你的作品，或者慢慢欣赏别人的镜头。</span></span>
        </p>
        <div class="hero-actions">
          <div
            class="magnetic-zone"
            @pointermove="magnetic.onPointerMove"
            @pointerleave="magnetic.onPointerLeave"
          >
            <a-button
              ref="magnetic.target"
              type="primary"
              size="large"
              class="hero-cta"
              @click="router.push('/explore')"
            >
              开始探索
            </a-button>
          </div>
          <a-button
            v-if="loginUserStore.loginUser"
            size="large"
            @click="router.push('/gallery')"
          >
            我的作品
          </a-button>
          <a-button v-else size="large" @click="router.push('/user/register')">
            注册账号
          </a-button>
        </div>
      </div>
      <div
        class="hero-panel"
        v-pointer-glow
        @pointermove="onPanelMove"
        @pointerleave="onPanelLeave"
      >
        <div class="hero-panel-inner" :style="parallaxStyle">
          <BrandMountains orchestrated />
        </div>
        <span class="hero-seal" aria-hidden="true">拾芳</span>
      </div>
    </section>

    <!-- 近日佳作:已过审作品瀑布流 -->
    <section class="works" v-reveal>
      <header class="section-head">
        <div>
          <h2 class="section-title">近日佳作</h2>
          <p class="section-sub">站内最新过审的作品，一幅一景。</p>
        </div>
        <RouterLink to="/explore" class="section-more">去发现更多</RouterLink>
      </header>
      <div v-if="loading" class="works-loading">
        <a-spin />
      </div>
      <PictureGrid v-else-if="pictureList.length">
        <PictureCard
          v-for="(pic, index) in pictureList"
          :key="pic.id"
          :picture="pic"
          :reveal-delay="Math.min(index, 7) * 55"
        />
      </PictureGrid>
      <div v-else class="works-empty">画卷正在装裱，稍后再来看</div>
    </section>

    <!-- 三则价值点:与登录页三卖点错开,对应真实功能 -->
    <section class="values">
      <div
        v-for="(v, index) in values"
        :key="v.title"
        class="value-card"
        v-reveal="{ delay: index * 90, distance: 18 }"
      >
        <span class="value-mark"><component :is="v.icon" /></span>
        <h3 class="value-title">{{ v.title }}</h3>
        <p class="value-desc">{{ v.desc }}</p>
      </div>
    </section>

    <!-- CTA 收尾:山水作注 -->
    <section class="cta" v-reveal>
      <p class="cta-text">山水之间，自有知音。挂上你的第一幅画，或者去发现页看尽他人的镜头。</p>
      <div class="cta-actions">
        <a-button
          v-if="loginUserStore.loginUser"
          type="primary"
          size="large"
          @click="router.push('/upload')"
        >
          上传作品
        </a-button>
        <a-button v-else type="primary" size="large" @click="router.push('/user/register')">
          注册账号
        </a-button>
      </div>
      <div class="cta-mountains">
        <BrandMountains />
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { AuditOutlined, DownloadOutlined, PictureOutlined } from '@ant-design/icons-vue'
import { listPictureVoByPageWithCacheUsingPost } from '@/api/pictureController'
import BrandMountains from '@/components/BrandMountains.vue'
import PictureCard from '@/components/PictureCard.vue'
import PictureGrid from '@/components/PictureGrid.vue'
import { useMagnetic, useReducedMotion } from '@/composables/motion'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const router = useRouter()
const loginUserStore = useLoginUserStore()
const reduced = useReducedMotion()
const magnetic = useMagnetic(0.18, 8)

const pictureList = ref<API.PictureVO[]>([])
const loading = ref(false)

/** 首屏画卷的极轻视差:远山与近山只错开数像素,保持安静 */
const parallax = ref({ x: 0, y: 0 })
const parallaxStyle = computed(() => ({
  transform: `translate3d(${parallax.value.x.toFixed(2)}px, ${parallax.value.y.toFixed(2)}px, 0) scale(1.04)`,
}))

const onPanelMove = (event: PointerEvent) => {
  if (reduced.value || event.pointerType !== 'mouse') return
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  const nx = (event.clientX - rect.left) / rect.width - 0.5
  const ny = (event.clientY - rect.top) / rect.height - 0.5
  parallax.value = { x: -nx * 14, y: -ny * 10 }
}

const onPanelLeave = () => {
  parallax.value = { x: 0, y: 0 }
}

/** 三则价值点(静态文案) */
const values = [
  {
    title: '一幅一档',
    desc: '每张作品都有名称、分类与题跋简介，落款留名。',
    icon: PictureOutlined,
  },
  {
    title: '过审上架',
    desc: '作品经管理员审核后展示，发现页只留好图。',
    icon: AuditOutlined,
  },
  {
    title: '原图下载',
    desc: '登录即可保存喜欢的作品原图。',
    icon: DownloadOutlined,
  },
]

/** 加载精选作品:走缓存接口(公开列表只返回已过审),按创建时间倒序取 8 幅 */
const loadWorks = async () => {
  loading.value = true
  try {
    const res = await listPictureVoByPageWithCacheUsingPost({
      pageNum: 1,
      pageSize: 8,
      sortField: 'createTime',
      sortOrder: 'descend',
    })
    if (res.data.code === 0 && res.data.data) {
      pictureList.value = res.data.data.records ?? []
    } else {
      message.error(res.data.message || '加载作品失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

onMounted(loadWorks)
</script>

<style scoped>
.home {
  max-width: var(--page-wide);
  margin: 0 auto;
  padding-top: 40px;
}

/* 英雄区:左文右画 */
.hero {
  display: flex;
  align-items: center;
  gap: 48px;
}

.hero-text {
  flex: 1;
  min-width: 0;
}

/* 标题按行揭幕:一道墨线向上拉开,不做逐字动画 */
.hero-title {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(40px, 6vw, 56px);
  font-weight: 600;
  letter-spacing: 0.04em;
  line-height: 1.15;
  color: var(--ink);
}

.title-line,
.sub-line {
  display: block;
  overflow: hidden;
}

.title-line > span {
  display: inline-block;
  animation: ink-reveal 0.9s var(--ease-scroll) 0.12s both;
}

.hero-sub {
  margin: 20px 0 0;
  max-width: 34em;
  font-size: 16px;
  line-height: 1.8;
  color: var(--mist);
}

.sub-line > span {
  display: inline-block;
  animation: ink-reveal 0.85s var(--ease-scroll) 0.3s both;
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 32px;
  animation: ink-reveal 0.8s var(--ease-scroll) 0.48s both;
}

/* 磁吸感应区略大于按钮,靠近即起势 */
.magnetic-zone {
  display: inline-flex;
  padding: 6px;
  margin: -6px;
}

.hero-cta {
  transition: transform 0.45s var(--ease-scroll);
}

.magnetic-zone:hover .hero-cta {
  transition: transform 0.14s ease-out;
}

/* 画卷:纯色绢底 + 细线装裱,叠加慢于光标的指针柔光 */
.hero-panel {
  position: relative;
  flex: 0 0 46%;
  height: 320px;
  border: 1px solid var(--line);
  border-radius: 16px;
  overflow: hidden;
  background: #f3f1ea;
  animation: panel-unfold 1s var(--ease-scroll) 0.05s both;
}

.hero-panel-inner {
  width: 100%;
  height: 100%;
  transition: transform 0.6s var(--ease-scroll);
}

/* 聚光灯:一层极淡的纸纤维光,响应慢于鼠标 */
.hero-panel::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: calc(var(--glow-active, 0) * 0.55);
  background: radial-gradient(
    260px circle at var(--glow-x, 50%) var(--glow-y, 50%),
    rgba(255, 255, 255, 0.72),
    rgba(46, 95, 143, 0.04) 55%,
    transparent 78%
  );
  transition: opacity 0.5s ease;
}

/* 落款小印:只在首屏画卷出现 */
.hero-seal {
  position: absolute;
  left: 22px;
  top: 20px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  font-family: var(--font-display);
  font-size: 12px;
  line-height: 1.05;
  letter-spacing: 0;
  writing-mode: vertical-rl;
  color: var(--seal);
  border: 1px solid rgba(166, 59, 47, 0.55);
  border-radius: 3px;
  opacity: 0;
  animation: seal-appear 0.6s var(--ease-seal) 0.75s both;
}

/* 分节:统一上间距 */
.works {
  margin-top: 80px;
}

.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.section-title {
  margin: 0;
  font-family: var(--font-display);
  font-size: 22px;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.section-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--mist);
}

.section-more {
  flex-shrink: 0;
  font-size: 14px;
  color: var(--ink);
  text-decoration: none;
  transition: color 0.25s ease;
}

.section-more:hover {
  color: var(--azure);
}

.works-loading {
  display: flex;
  justify-content: center;
  padding: 48px 0;
}

.works-empty {
  padding: 48px 0;
  text-align: center;
  color: var(--mist);
}

/* 三则价值点:细线纸卡 */
.values {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-top: 80px;
}

.value-card {
  padding: 28px 24px;
  background: var(--panel-bg);
  -webkit-backdrop-filter: blur(12px);
  backdrop-filter: blur(12px);
  border: 1px solid var(--panel-border);
  border-radius: 8px;
}

.value-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border: 1px solid var(--line);
  border-radius: 50%;
  font-size: 19px;
  color: var(--azure);
}

.value-title {
  margin: 18px 0 0;
  font-family: var(--font-display);
  font-size: 17px;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.value-desc {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: var(--mist);
}

/* CTA 收尾:山水作注 */
.cta {
  margin-top: 88px;
  padding: 32px 24px;
  background: var(--panel-bg);
  -webkit-backdrop-filter: blur(12px);
  backdrop-filter: blur(12px);
  border: 1px solid var(--panel-border);
  border-radius: 10px;
  text-align: center;
}

.cta-text {
  margin: 0 auto;
  max-width: 30em;
  font-family: var(--font-display);
  font-size: 20px;
  letter-spacing: 0.04em;
  line-height: 1.9;
  color: var(--ink);
}

.cta-actions {
  display: flex;
  justify-content: center;
  gap: 12px;
  margin-top: 28px;
}

.cta-mountains {
  height: 160px;
  margin-top: 40px;
  opacity: 0.12;
  pointer-events: none;
}

@keyframes ink-reveal {
  from {
    opacity: 0;
    transform: translateY(110%);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes panel-unfold {
  from {
    opacity: 0;
    transform: scale(0.97) translateY(10px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes seal-appear {
  from {
    opacity: 0;
    transform: scale(1.25) rotate(-6deg);
  }
  to {
    opacity: 0.9;
    transform: none;
  }
}

/* 窄屏:画卷移到文字下方,价值点纵向排 */
@media (max-width: 900px) {
  .hero {
    flex-direction: column;
    align-items: stretch;
    gap: 28px;
  }

  .hero-panel {
    flex: none;
    height: 220px;
  }
}

@media (max-width: 720px) {
  .values {
    grid-template-columns: 1fr;
  }

  .cta-text {
    font-size: 17px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .title-line > span,
  .sub-line > span,
  .hero-actions,
  .hero-panel,
  .hero-seal {
    animation: none;
  }

  .hero-panel::after {
    display: none;
  }
}
</style>
