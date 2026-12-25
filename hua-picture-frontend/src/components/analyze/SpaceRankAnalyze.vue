<template>
  <a-card class="frosted-panel" title="空间使用排行(仅管理员)" :loading="loading">
    <a-empty v-if="!dataList.length" description="暂无空间数据" />
    <a-table
      v-else
      :columns="columns"
      :data-source="dataList"
      :pagination="false"
      size="small"
      row-key="id"
    >
      <template #bodyCell="{ column, record, index }">
        <template v-if="column.dataIndex === 'rank'">
          <span :class="['rank-badge', { top3: index < 3 }]">{{ index + 1 }}</span>
        </template>
        <template v-else-if="column.dataIndex === 'totalSize'">
          {{ formatSize(record.totalSize) }}
        </template>
      </template>
    </a-table>
  </a-card>
</template>

<script setup lang="ts">
import { ref, watchEffect } from 'vue'
import { message } from 'ant-design-vue'
import { getSpaceRankAnalyzeUsingPost } from '@/api/spaceAnalyzeController'
import { formatSize } from '@/utils/format'

const columns = [
  { title: '排名', dataIndex: 'rank', width: 60 },
  { title: '空间名称', dataIndex: 'spaceName' },
  { title: '空间 id', dataIndex: 'id', width: 90 },
  { title: '占用大小', dataIndex: 'totalSize', width: 110 },
]

const dataList = ref<API.Space[]>([])
const loading = ref(true)

const fetchData = async () => {
  loading.value = true
  const res = await getSpaceRankAnalyzeUsingPost({ topN: 10 })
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
.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--line);
  color: var(--mist);
  font-size: 12px;
}

.rank-badge.top3 {
  background: var(--ochre);
  color: var(--ink);
  font-weight: 600;
}
</style>
