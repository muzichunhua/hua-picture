<template>
  <div class="user-form-page">
    <header class="page-header">
      <h1>{{ editingId ? '编辑用户' : '新增用户' }}</h1>
      <p>{{ editingId ? `账号 ${user?.userAccount || ''}` : '填写信息,创建一个新账号' }}</p>
    </header>

    <a-card v-if="loaded" class="form-card frosted-panel">
      <a-form ref="formRef" :model="formData" layout="vertical">
        <a-form-item
          label="账号"
          name="userAccount"
          :rules="[
            { required: true, message: '请输入账号' },
            { min: 2, max: 16, message: '账号长度需在 2-16 位之间' },
          ]"
        >
          <a-input
            v-model:value="formData.userAccount"
            placeholder="请输入账号"
            :disabled="!!editingId"
          />
          <div v-if="editingId" class="field-tip">账号创建后不可修改</div>
        </a-form-item>
        <a-form-item
          label="用户名"
          name="userName"
          :rules="[{ required: true, message: '请输入用户名' }]"
        >
          <a-input v-model:value="formData.userName" placeholder="请输入用户名" />
        </a-form-item>
        <a-form-item label="头像" name="userAvatar">
          <a-input v-model:value="formData.userAvatar" placeholder="请输入头像 URL" />
        </a-form-item>
        <a-form-item label="简介" name="userProfile">
          <a-textarea v-model:value="formData.userProfile" placeholder="请输入简介" :rows="3" />
        </a-form-item>
        <a-form-item label="角色" name="userRole" :rules="[{ required: true, message: '请选择角色' }]">
          <a-select v-model:value="formData.userRole" placeholder="请选择角色" :disabled="roleLocked">
            <a-select-option value="user">普通用户</a-select-option>
            <a-select-option value="admin">管理员</a-select-option>
          </a-select>
          <div v-if="roleLocked" class="field-tip">
            <LockOutlined />
            管理员角色不可修改
          </div>
        </a-form-item>
      </a-form>

      <div class="form-actions">
        <a-button size="large" @click="goBack">返回</a-button>
        <a-button type="primary" size="large" :loading="saving" @click="handleSubmit">
          {{ editingId ? '保存' : '创建' }}
        </a-button>
      </div>
    </a-card>

    <div v-else-if="loading" class="form-loading">
      <a-spin size="large" />
    </div>
    <div v-else class="empty">
      <div class="empty-mark"><UserOutlined /></div>
      <h2 class="empty-title">找不到这个用户</h2>
      <p class="empty-desc">它可能已被删除,回用户列表看看吧。</p>
      <a-button type="primary" @click="router.push('/admin/userManage')">返回用户管理</a-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import { LockOutlined, UserOutlined } from '@ant-design/icons-vue'
import { getUserByIdUsingGet, userAddUsingPost, userUpdateUsingPost } from '@/api/userController'

const route = useRoute()
const router = useRouter()

/** 编辑模式:query 带用户 id(id 是雪花 Long,按字符串原样传递) */
const editingId = computed(() => (route.query.id ? String(route.query.id) : undefined))

/** 编辑模式下被编辑的用户 */
const user = ref<API.User | null>(null)
const loading = ref(false)
/** 加载完成(新增模式直接完成;编辑模式拿到用户数据后完成) */
const loaded = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

const formData = reactive({
  userAccount: '',
  userName: '',
  userAvatar: '',
  userProfile: '',
  userRole: 'user',
})

/** 编辑管理员(含自己)时角色锁定,不可修改 */
const roleLocked = computed(() => !!editingId.value && user.value?.userRole === 'admin')

const loadData = async () => {
  if (!editingId.value) {
    loaded.value = true
    return
  }
  loading.value = true
  try {
    const res = await getUserByIdUsingGet({ id: editingId.value as unknown as number })
    if (res.data.code === 0 && res.data.data) {
      const u = res.data.data
      user.value = u
      Object.assign(formData, {
        userAccount: u.userAccount ?? '',
        userName: u.userName ?? '',
        userAvatar: u.userAvatar ?? '',
        userProfile: u.userProfile ?? '',
        userRole: u.userRole ?? 'user',
      })
      loaded.value = true
    } else {
      loaded.value = false
      message.error(res.data.message || '加载用户失败')
    }
  } catch {
    loaded.value = false
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

/** 保存:编辑走更新接口,新增走添加接口 */
const handleSubmit = async () => {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      const res = await userUpdateUsingPost({
        id: editingId.value as unknown as number,
        userName: formData.userName,
        userAvatar: formData.userAvatar,
        userProfile: formData.userProfile,
        userRole: formData.userRole,
      })
      if (res.data.code !== 0) {
        message.error(res.data.message || '保存失败')
        return
      }
      message.success('保存成功', 1.5)
    } else {
      const res = await userAddUsingPost({
        userAccount: formData.userAccount,
        userName: formData.userName,
        userAvatar: formData.userAvatar,
        userProfile: formData.userProfile,
        userRole: formData.userRole,
      })
      if (res.data.code !== 0) {
        message.error(res.data.message || '新增失败')
        return
      }
      message.success('新增成功', 1.5)
    }
    router.push('/admin/userManage')
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    saving.value = false
  }
}

/** 返回用户管理页 */
const goBack = () => {
  router.push('/admin/userManage')
}

onMounted(loadData)
</script>

<style scoped>
.user-form-page {
  max-width: var(--page-narrow);
  margin: 0 auto;
  /* 整页只保留一个入场动画 */
  animation: form-in 0.5s ease both;
}

.page-header {
  margin-bottom: 24px;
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

.form-card :deep(.ant-card-body) {
  padding: 32px;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 24px;
}

.field-tip {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 6px;
  font-size: 12px;
  color: var(--mist);
}

.form-loading {
  display: flex;
  justify-content: center;
  padding: 120px 0;
}

.empty {
  padding: 96px 0;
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

@keyframes form-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .user-form-page {
    animation: none;
  }
}
</style>
