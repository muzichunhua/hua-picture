<template>
  <div class="home">
    <!-- 英雄区:左文右画,山水画卷沿用 -->
    <section class="hero">
      <div class="hero-text">
        <h1 class="hero-title">好图,值得被看见</h1>
        <p class="hero-sub">华图是一个图片分享社区。上传你的作品,或者慢慢欣赏别人的镜头。</p>
        <div class="hero-actions">
          <a-button type="primary" size="large" @click="router.push('/explore')">
            开始探索
          </a-button>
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
      <div class="hero-panel">
        <BrandMountains />
      </div>
    </section>

    <!-- 近日佳作:已过审作品瀑布流 -->
    <section class="works">
      <header class="section-head">
        <div>
          <h2 class="section-title">近日佳作</h2>
          <p class="section-sub">站内最新过审的作品,一幅一景。</p>
        </div>
        <RouterLink to="/explore" class="section-more">去发现更多</RouterLink>
      </header>
      <div v-if="loading" class="works-loading">
        <a-spin />
      </div>
      <div v-else-if="pictureList.length" class="works-grid">
        <PictureCard v-for="pic in pictureList" :key="pic.id" :picture="pic" />
      </div>
      <div v-else class="works-empty">画卷正在装裱,稍后再来看</div>
    </section>

    <!-- 三则价值点:与登录页三卖点错开,对应真实功能 -->
    <section class="values">
      <div v-for="v in values" :key="v.title" class="value-card">
        <span class="value-mark"><component :is="v.icon" /></span>
        <h3 class="value-title">{{ v.title }}</h3>
        <p class="value-desc">{{ v.desc }}</p>
      </div>
    </section>

    <!-- CTA 收尾:山水作注 -->
    <section class="cta">
      <p class="cta-text">山水之间,自有知音。挂上你的第一幅画,或者去发现页看尽他人的镜头。</p>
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
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { AuditOutlined, DownloadOutlined, PictureOutlined } from '@ant-design/icons-vue'
import { listPictureVoByPageWithCacheUsingPost } from '@/api/pictureController'
import BrandMountains from '@/components/BrandMountains.vue'
import PictureCard from '@/components/PictureCard.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const router = useRouter()
const loginUserStore = useLoginUserStore()

const pictureList = ref<API.PictureVO[]>([])
const loading = ref(false)

/** 三则价值点(静态文案) */
const values = [
  {
    title: '一幅一档',
    desc: '每张作品都有名称、分类与题跋简介,落款留名。',
    icon: PictureOutlined,
  },
  {
    title: '过审上架',
    desc: '作品经管理员审核后展示,发现页只留好图。',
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
  max-width: 1120px;
  margin: 0 auto;
  padding-top: 40px;
  /* 整页只保留一个入场动画 */
  animation: home-in 0.6s ease both;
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

.hero-title {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(40px, 6vw, 56px);
  font-weight: 600;
  letter-spacing: 0.04em;
  line-height: 1.15;
  color: var(--ink);
}

.hero-sub {
  margin: 20px 0 0;
  max-width: 34em;
  font-size: 16px;
  line-height: 1.8;
  color: var(--mist);
}

.hero-actions {
  display: flex;
  gap: 12px;
  margin-top: 32px;
}

/* 画卷:纯色绢底 + 细线装裱 */
.hero-panel {
  flex: 0 0 46%;
  height: 320px;
  border: 1px solid var(--line);
  border-radius: 16px;
  overflow: hidden;
  background: #f3f1ea;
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

/* 瀑布流:与发现页同款 */
.works-grid {
  columns: 240px 4;
  column-gap: 16px;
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
  background: var(--paper);
  border: 1px solid var(--line);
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
  opacity: 0.18;
  pointer-events: none;
}

@keyframes home-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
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
  .home {
    animation: none;
  }
}
</style>
