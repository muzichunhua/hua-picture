<template>
  <div class="space-manage-page">
    <AdminNav />

    <header class="page-header">
      <h1>空间管理</h1>
      <a-space>
        <a-button type="primary" ghost @click="router.push('/space/analyze?queryPublic=1')">
          分析公共图库
        </a-button>
        <a-button type="primary" ghost @click="router.push('/space/analyze?queryAll=1')">
          分析全部空间
        </a-button>
      </a-space>
    </header>

    <!-- 搜索表单 -->
    <a-form layout="inline" class="search-form frosted-panel" :model="searchParams" @finish="doSearch">
      <a-form-item label="空间名称">
        <a-input v-model:value="searchParams.spaceName" placeholder="请输入空间名称" allow-clear />
      </a-form-item>
      <a-form-item label="空间级别">
        <a-select
          v-model:value="searchParams.spaceLevel"
          style="min-width: 140px"
          placeholder="全部级别"
          :options="SPACE_LEVEL_OPTIONS"
          allow-clear
        />
      </a-form-item>
      <a-form-item label="空间类别">
        <a-select
          v-model:value="searchParams.spaceType"
          style="min-width: 140px"
          placeholder="全部类别"
          :options="SPACE_TYPE_OPTIONS"
          allow-clear
        />
      </a-form-item>
      <a-form-item label="用户 id">
        <a-input v-model:value="searchParams.userId" placeholder="请输入用户 id" allow-clear />
      </a-form-item>
      <a-form-item>
        <a-button type="primary" html-type="submit">搜索</a-button>
      </a-form-item>
    </a-form>

    <!-- 表格 -->
    <a-table
      :columns="columns"
      :data-source="dataList"
      :pagination="pagination"
      row-key="id"
      @change="doTableChange"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.dataIndex === 'spaceLevel'">
          {{ SPACE_LEVEL_MAP[record.spaceLevel] }}
        </template>
        <template v-else-if="column.dataIndex === 'spaceType'">
          <a-tag>{{ SPACE_TYPE_MAP[record.spaceType] }}</a-tag>
        </template>
        <template v-else-if="column.dataIndex === 'spaceUseInfo'">
          <div>大小:{{ formatSize(record.totalSize) }} / {{ formatSize(record.maxSize) }}</div>
          <div>数量:{{ record.totalCount }} / {{ record.maxCount }}</div>
        </template>
        <template v-else-if="column.dataIndex === 'createTime'">
          {{ formatTime(record.createTime) }}
        </template>
        <template v-else-if="column.key === 'action'">
          <a-space wrap>
            <a-button type="link" @click="router.push(`/space/${record.id}/analyze`)">分析</a-button>
            <a-button type="link" @click="router.push(`/space/${record.id}`)">详情</a-button>
            <a-popconfirm
              title="确定删除该空间?空间内所有图片将一并删除,且不可恢复!"
              @confirm="doDelete(record.id)"
            >
              <a-button type="link" danger>删除</a-button>
            </a-popconfirm>
          </a-space>
        </template>
      </template>
    </a-table>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { useRouter } from 'vue-router'
import AdminNav from '@/components/AdminNav.vue'
import { deleteSpaceUsingPost, listSpaceByPageUsingPost } from '@/api/spaceController'
import {
  SPACE_LEVEL_MAP,
  SPACE_LEVEL_OPTIONS,
  SPACE_TYPE_MAP,
  SPACE_TYPE_OPTIONS,
} from '@/constants/space'
import { formatSize, formatTime } from '@/utils/format'

const router = useRouter()

const columns = [
  { title: 'id', dataIndex: 'id', width: 100 },
  { title: '空间名称', dataIndex: 'spaceName' },
  { title: '空间级别', dataIndex: 'spaceLevel', width: 100 },
  { title: '空间类别', dataIndex: 'spaceType', width: 110 },
  { title: '使用情况', dataIndex: 'spaceUseInfo', width: 200 },
  { title: '用户 id', dataIndex: 'userId', width: 100 },
  { title: '创建时间', dataIndex: 'createTime', width: 180 },
  { title: '操作', key: 'action', width: 180 },
]

const dataList = ref<API.Space[]>([])
const total = ref(0)

// 搜索条件
const searchParams = reactive<API.SpaceQueryRequest>({
  pageNum: 1,
  pageSize: 10,
  sortField: 'createTime',
  sortOrder: 'descend',
})

const fetchData = async () => {
  const res = await listSpaceByPageUsingPost({
    ...searchParams,
  })
  if (res.data.code === 0 && res.data.data) {
    dataList.value = res.data.data.records ?? []
    total.value = res.data.data.total ?? 0
  } else {
    message.error('获取数据失败,' + res.data.message)
  }
}

onMounted(fetchData)

/** 搜索:重置页码 */
const doSearch = () => {
  searchParams.pageNum = 1
  fetchData()
}

/** 表格分页变化 */
const doTableChange = (pagination: { current?: number; pageSize?: number }) => {
  searchParams.pageNum = pagination.current ?? 1
  searchParams.pageSize = pagination.pageSize ?? 10
  fetchData()
}

const pagination = computed(() => ({
  current: searchParams.pageNum,
  pageSize: searchParams.pageSize,
  total: total.value,
  showSizeChanger: true,
  showTotal: (t: number) => `共 ${t} 条`,
}))

/** 删除空间 */
const doDelete = async (id?: number) => {
  if (!id) {
    return
  }
  const res = await deleteSpaceUsingPost({ id })
  if (res.data.code === 0) {
    message.success('删除成功')
    fetchData()
  } else {
    message.error('删除失败,' + res.data.message)
  }
}
</script>

<style scoped>
.space-manage-page {
  max-width: var(--page-table);
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-header h1 {
  margin: 0;
  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
}

.search-form {
  margin-bottom: 20px;
  padding: 20px 26px;
}

.search-form :deep(.ant-form-item-label > label) {
  font-family: var(--font-display);
  font-size: 14px;
  letter-spacing: 0.08em;
  color: var(--ink);
}

.search-form :deep(.ant-form-item) {
  margin-bottom: 8px;
}
</style>
