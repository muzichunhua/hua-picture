<template>
  <div id="user-manage-page" class="admin-page">
    <!-- 管理后台子导航:用户管理 / 图片管理 -->
    <AdminNav />

    <!-- 页面标题 -->
    <header class="page-header">
      <h1>用户管理</h1>
      <p>查看和管理站点的注册用户</p>
    </header>

    <!-- 搜索区 -->
    <section class="search-bar frosted-panel">
      <a-form layout="inline" :model="searchParams" @finish="doSearch">
        <a-form-item
          label="ID"
          name="id"
          :rules="[{ pattern: /^\d+$/, message: 'ID 必须是数字' }]"
        >
          <a-input
            v-model:value="searchId"
            allow-clear
            placeholder="请输入ID"
            :maxlength="20"
            style="width: 160px"
          />
        </a-form-item>
        <a-form-item label="账号" name="userAccount">
          <a-input v-model:value="searchParams.userAccount" allow-clear placeholder="请输入账号" />
        </a-form-item>
        <a-form-item label="用户名" name="userName">
          <a-input v-model:value="searchParams.userName" allow-clear placeholder="请输入用户名" />
        </a-form-item>
        <a-form-item label="角色" name="userRole">
          <a-select
            v-model:value="searchParams.userRole"
            allow-clear
            placeholder="全部"
            style="width: 120px"
          >
            <a-select-option value="user">普通用户</a-select-option>
            <a-select-option value="admin">管理员</a-select-option>
          </a-select>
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


    <!-- 用户列表 -->
    <a-card class="frosted-panel">
      <div class="table-toolbar">
        <span class="table-title">用户列表</span>
        <a-button type="primary" @click="router.push('/admin/userForm')">
          <template #icon><PlusOutlined /></template>
          新增用户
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
          <template v-if="column.key === 'userAvatar'">
            <a-avatar :src="record.userAvatar" :size="44">
              {{ avatarText(record) }}
            </a-avatar>
          </template>
          <template v-else-if="column.key === 'userRole'">
            <a-tag :color="record.userRole === 'admin' ? '#2e5f8f' : undefined">
              {{ record.userRole === 'admin' ? '管理员' : '普通用户' }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'createTime'">
            {{ formatTime(record.createTime) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a-tooltip :title="!canEdit(record) ? editDisabledTip() : undefined">
                <a-button
                  type="link"
                  size="small"
                  :disabled="!canEdit(record)"
                  @click="router.push({ path: '/admin/userForm', query: { id: record.id } })"
                >
                  编辑
                </a-button>
              </a-tooltip>
              <a-popconfirm
                title="确定删除该用户吗?"
                :disabled="!canDelete(record)"
                @confirm="doDelete(record)"
              >
                <a-tooltip :title="deleteDisabledTip(record)">
                  <a-button type="link" size="small" danger :disabled="!canDelete(record)">
                    删除
                  </a-button>
                </a-tooltip>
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
import { listUserVoByPageUsingPost, userDeleteUsingPost } from '@/api/userController'
import AdminNav from '@/components/AdminNav.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore'
import { formatTime } from '@/utils/format'

const router = useRouter()
const loginUserStore = useLoginUserStore()

const loading = ref(false)
const dataList = ref<API.UserVO[]>([])
const total = ref(0)

/** ID 搜索框单独绑定,搜索时再并入参数(ID 超过 JS 安全整数,必须按字符串处理) */
const searchId = ref<string>()

/** id 按字符串传递,避免超出 JS 安全整数范围丢失精度 */
type UserSearchParams = Omit<API.UserQueryRequest, 'id'> & {
  id?: string
}

const searchParams = reactive<UserSearchParams>({
  pageNum: 1,
  pageSize: 10,
  sortField: 'createTime',
  sortOrder: 'descend',
})

/** 表格列配置(创建时间列交给后端排序) */
const columns: TableProps['columns'] = [
  { title: 'ID', dataIndex: 'id', key: 'id', width: 80 },
  { title: '账号', dataIndex: 'userAccount', key: 'userAccount', width: 140 },
  { title: '用户名', dataIndex: 'userName', key: 'userName', width: 140 },
  { title: '头像', dataIndex: 'userAvatar', key: 'userAvatar', width: 80 },
  { title: '简介', dataIndex: 'userProfile', key: 'userProfile', ellipsis: true },
  { title: '角色', dataIndex: 'userRole', key: 'userRole', width: 100 },
  {
    title: '创建时间',
    dataIndex: 'createTime',
    key: 'createTime',
    width: 180,
    sorter: true,
    defaultSortOrder: 'descend',
  },
  { title: '操作', key: 'action', width: 140, fixed: 'right' },
]

const pagination = computed(() => ({
  current: searchParams.pageNum ?? 1,
  pageSize: searchParams.pageSize ?? 10,
  total: total.value,
  showSizeChanger: true,
  showTotal: (t: number) => `共 ${t} 条`,
}))

/** 加载用户列表 */
const loadData = async () => {
  loading.value = true
  try {
    const res = await listUserVoByPageUsingPost(searchParams as API.UserQueryRequest)
    if (res.data.code === 0 && res.data.data) {
      dataList.value = res.data.data.records ?? []
      total.value = res.data.data.total ?? 0
    } else {
      message.error(res.data.message || '加载用户列表失败')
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
  loadData()
}

const doReset = () => {
  searchId.value = undefined
  searchParams.id = undefined
  searchParams.userAccount = undefined
  searchParams.userName = undefined
  searchParams.userRole = undefined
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

/** 是否为当前登录用户本人 */
const isSelf = (record: API.UserVO) =>
  record.id !== undefined && record.id === loginUserStore.loginUser?.id

/** 是否允许删除:管理员(含自己和其他管理员)不可删除 */
const canDelete = (record: API.UserVO) => record.userRole !== 'admin'

/** 删除按钮禁用时的提示 */
const deleteDisabledTip = (record: API.UserVO) =>
  isSelf(record) ? '不能删除自己' : '不能删除管理员'

/** 是否允许编辑:其他管理员不可编辑,自己仍可编辑自己的资料 */
const canEdit = (record: API.UserVO) => record.userRole !== 'admin' || isSelf(record)

/** 编辑按钮禁用时的提示 */
const editDisabledTip = () => '不能编辑其他管理员'

/** 删除用户 */
const doDelete = async (record: API.UserVO) => {
  if (!record.id) {
    return
  }
  if (isSelf(record)) {
    message.warning('不能删除自己')
    return
  }
  if (record.userRole === 'admin') {
    message.warning('不能删除管理员')
    return
  }
  try {
    const res = await userDeleteUsingPost({ id: record.id })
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

/** 头像兜底文字:取用户名或账号首字符 */
const avatarText = (record: API.UserVO) => {
  const name = record.userName || record.userAccount
  return name ? name.slice(0, 1) : '?'
}

onMounted(loadData)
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
</style>
