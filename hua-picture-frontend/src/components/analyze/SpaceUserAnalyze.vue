<template>
  <a-card class="frosted-panel" :loading="loading">
    <template #title>
      <div class="card-title">
        <span>用户上传行为分析</span>
        <a-radio-group v-model:value="timeDimension" size="small" @change="fetchData">
          <a-radio-button value="day">日</a-radio-button>
          <a-radio-button value="week">周</a-radio-button>
          <a-radio-button value="month">月</a-radio-button>
        </a-radio-group>
      </div>
    </template>
    <a-empty v-if="!dataList.length" description="暂无上传数据" />
    <div v-else class="bar-list">
      <div v-for="item in dataList" :key="item.period" class="bar-row">
        <span class="bar-label">{{ item.period }}</span>
        <div class="bar-track">
          <div class="bar-fill" :style="{ width: percent(item.count) }"></div>
        </div>
        <span class="bar-value">{{ item.count }} 张</span>
      </div>
    </div>
  </a-card>
</template>

<script setup lang="ts">
import { computed, ref, watchEffect } from 'vue'
import { message } from 'ant-design-vue'
import { getSpaceUserAnalyzeUsingPost } from '@/api/spaceAnalyzeController'

interface Props {
  queryAll?: boolean
  queryPublic?: boolean
  spaceId?: string
}

const props = withDefaults(defineProps<Props>(), {
  queryAll: false,
  queryPublic: false,
})

const dataList = ref<API.SpaceUserAnalyzeResponse[]>([])
const loading = ref(true)
const timeDimension = ref<'day' | 'week' | 'month'>('day')

const maxCount = computed(() => Math.max(1, ...dataList.value.map((i) => i.count ?? 0)))

const percent = (count?: number) => `${(((count ?? 0) * 100) / maxCount.value).toFixed(1)}%`

const fetchData = async () => {
  // 没有分析范围(spaceId / queryAll / queryPublic 皆空)时不发请求,
  // 否则后端必然返回「请求参数错误」——每个组件都会各报一次。
  if (!props.spaceId && !props.queryAll && !props.queryPublic) {
    loading.value = false
    return
  }
  loading.value = true
  const res = await getSpaceUserAnalyzeUsingPost({
    queryAll: props.queryAll,
    queryPublic: props.queryPublic,
    spaceId: props.spaceId as unknown as number,
    timeDimension: timeDimension.value,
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
.card-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 8px 0;
  max-height: 320px;
  overflow-y: auto;
}

.bar-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.bar-label {
  flex-shrink: 0;
  width: 80px;
  color: var(--mist);
  font-size: 12px;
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
  background: var(--seal);
  border-radius: 7px;
  transition: width 0.4s ease;
}

.bar-value {
  flex-shrink: 0;
  min-width: 60px;
  color: var(--mist);
  font-size: 12px;
}
</style>
