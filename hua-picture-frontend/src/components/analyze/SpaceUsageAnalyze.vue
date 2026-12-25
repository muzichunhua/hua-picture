<template>
  <a-card class="frosted-panel" title="存储空间与图片数量" :loading="loading">
    <div class="usage-row">
      <div class="usage-item">
        <a-progress type="dashboard" :percent="data.sizeUsageRatio ?? 0" :size="140" />
        <div class="usage-text">
          {{ formatSize(data.usedSize) }} / {{ data.maxSize ? formatSize(data.maxSize) : '无限制' }}
        </div>
      </div>
      <div class="usage-item">
        <a-progress type="dashboard" :percent="data.countUsageRatio ?? 0" :size="140" />
        <div class="usage-text">
          {{ data.usedCount }} / {{ data.maxCount ?? '无限制' }} 张
        </div>
      </div>
    </div>
  </a-card>
</template>

<script setup lang="ts">
import { ref, watchEffect } from 'vue'
import { message } from 'ant-design-vue'
import { getSpaceUsageAnalyzeUsingPost } from '@/api/spaceAnalyzeController'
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

const data = ref<API.SpaceUsageAnalyzeResponse>({})
const loading = ref(true)

const fetchData = async () => {
  // 没有分析范围(spaceId / queryAll / queryPublic 皆空)时不发请求,
  // 否则后端必然返回「请求参数错误」——每个组件都会各报一次。
  if (!props.spaceId && !props.queryAll && !props.queryPublic) {
    loading.value = false
    return
  }
  loading.value = true
  const res = await getSpaceUsageAnalyzeUsingPost({
    queryAll: props.queryAll,
    queryPublic: props.queryPublic,
    spaceId: props.spaceId as unknown as number,
  })
  if (res.data.code === 0 && res.data.data) {
    data.value = res.data.data
  } else {
    message.error('获取数据失败,' + res.data.message)
  }
  loading.value = false
}

/** 参数变化时重新加载 */
watchEffect(fetchData)
</script>

<style scoped>
.usage-row {
  display: flex;
  justify-content: space-around;
  align-items: center;
  padding: 8px 0;
}

.usage-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.usage-text {
  color: var(--mist);
  font-size: 13px;
}
</style>
