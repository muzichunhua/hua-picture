<template>
  <div class="favorites">
    <header class="page-header">
      <div class="page-header-text">
        <h1>我的收藏</h1>
        <p>点过收藏的画卷,都收在这里</p>
      </div>
      <a-button @click="router.push('/explore')">
        <template #icon><CompassOutlined /></template>
        去发现更多
      </a-button>
    </header>

    <div v-if="loading" class="page-loading">
      <a-spin size="large" />
    </div>
    <PictureGrid v-else-if="dataList.length">
      <PictureCard v-for="pic in dataList" :key="pic.id" :picture="pic" />
    </PictureGrid>
    <div v-else class="empty">
      <div class="empty-mark"><StarOutlined /></div>
      <h2 class="empty-title">还没有收藏</h2>
      <p class="empty-desc">在发现页或作品卡片上点一下星标,喜欢的好图就会收进这里。</p>
      <a-button type="primary" @click="router.push('/explore')">去发现</a-button>
    </div>

    <div v-if="total > pageSize" class="page-pagination">
      <a-pagination
        :current="pageNum"
        :page-size="pageSize"
        :total="total"
        :show-total="(t: number) => `共 ${t} 幅`"
        @change="onPageChange"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { CompassOutlined, StarOutlined } from '@ant-design/icons-vue'
import { listFavoritePicturePageUsingPost } from '@/api/pictureController'
import PictureCard from '@/components/PictureCard.vue'
import PictureGrid from '@/components/PictureGrid.vue'

const router = useRouter()

const dataList = ref<API.PictureVO[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = 12

const loadData = async () => {
  loading.value = true
  try {
    const res = await listFavoritePicturePageUsingPost({
      pageNum: pageNum.value,
      pageSize,
    })
    if (res.data.code === 0 && res.data.data) {
      dataList.value = res.data.data.records ?? []
      total.value = res.data.data.total ?? 0
    } else {
      message.error(res.data.message || '加载收藏失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

const onPageChange = (page: number) => {
  pageNum.value = page
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.favorites {
  max-width: var(--page-wide);
  margin: 0 auto;
  animation: favorites-in 0.5s ease both;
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

.page-loading {
  display: flex;
  justify-content: center;
  padding: 80px 0;
}

.page-pagination {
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

@keyframes favorites-in {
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
  .favorites {
    animation: none;
  }
}
</style>
