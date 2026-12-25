<template>
  <div id="picture-manage-page" class="admin-page">
    <!-- 管理后台子导航:用户管理 / 图片管理 -->
    <AdminNav />

    <!-- 页面标题 -->
    <header class="page-header">
      <h1>图片管理</h1>
      <p>管理站内的图片作品</p>
    </header>

    <!-- 搜索区 -->
    <section class="search-bar frosted-panel">
      <a-form layout="inline" :model="searchParams" @finish="doSearch">
        <a-form-item label="ID" name="id" :rules="[{ pattern: /^\d+$/, message: 'ID 必须是数字' }]">
          <a-input
            v-model:value="searchId"
            allow-clear
            placeholder="请输入ID"
            :maxlength="20"
            style="width: 160px"
          />
        </a-form-item>
        <a-form-item label="名称" name="name">
          <a-input v-model:value="searchParams.name" allow-clear placeholder="请输入名称" />
        </a-form-item>
        <a-form-item label="分类" name="category">
          <a-select
            v-model:value="searchParams.category"
            allow-clear
            placeholder="全部"
            style="width: 120px"
          >
            <a-select-option v-for="c in categoryList" :key="c" :value="c">
              {{ c }}
            </a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="状态" name="reviewStatus">
          <a-select
            v-model:value="searchParams.reviewStatus"
            allow-clear
            placeholder="全部"
            style="width: 120px"
          >
            <a-select-option :value="0">待审核</a-select-option>
            <a-select-option :value="1">通过</a-select-option>
            <a-select-option :value="2">拒绝</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item
          label="用户ID"
          name="userId"
          :rules="[{ pattern: /^\d+$/, message: '用户ID 必须是数字' }]"
        >
          <a-input
            v-model:value="searchUserId"
            allow-clear
            placeholder="请输入用户ID"
            :maxlength="20"
            style="width: 160px"
          />
        </a-form-item>
        <a-form-item>
          <a-space>
            <a-button type="primary" html-type="submit">
              <template #icon><SearchOutlined /></template>
              搜索
            </a-button>
            <a-button @click="doReset">
              <template #icon><ReloadOutlined /></template>
              重置
            </a-button>
          </a-space>
        </a-form-item>
      </a-form>
    </section>

    <!-- 图片列表 -->
    <a-card class="frosted-panel">
      <div class="table-toolbar">
        <span class="table-title">图片列表</span>
        <a-button type="primary" @click="router.push('/upload')">
          <template #icon><PlusOutlined /></template>
          上传图片
        </a-button>
      </div>
      <a-table
        :columns="columns"
        :data-source="dataList"
        :loading="loading"
        :pagination="pagination"
        row-key="id"
        @change="onTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'url'">
            <a-image
              class="thumb-img"
              :src="toDisplayUrl(record.url)"
              :preview="{ src: record.url }"
              :fallback="record.url"
              :width="80"
              :height="52"
            />
          </template>
          <template v-else-if="column.key === 'category'">
            <a-tag v-if="record.category" color="#2e5f8f">{{ record.category }}</a-tag>
            <span v-else>-</span>
          </template>
          <template v-else-if="column.key === 'tags'">
            <template v-if="parseTags(record.tags).length">
              <a-tag v-for="t in parseTags(record.tags)" :key="t">{{ t }}</a-tag>
            </template>
            <span v-else>-</span>
          </template>
          <template v-else-if="column.key === 'picSize'">
            {{ formatSize(record.picSize) }}
          </template>
          <template v-else-if="column.key === 'reviewStatus'">
            <a-tooltip :title="record.reviewMessage || undefined">
              <a-tag :color="reviewStatusTag(record).color">{{
                reviewStatusTag(record).text
              }}</a-tag>
            </a-tooltip>
          </template>
          <template v-else-if="column.key === 'createTime'">
            {{ formatTime(record.createTime) }}
          </template>
          <template v-else-if="column.key === 'editTime'">
            {{ formatTime(record.editTime) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <!-- 审核走独立页面,任何状态都可修改(后端限制只能设为通过/拒绝) -->
              <a-button
                type="link"
                size="small"
                @click="router.push(`/admin/pictureReview/${record.id}`)"
              >
                审核
              </a-button>
              <a-button type="link" size="small" @click="router.push(`/picture/${record.id}/edit`)">
                编辑
              </a-button>
              <a-button
                type="link"
                size="small"
                @click="router.push({ path: '/upload', query: { id: record.id } })"
              >
                换图
              </a-button>
              <a-popconfirm title="确定删除该图片吗?" @confirm="doDelete(record)">
                <a-button type="link" size="small" danger>删除</a-button>
              </a-popconfirm>
            </a-space>
          </template>
        </template>
      </a-table>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import type { TableProps } from 'ant-design-vue'
import { PlusOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons-vue'
import { deletePictureUsingPost, listPictureByPageUsingPost } from '@/api/pictureController'
import AdminNav from '@/components/AdminNav.vue'
import { useTagCategoryStore } from '@/stores/useTagCategoryStore'
import { formatSize, formatTime, toDisplayUrl } from '@/utils/format'

const router = useRouter()

const loading = ref(false)
const dataList = ref<API.Picture[]>([])
const total = ref(0)

/** ID 搜索框单独绑定,搜索时再并入参数(ID 超过 JS 安全整数,必须按字符串传递) */
const searchId = ref<string>()
const searchUserId = ref<string>()
/** 分类筛选选项(管理员后台配置) */
const categoryStore = useTagCategoryStore()
const categoryList = computed(() => categoryStore.categoryNames)

/** id/userId 按字符串传递,避免超出 JS 安全整数范围丢失精度 */
type PictureSearchParams = Omit<API.PictureQueryRequest, 'id' | 'userId'> & {
  id?: string
  userId?: string
}

const searchParams = reactive<PictureSearchParams>({
  pageNum: 1,
  pageSize: 10,
  sortField: 'createTime',
  sortOrder: 'descend',
})

/** 表格列配置(创建/编辑时间列交给后端排序) */
const columns: TableProps['columns'] = [
  { title: '缩略图', dataIndex: 'url', key: 'url', width: 96 },
  { title: 'ID', dataIndex: 'id', key: 'id', width: 90 },
  { title: '名称', dataIndex: 'name', key: 'name', width: 200, ellipsis: true },
  { title: '分类', dataIndex: 'category', key: 'category', width: 100 },
  { title: '标签', dataIndex: 'tags', key: 'tags', width: 220 },
  { title: '大小', dataIndex: 'picSize', key: 'picSize', width: 100 },
  { title: '用户ID', dataIndex: 'userId', key: 'userId', width: 100 },
  { title: '状态', dataIndex: 'reviewStatus', key: 'reviewStatus', width: 100 },
  {
    title: '创建时间',
    dataIndex: 'createTime',
    key: 'createTime',
    width: 180,
    sorter: true,
    defaultSortOrder: 'descend',
  },
  {
    title: '编辑时间',
    dataIndex: 'editTime',
    key: 'editTime',
    width: 180,
    sorter: true,
    ellipsis: true,
  },
  { title: '操作', key: 'action', width: 200, fixed: 'right' },
]

const pagination = computed(() => ({
  current: searchParams.pageNum ?? 1,
  pageSize: searchParams.pageSize ?? 10,
  total: total.value,
  showSizeChanger: true,
  showTotal: (t: number) => `共 ${t} 条`,
}))

/** 实体里 tags 存的是 JSON 字符串,解析为数组用于展示与编辑 */
const parseTags = (tags?: string): string[] => {
  if (!tags) {
    return []
  }
  try {
    const parsed = JSON.parse(tags)
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

/** 加载图片列表(管理员接口,返回原始实体) */
const loadData = async () => {
  loading.value = true
  try {
    const res = await listPictureByPageUsingPost(searchParams as API.PictureQueryRequest)
    if (res.data.code === 0 && res.data.data) {
      dataList.value = res.data.data.records ?? []
      total.value = res.data.data.total ?? 0
    } else {
      message.error(res.data.message || '加载图片列表失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

const doSearch = () => {
  searchParams.pageNum = 1
  searchParams.id = searchId.value?.trim() || undefined
  searchParams.userId = searchUserId.value?.trim() || undefined
  loadData()
}

const doReset = () => {
  searchId.value = undefined
  searchUserId.value = undefined
  searchParams.id = undefined
  searchParams.userId = undefined
  searchParams.name = undefined
  searchParams.category = undefined
  searchParams.reviewStatus = undefined
  searchParams.pageNum = 1
  loadData()
}

/** 分页、排序变化时重新加载 */
const onTableChange: TableProps['onChange'] = (pag, _filters, sorter) => {
  searchParams.pageNum = pag.current ?? 1
  searchParams.pageSize = pag.pageSize ?? 10
  const firstSorter = Array.isArray(sorter) ? sorter[0] : sorter
  if (firstSorter?.order) {
    searchParams.sortField = String(firstSorter.field)
    searchParams.sortOrder = firstSorter.order === 'ascend' ? 'ascend' : 'descend'
  } else {
    searchParams.sortField = 'createTime'
    searchParams.sortOrder = 'descend'
  }
  loadData()
}

/** 删除图片 */
const doDelete = async (record: API.Picture) => {
  if (!record.id) {
    return
  }
  try {
    const res = await deletePictureUsingPost({ id: record.id })
    if (res.data.code === 0) {
      message.success('删除成功', 1.5)
      await loadData()
    } else {
      message.error(res.data.message || '删除失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  }
}

/** 审核状态展示:颜色对应赭石(待审核)/石绿(通过)/印泥红(拒绝) */
const reviewStatusTag = (record: API.Picture) => {
  if (record.reviewStatus === 1) {
    return { text: '通过', color: '#3e8e6e' }
  }
  if (record.reviewStatus === 2) {
    return { text: '拒绝', color: '#a63b2f' }
  }
  return { text: '待审核', color: '#b07a4f' }
}

onMounted(() => {
  loadData()
  // 分类筛选选项(管理员后台配置)
  categoryStore.fetch()
})
</script>

<style scoped>
.admin-page {
  max-width: var(--page-table);
  margin: 0 auto;
}

.page-header {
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

/* 检索条:与发现页一致的磨砂绢面 + 宋体题签 */
.search-bar {
  margin-bottom: 20px;
  padding: 20px 26px;
}

.search-bar :deep(.ant-form-item-label > label) {
  font-family: var(--font-display);
  font-size: 14px;
  letter-spacing: 0.08em;
  color: var(--ink);
}

.search-bar :deep(.ant-form-item) {
  margin-bottom: 8px;
}

.table-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.table-title {
  font-family: var(--font-display);
  font-size: 16px;
  letter-spacing: 0.06em;
  color: var(--ink);
}

/* 缩略图:自定义 class 落在 img 上(scoped 属性在外层),需 :deep 命中 */
:deep(img.thumb-img) {
  object-fit: cover;
  border-radius: 4px;
  background: var(--silk);
}
</style>
