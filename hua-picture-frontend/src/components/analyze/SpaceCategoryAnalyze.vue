<template>
  <a-card class="frosted-panel" title="空间图片分类分析" :loading="loading">
    <a-empty v-if="!dataList.length" description="暂无分类数据" />
    <div v-else class="bar-list">
      <div v-for="item in dataList" :key="item.category" class="bar-row">
        <span class="bar-label">{{ item.category || '未分类' }}</span>
        <div class="bar-track">
          <div class="bar-fill" :style="{ width: percent(item.count) }"></div>
        </div>
        <span class="bar-value">{{ item.count }} 张 · {{ formatSize(item.totalSize) }}</span>
      </div>
    </div>
  </a-card>
</template>

<script setup lang="ts">
import { computed, ref, watchEffect } from 'vue'
import { message } from 'ant-design-vue'
import { getSpaceCategoryAnalyzeUsingPost } from '@/api/spaceAnalyzeController'
import { formatSize } from '@/utils/format'

interface Props {
  queryAll?: boolean
  queryPublic?: boolean
  spaceId?: string
}

const props = withDefaults(defineProps<Props>(), {
  queryAll: false,
  queryPublic: false,
})

const dataList = ref<API.SpaceCategoryAnalyzeResponse[]>([])
const loading = ref(true)

const maxCount = computed(() => Math.max(1, ...dataList.value.map((i) => i.count ?? 0)))

/** 条形宽度百分比 */
const percent = (count?: number) => `${(((count ?? 0) * 100) / maxCount.value).toFixed(1)}%`

const fetchData = async () => {
  // 没有分析范围(spaceId / queryAll / queryPublic 皆空)时不发请求,
  // 否则后端必然返回「请求参数错误」——每个组件都会各报一次。
  if (!props.spaceId && !props.queryAll && !props.queryPublic) {
    loading.value = false
    return
  }
  loading.value = true
  const res = await getSpaceCategoryAnalyzeUsingPost({
    queryAll: props.queryAll,
    queryPublic: props.queryPublic,
    spaceId: props.spaceId as unknown as number,
  })
  if (res.data.code === 0) {
    dataList.value = res.data.data ?? []
  } else {
    message.error('获取数据失败,' + res.data.message)
  }
  loading.value = false
}

watchEffect(fetchData)
</script>

<style scoped>
.bar-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 8px 0;
}

.bar-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.bar-label {
  flex-shrink: 0;
  width: 64px;
  text-align: right;
  color: var(--mist);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bar-track {
  flex: 1;
  height: 14px;
  background: var(--line);
  border-radius: 7px;
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  background: var(--azure);
  border-radius: 7px;
  transition: width 0.4s ease;
}

.bar-value {
  flex-shrink: 0;
  min-width: 130px;
  color: var(--mist);
  font-size: 12px;
}
</style>
