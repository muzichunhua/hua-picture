<template>
  <div class="explore">
    <div class="explore-inner">
      <header class="page-header">
        <h1>发现</h1>
        <p>遍览站内画卷,寻一张合眼缘的好图</p>
      </header>

      <!-- 筛选区:以竖线分栏的检索条,替代居中大空白卡片 -->
      <section class="filter-bar frosted-panel">
        <div class="filter-row filter-row-search">
          <span class="filter-label">检索</span>
          <a-input-search
            v-model:value="searchText"
            placeholder="搜索名称、简介、分类或发布者"
            enter-button="搜索"
            size="large"
            class="search-input"
            @search="doSearch"
          />
          <button v-if="hasFilter" type="button" class="filter-reset" @click="resetFilters">
            重置
          </button>
        </div>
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
      </section>

      <!-- 两列错落画卷:按原图比例展示,右列下沉形成落差 -->
      <div v-if="loading" class="explore-loading">
        <a-spin size="large" />
      </div>
      <div v-else-if="dataList.length" ref="masonryRef" class="masonry">
        <div v-for="(col, colIndex) in columns" :key="colIndex" class="masonry-col">
          <PictureCard
            v-for="entry in col"
            :key="entry.item.id"
            :picture="entry.item"
            :reveal-delay="(entry.index % 4) * 150"
            :reveal-variant="(entry.index + Math.floor(entry.index / 2)) % 3"
            masonry
          />
        </div>
      </div>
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
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { PictureOutlined } from '@ant-design/icons-vue'
import { listPictureVoByPageWithCacheUsingPost } from '@/api/pictureController'
import { useMasonryColumns } from '@/composables/useMasonryColumns'
import { useTagCategoryStore } from '@/stores/useTagCategoryStore'
import PictureCard from '@/components/PictureCard.vue'

const dataList = ref<API.PictureVO[]>([])
const masonryRef = ref<HTMLElement | null>(null)
const { columns } = useMasonryColumns(dataList, masonryRef)
const total = ref(0)
const loading = ref(false)

const searchText = ref('')
/** 当前选中的分类 / 标签(undefined 为全部) */
const category = ref<string>()
const tag = ref<string>()
/** 分类与标签选项(管理员后台配置) */
const categoryStore = useTagCategoryStore()
const categoryList = computed(() => categoryStore.categoryNames)
const tagList = computed(() => categoryStore.tagNames)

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

/** 有筛选条件时显示「重置」,方便一次回到全部 */
const hasFilter = computed(() => !!category.value || !!tag.value || !!searchParams.searchText)

const resetFilters = () => {
  searchText.value = ''
  category.value = undefined
  tag.value = undefined
  searchParams.searchText = undefined
  searchParams.category = undefined
  searchParams.tags = undefined
  searchParams.pageNum = 1
  loadData()
}

const onPageChange = (page: number) => {
  searchParams.pageNum = page
  loadData()
}

onMounted(() => {
  loadData()
  // 分类与标签选项(管理员后台配置)
  categoryStore.fetch()
})
</script>

<style scoped>
.explore {
  position: relative;
  max-width: var(--page-wide);
  margin: 0 auto;
  animation: explore-in 0.5s ease both;
}

.explore-inner {
  position: relative;
  z-index: 1;
}

.page-header {
  padding-top: 8px;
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

/* 筛选区:半透明绢面检索条,左侧竖线分栏,贴着画卷而不是浮起大白块 */
.filter-bar {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-bottom: 28px;
  padding: 22px 26px;
}

.filter-row {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.filter-row + .filter-row {
  padding-top: 12px;
  border-top: 1px solid rgba(228, 226, 218, 0.65);
}

.filter-label {
  flex-shrink: 0;
  width: 40px;
  line-height: 32px;
  font-family: var(--font-display);
  font-size: 14px;
  letter-spacing: 0.1em;
  color: var(--ink);
  text-align: justify;
  text-align-last: justify;
}

.filter-row-search {
  align-items: center;
}

.search-input {
  flex: 1 1 auto;
  max-width: none;
  margin: 0;
}

.search-input :deep(.ant-input) {
  background: rgba(247, 246, 241, 0.65);
}

.search-input :deep(.ant-input-affix-wrapper),
.search-input :deep(.ant-input-group-addon) {
  border-color: var(--line);
}

.search-input :deep(.ant-input-search-button) {
  border-color: var(--azure);
  box-shadow: none;
}

.filter-reset {
  flex-shrink: 0;
  padding: 6px 12px;
  font-size: 13px;
  font-family: var(--font-display);
  letter-spacing: 0.08em;
  color: var(--mist);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 980px;
  cursor: pointer;
  transition:
    color 0.2s ease,
    border-color 0.2s ease;
}

.filter-reset:hover {
  color: var(--seal);
  border-color: rgba(166, 59, 47, 0.5);
}

.filter-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.filter-pill {
  padding: 4px 15px;
  font-size: 13px;
  font-family: var(--font-ui);
  color: var(--mist);
  background: rgba(255, 255, 255, 0.85);
  border: 1px solid var(--line);
  border-radius: 980px;
  cursor: pointer;
  transition:
    border-color 0.25s ease,
    color 0.25s ease,
    background-color 0.25s ease,
    transform 0.25s var(--ease-scroll);
}

.filter-pill:hover {
  border-color: var(--azure);
  color: var(--azure);
  transform: translateY(-1px);
}

.filter-pill.active {
  border-color: var(--azure);
  color: var(--azure);
  background: var(--azure-soft);
  font-weight: 500;
}

@media (max-width: 620px) {
  .filter-bar {
    padding: 18px 16px;
  }

  .filter-label {
    width: 34px;
    font-size: 13px;
  }
}

.explore-loading {
  display: flex;
  justify-content: center;
  padding: 80px 0;
}

/* 两列瀑布流:右列整体下沉 96px,首屏即出现错落 */
.masonry {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 28px;
  align-items: start;
}

.masonry-col {
  display: flex;
  flex-direction: column;
  gap: 36px;
  min-width: 0;
}

.masonry-col:nth-child(2) {
  margin-top: 96px;
}

.explore-pagination {
  display: flex;
  justify-content: center;
  margin-top: 36px;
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

@media (max-width: 620px) {
  .masonry {
    grid-template-columns: 1fr;
    gap: 22px;
  }

  .masonry-col:nth-child(2) {
    margin-top: 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .explore {
    animation: none;
  }
}
</style>
