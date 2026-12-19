<template>
  <div class="explore">
    <header class="page-header">
      <h1>发现</h1>
      <p>遍览站内画卷,寻一张合眼缘的好图</p>
    </header>

    <!-- 筛选区:搜索 + 分类 + 标签,均为单选切换 -->
    <a-card class="filter-card">
      <a-input-search
        v-model:value="searchText"
        placeholder="搜索名称、简介、分类或发布者"
        enter-button="搜索"
        size="large"
        class="search-input"
        @search="doSearch"
      />
      <div class="filter-row">
        <span class="filter-label">分类</span>
        <div class="filter-pills">
          <button
            type="button"
            class="filter-pill"
            :class="{ active: !category }"
            @click="selectCategory()"
          >
            全部
          </button>
          <button
            v-for="c in categoryList"
            :key="c"
            type="button"
            class="filter-pill"
            :class="{ active: category === c }"
            @click="selectCategory(c)"
          >
            {{ c }}
          </button>
        </div>
      </div>
      <div class="filter-row">
        <span class="filter-label">标签</span>
        <div class="filter-pills">
          <button
            type="button"
            class="filter-pill"
            :class="{ active: !tag }"
            @click="selectTag()"
          >
            全部
          </button>
          <button
            v-for="t in tagList"
            :key="t"
            type="button"
            class="filter-pill"
            :class="{ active: tag === t }"
            @click="selectTag(t)"
          >
            {{ t }}
          </button>
        </div>
      </div>
    </a-card>

    <!-- 画卷瀑布流 -->
    <div v-if="loading" class="explore-loading">
      <a-spin size="large" />
    </div>
    <PictureGrid v-else-if="dataList.length">
      <PictureCard v-for="pic in dataList" :key="pic.id" :picture="pic" />
    </PictureGrid>
    <div v-else class="empty">
      <div class="empty-mark"><PictureOutlined /></div>
      <h2 class="empty-title">这里还是一片空白</h2>
      <p class="empty-desc">换个关键词或分类试试,或者等第一幅作品挂上来。</p>
    </div>

    <div v-if="total > (searchParams.pageSize ?? 12)" class="explore-pagination">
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
import { message } from 'ant-design-vue'
import { PictureOutlined } from '@ant-design/icons-vue'
import {
  listPictureTagCategoryUsingGet,
  listPictureVoByPageWithCacheUsingPost,
} from '@/api/pictureController'
import PictureCard from '@/components/PictureCard.vue'
import PictureGrid from '@/components/PictureGrid.vue'

const dataList = ref<API.PictureVO[]>([])
const total = ref(0)
const loading = ref(false)

const searchText = ref('')
/** 当前选中的分类 / 标签(undefined 为全部) */
const category = ref<string>()
const tag = ref<string>()
const categoryList = ref<string[]>([])
const tagList = ref<string[]>([])

const searchParams = reactive<API.PictureQueryRequest>({
  pageNum: 1,
  pageSize: 12,
  sortField: 'createTime',
  sortOrder: 'descend',
})

/** 加载图片列表(走缓存接口,公开列表只返回已过审) */
const loadData = async () => {
  loading.value = true
  try {
    const res = await listPictureVoByPageWithCacheUsingPost(searchParams)
    if (res.data.code === 0 && res.data.data) {
      dataList.value = res.data.data.records ?? []
      total.value = res.data.data.total ?? 0
    } else if (res.data.code !== 42900) {
      // 42900 是搜索被限流,拦截器已统一提示,这里不再重复弹窗
      message.error(res.data.message || '加载图片失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

/** 搜索:搜索词综合匹配名称、简介、分类与发布者(后端负责) */
const doSearch = () => {
  searchParams.searchText = searchText.value.trim() || undefined
  searchParams.pageNum = 1
  loadData()
}

/** 切换分类:再次点击已选中的分类,取消筛选 */
const selectCategory = (c?: string) => {
  category.value = category.value === c ? undefined : c
  searchParams.category = category.value
  searchParams.pageNum = 1
  loadData()
}

/** 切换标签:同样支持再次点击取消 */
const selectTag = (t?: string) => {
  tag.value = tag.value === t ? undefined : t
  searchParams.tags = tag.value ? [tag.value] : undefined
  searchParams.pageNum = 1
  loadData()
}

const onPageChange = (page: number) => {
  searchParams.pageNum = page
  loadData()
}

onMounted(async () => {
  loadData()
  // 分类与标签选项
  try {
    const res = await listPictureTagCategoryUsingGet()
    if (res.data.code === 0 && res.data.data) {
      categoryList.value = res.data.data.categoryList ?? []
      tagList.value = res.data.data.tagList ?? []
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  }
})
</script>

<style scoped>
.explore {
  max-width: var(--page-wide);
  margin: 0 auto;
  /* 整页只保留一个入场动画 */
  animation: explore-in 0.5s ease both;
}

.page-header {
  margin-bottom: 24px;
  text-align: center;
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

/* 筛选区:纸面卡片,搜索框在上,筛选胶囊在下 */
.filter-card {
  margin-bottom: 24px;
}

/* 搜索框:居中单行,占满卡片可用宽度 */
.search-input {
  display: block;
  max-width: 560px;
  margin: 0 auto 20px;
}

.search-input :deep(.ant-input-search-button) {
  border-color: var(--azure);
}

.filter-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.filter-row + .filter-row {
  margin-top: 12px;
}

.filter-label {
  flex-shrink: 0;
  width: 40px;
  line-height: 28px;
  font-size: 13px;
  color: var(--mist);
}

.filter-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.filter-pill {
  padding: 3px 14px;
  font-size: 13px;
  font-family: var(--font-ui);
  color: var(--mist);
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 980px; /* 胶囊 */
  cursor: pointer;
  transition:
    border-color 0.25s ease,
    color 0.25s ease,
    background-color 0.25s ease;
}

.filter-pill:hover {
  border-color: var(--azure);
  color: var(--azure);
}

/* 选中:石青描边 + 淡青底 */
.filter-pill.active {
  border-color: var(--azure);
  color: var(--azure);
  background: var(--azure-soft);
}

.explore-loading {
  display: flex;
  justify-content: center;
  padding: 80px 0;
}

.explore-pagination {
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

@keyframes explore-in {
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
  .explore {
    animation: none;
  }
}
</style>
