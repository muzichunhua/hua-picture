<template>
  <div class="gallery">
    <header class="page-header">
      <div class="page-header-text">
        <h1>作品</h1>
        <p>你上传的作品,都会挂在这里</p>
      </div>
      <a-space>
        <a-button @click="router.push('/recycle')">
          <template #icon><DeleteOutlined /></template>
          回收站
        </a-button>
        <a-button type="primary" @click="router.push('/upload')">
          <template #icon><CloudUploadOutlined /></template>
          上传作品
        </a-button>
      </a-space>
    </header>

    <div v-if="loading" class="gallery-loading">
      <a-spin size="large" />
    </div>
    <div v-else-if="dataList.length" class="pic-grid">
      <PictureCard v-for="pic in dataList" :key="pic.id" :picture="pic" />
    </div>
    <div v-else class="empty">
      <div class="empty-mark"><FileImageOutlined /></div>
      <h2 class="empty-title">还没有作品</h2>
      <p class="empty-desc">点击「上传作品」,挂上你的第一幅画。审核通过后,它就会出现在发现页。</p>
      <a-button type="primary" @click="router.push('/upload')">上传作品</a-button>
    </div>

    <div v-if="total > (searchParams.pageSize ?? 12)" class="gallery-pagination">
      <a-pagination
        :current="searchParams.pageNum ?? 1"
        :page-size="searchParams.pageSize ?? 12"
        :total="total"
        :show-total="(t: number) => `共 ${t} 幅`"
        @change="onPageChange"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { CloudUploadOutlined, DeleteOutlined, FileImageOutlined } from '@ant-design/icons-vue'
import { listPictureVoByPageUsingPost } from '@/api/pictureController'
import PictureCard from '@/components/PictureCard.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const router = useRouter()
const loginUserStore = useLoginUserStore()

const dataList = ref<API.PictureVO[]>([])
const total = ref(0)
const loading = ref(false)

const searchParams = reactive<API.PictureQueryRequest>({
  pageNum: 1,
  pageSize: 12,
  sortField: 'createTime',
  sortOrder: 'descend',
})

/** 加载当前登录用户的作品(路由守卫已保证登录态就绪) */
const loadData = async () => {
  const user = loginUserStore.loginUser
  if (!user?.id) {
    return
  }
  loading.value = true
  try {
    const res = await listPictureVoByPageUsingPost({ ...searchParams, userId: user.id })
    if (res.data.code === 0 && res.data.data) {
      dataList.value = res.data.data.records ?? []
      total.value = res.data.data.total ?? 0
    } else {
      message.error(res.data.message || '加载作品失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

const onPageChange = (page: number) => {
  searchParams.pageNum = page
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.gallery {
  max-width: 1120px;
  margin: 0 auto;
  /* 整页只保留一个入场动画 */
  animation: gallery-in 0.5s ease both;
}

.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 24px;
}

.page-header h1 {
  margin: 0;
  font-family: var(--font-display);
  font-size: 28px;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.page-header p {
  margin: 8px 0 0;
  color: var(--mist);
}

/* 画卷瀑布流:列宽自适应,最多四列 */
.pic-grid {
  columns: 240px 4;
  column-gap: 16px;
}

.gallery-loading {
  display: flex;
  justify-content: center;
  padding: 80px 0;
}

.gallery-pagination {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}

.empty {
  padding: 80px 0;
  text-align: center;
}

.empty-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border: 1px solid var(--line);
  border-radius: 50%;
  font-size: 22px;
  color: var(--azure);
}

.empty-title {
  margin: 24px 0 0;
  font-family: var(--font-display);
  font-size: 26px;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.empty-desc {
  margin: 12px 0 28px;
  color: var(--mist);
}

@keyframes gallery-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .gallery {
    animation: none;
  }
}
</style>
