<template>
  <div class="space-user-manage-page">
    <header class="page-header">
      <h1>成员管理</h1>
      <a-button @click="router.push(`/space/${id}`)">← 返回空间</a-button>
    </header>

    <!-- 添加成员 -->
    <a-card class="add-card frosted-panel">
      <a-form layout="inline" :model="formData" @finish="handleSubmit">
        <a-form-item label="用户 id" name="userId" :rules="[{ required: true, message: '请输入用户 id' }]">
          <a-input v-model:value="formData.userId" placeholder="要邀请的用户 id" allow-clear />
        </a-form-item>
        <a-form-item label="角色" name="spaceRole">
          <a-select v-model:value="formData.spaceRole" :options="SPACE_ROLE_OPTIONS" style="min-width: 120px" />
        </a-form-item>
        <a-form-item>
          <a-button type="primary" html-type="submit">添加成员</a-button>
        </a-form-item>
      </a-form>
    </a-card>

    <!-- 成员表格 -->
    <a-table :columns="columns" :data-source="dataList" row-key="id">
      <template #bodyCell="{ column, record }">
        <template v-if="column.dataIndex === 'userInfo'">
          <a-space>
            <a-avatar :src="record.user?.userAvatar">{{ (record.user?.userName || 'U').slice(0, 1) }}</a-avatar>
            <span>{{ record.user?.userName || record.user?.userAccount }}</span>
            <span class="user-id">id: {{ record.userId }}</span>
          </a-space>
        </template>
        <template v-else-if="column.dataIndex === 'spaceRole'">
          <a-select
            v-model:value="record.spaceRole"
            :options="SPACE_ROLE_OPTIONS"
            style="min-width: 110px"
            @change="(value: string) => editSpaceRole(value, record)"
          />
        </template>
        <template v-else-if="column.dataIndex === 'createTime'">
          {{ formatTime(record.createTime) }}
        </template>
        <template v-else-if="column.key === 'action'">
          <a-popconfirm title="确定移除该成员?" @confirm="doDelete(record.id)">
            <a-button type="link" danger>移除</a-button>
          </a-popconfirm>
        </template>
      </template>
    </a-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { useRoute, useRouter } from 'vue-router'
import {
  addSpaceUserUsingPost,
  deleteSpaceUserUsingPost,
  editSpaceUserUsingPost,
  listSpaceUserUsingPost,
} from '@/api/spaceUserController'
import { SPACE_ROLE_ENUM, SPACE_ROLE_OPTIONS } from '@/constants/space'
import { formatTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const id = String(route.params.id ?? '')

const columns = [
  { title: '用户', dataIndex: 'userInfo' },
  { title: '角色', dataIndex: 'spaceRole', width: 150 },
  { title: '加入时间', dataIndex: 'createTime', width: 200 },
  { title: '操作', key: 'action', width: 100 },
]

const dataList = ref<API.SpaceUserVO[]>([])

/** 查询成员列表 */
const fetchData = async () => {
  const res = await listSpaceUserUsingPost({ spaceId: id as unknown as number })
  if (res.data.code === 0) {
    dataList.value = res.data.data ?? []
  } else {
    message.error('获取成员失败,' + res.data.message)
  }
}

onMounted(fetchData)

// 添加成员表单
const formData = reactive<API.SpaceUserAddRequest>({
  spaceRole: SPACE_ROLE_ENUM.VIEWER,
})

/** 添加成员 */
const handleSubmit = async () => {
  const res = await addSpaceUserUsingPost({
    spaceId: id as unknown as number,
    ...formData,
  })
  if (res.data.code === 0) {
    message.success('添加成功')
    formData.userId = undefined
    fetchData()
  } else {
    message.error('添加失败,' + res.data.message)
  }
}

/** 修改成员角色 */
const editSpaceRole = async (value: string, record: API.SpaceUserVO) => {
  const res = await editSpaceUserUsingPost({
    id: record.id,
    spaceRole: value,
  })
  if (res.data.code === 0) {
    message.success('修改成功')
  } else {
    message.error('修改失败,' + res.data.message)
    fetchData()
  }
}

/** 移除成员 */
const doDelete = async (memberId?: number) => {
  if (!memberId) {
    return
  }
  const res = await deleteSpaceUserUsingPost({ id: memberId })
  if (res.data.code === 0) {
    message.success('移除成功')
    fetchData()
  } else {
    message.error('移除失败,' + res.data.message)
  }
}
</script>

<style scoped>
.space-user-manage-page {
  max-width: var(--page-mid);
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.page-header h1 {

  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
}

.add-card {
  margin-bottom: 16px;
}

.user-id {
  color: var(--mist);
  font-size: 12px;
}
</style>
