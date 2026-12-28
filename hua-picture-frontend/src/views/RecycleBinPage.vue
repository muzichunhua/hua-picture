<template>
  <div class="recycle-bin-page">
    <header class="page-header">
      <h1>回收站</h1>
      <p class="page-tip">删除的图片会在这里保留 7 天,之后自动彻底清理;彻底删除后不可恢复</p>
    </header>

    <a-table
      v-if="dataList.length"
      :columns="columns"
      :data-source="dataList"
      :pagination="false"
      row-key="id"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.dataIndex === 'pictureInfo'">
          <a-space>
            <img
              class="thumb"
              :src="toThumbUrl({ url: record.url })"
              :data-origin="record.url"
              :alt="record.name"
              @error="onImgError"
            />
            <div class="picture-meta">
              <div class="picture-name">{{ record.name || '未命名' }}</div>
              <div class="picture-sub">
                {{ record.category || '未分类' }}
                <a-tag v-if="record.spaceId" color="#2e5f8f">空间图片</a-tag>
              </div>
            </div>
          </a-space>
        </template>
        <template v-else-if="column.dataIndex === 'deleteTime'">
          <div>{{ formatTime(record.updateTime) }}</div>
          <div class="days-left">{{ daysLeft(record.updateTime) }} 天后自动清理</div>
        </template>
        <template v-else-if="column.key === 'action'">
          <a-space wrap>
            <a-button type="link" @click="doRestore(record)">恢复</a-button>
            <a-popconfirm
              title="彻底删除后不可恢复,确定删除?"
              @confirm="doPermanentDelete(record.id)"
            >
              <a-button type="link" danger>彻底删除</a-button>
            </a-popconfirm>
          </a-space>
        </template>
      </template>
    </a-table>

    <a-empty v-else-if="!loading" description="回收站是空的" style="margin: 60px 0" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import {
  listRecycleBinUsingPost,
  restorePictureUsingPost,
  permanentDeletePictureUsingPost,
} from '@/api/pictureController'
import { formatTime, toThumbUrl } from '@/utils/format'

/** 回收站保留天数(与后端定时清理一致) */
const KEEP_DAYS = 7

const columns = [
  { title: '图片', dataIndex: 'pictureInfo' },
  { title: '删除时间', dataIndex: 'deleteTime', width: 200 },
  { title: '操作', key: 'action', width: 180 },
]

const dataList = ref<API.PictureVO[]>([])
const loading = ref(true)

const fetchData = async () => {
  loading.value = true
  const res = await listRecycleBinUsingPost()
  if (res.data.code === 0) {
    dataList.value = res.data.data ?? []
  } else {
    message.error('获取回收站失败,' + res.data.message)
  }
  loading.value = false
}

onMounted(fetchData)

/** 剩余保留天数 */
const daysLeft = (updateTime?: string) => {
  if (!updateTime) {
    return KEEP_DAYS
  }
  const deletedAt = new Date(updateTime).getTime()
  const left = Math.ceil((deletedAt + KEEP_DAYS * 24 * 3600 * 1000 - Date.now()) / (24 * 3600 * 1000))
  return Math.max(1, left)
}

/** 缩略图加载失败回退原图 */
const onImgError = (e: Event) => {
  const img = e.target as HTMLImageElement
  const url = (img.dataset.origin as string) || ''
  if (img.dataset.fallback !== '1' && url) {
    img.dataset.fallback = '1'
    img.src = url
  }
}

/** 恢复图片 */
const doRestore = async (record: API.PictureVO) => {
  const res = await restorePictureUsingPost({ id: record.id })
  if (res.data.code === 0) {
    message.success('已恢复')
    fetchData()
  } else {
    message.error('恢复失败,' + res.data.message)
  }
}

/** 彻底删除 */
const doPermanentDelete = async (id?: number) => {
  if (!id) {
    return
  }
  const res = await permanentDeletePictureUsingPost({ id })
  if (res.data.code === 0) {
    message.success('已彻底删除')
    fetchData()
  } else {
    message.error('删除失败,' + res.data.message)
  }
}
</script>

<style scoped>
.recycle-bin-page {
  max-width: var(--page-table);
  margin: 0 auto;
}

.page-header {
  margin-bottom: 16px;
}

.page-header h1 {

  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
}

.page-tip {
  color: var(--mist);
  font-size: 13px;
  margin-top: 4px;
}

.thumb {
  width: 64px;
  height: 64px;
  object-fit: cover;
  border-radius: 6px;
  background: var(--silk);
}

.picture-name {
  font-weight: 500;
}

.picture-sub {
  color: var(--mist);
  font-size: 12px;
  margin-top: 2px;
}

.days-left {
  color: var(--seal);
  font-size: 12px;
  margin-top: 2px;
}
</style>
