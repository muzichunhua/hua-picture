<template>
  <div id="user-profile-page">
    <header class="page-header">
      <h1>个人中心</h1>
      <p>编辑你的落款与题跋</p>
    </header>

    <a-card class="profile-card frosted-panel">
      <!-- 名款区:印章头像 + 姓名 + 账号,随表单实时更新 -->
      <div class="signature">
        <div class="seal" :class="{ 'seal-empty': !formData.userAvatar }">
          <img v-if="formData.userAvatar" :src="formData.userAvatar" alt="头像" />
          <span v-else>{{ sealText }}</span>
        </div>
        <div class="signature-text">
          <div class="signature-name">{{ formData.userName || '未署名' }}</div>
          <div class="signature-account">账号 {{ loginUserStore.loginUser?.userAccount }}</div>
        </div>
        <a-tag v-if="loginUserStore.loginUser?.userRole === 'admin'" class="role-tag">
          管理员
        </a-tag>
      </div>

      <div class="divider"></div>

      <div class="profile-form">
        <a-form :model="formData" layout="vertical" @finish="handleSubmit">
          <a-form-item label="头像" name="userAvatar">
            <a-input
              v-model:value="formData.userAvatar"
              allow-clear
              placeholder="输入头像图片 URL"
            />
            <div class="field-tip">你的头像,就是你在华图的印章</div>
          </a-form-item>
          <a-form-item
            label="用户名"
            name="userName"
            :required="false"
            :rules="[{ required: true, message: '请输入用户名' }]"
          >
            <a-input v-model:value="formData.userName" placeholder="请输入用户名" />
          </a-form-item>
          <a-form-item label="简介" name="userProfile">
            <a-textarea
              v-model:value="formData.userProfile"
              placeholder="写几句话,如画卷上的题跋"
              :rows="4"
            />
          </a-form-item>
          <a-form-item class="submit-item">
            <a-button type="primary" html-type="submit" :loading="saving">保存</a-button>
          </a-form-item>
        </a-form>
      </div>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import { userUpdateUsingPost } from '@/api/userController'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const loginUserStore = useLoginUserStore()
const saving = ref(false)

// 路由守卫已保证进入本页时登录态已恢复,这里直接回填
const formData = reactive({
  userName: loginUserStore.loginUser?.userName ?? '',
  userAvatar: loginUserStore.loginUser?.userAvatar ?? '',
  userProfile: loginUserStore.loginUser?.userProfile ?? '',
})

/** 印章兜底字:取用户名或账号首字符,如名章上的刻字 */
const sealText = computed(() => {
  const name = formData.userName || loginUserStore.loginUser?.userAccount
  return name ? name.slice(0, 1) : '华'
})

/** 保存个人资料:成功后刷新登录态,让页头昵称头像同步 */
const handleSubmit = async () => {
  const user = loginUserStore.loginUser
  if (!user?.id) {
    message.error('登录状态已失效,请重新登录')
    return
  }
  saving.value = true
  try {
    const res = await userUpdateUsingPost({
      id: user.id,
      userName: formData.userName,
      userAvatar: formData.userAvatar,
      userProfile: formData.userProfile,
    })
    if (res.data.code === 0) {
      message.success('保存成功', 1.5)
      await loginUserStore.getLoginUser()
    } else {
      message.error(res.data.message || '保存失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.page-header {
  margin-bottom: 28px;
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

.profile-card {
  max-width: var(--page-narrow);
  margin: 0 auto;
  animation: profile-in 0.5s ease both;
}

/* 卡片内边距交给名款区和表单区自己控制 */
.profile-card :deep(.ant-card-body) {
  padding: 0;
}

/* 名款区:印章落在绢底上,居中式题款构图 */
.signature {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 32px 32px 28px;
  text-align: center;
  background: var(--silk);
  border-radius: 8px 8px 0 0;
}

.seal {
  flex-shrink: 0;
  width: 72px;
  height: 72px;
  border: 2px solid var(--seal);
  border-radius: 6px;
  overflow: hidden;
  background: var(--silk);
}

.seal img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

/* 无头像时:宋体首字如刻印 */
.seal-empty {
  display: flex;
  align-items: center;
  justify-content: center;
}

.seal-empty span {
  font-family: var(--font-display);
  font-size: 34px;
  color: var(--seal);
}

.signature-name {
  max-width: 100%;
  font-family: var(--font-display);
  font-size: 22px;
  letter-spacing: 0.02em;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.signature-account {
  margin-top: -4px;
  font-size: 13px;
  color: var(--mist);
}

.role-tag {
  position: absolute;
  top: 20px;
  right: 24px;
}

.divider {
  height: 1px;
  background: var(--line);
}

/* 表单区:标签用黛色,输入框描线对齐绢线 */
.profile-form {
  padding: 28px 32px 32px;
}

.profile-form :deep(.ant-form-item-label > label) {
  color: var(--mist);
  font-size: 13px;
}

.profile-form :deep(.ant-input),
.profile-form :deep(.ant-input-affix-wrapper),
.profile-form :deep(.ant-input-textarea) {
  border-color: var(--line);
}

.field-tip {
  margin-top: 4px;
  font-size: 12px;
  color: var(--mist);
}

.submit-item {
  margin-bottom: 0;
}

@keyframes profile-in {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* 窄屏:名款区更紧凑 */
@media (max-width: 480px) {
  .signature {
    padding: 20px;
  }

  .seal {
    width: 56px;
    height: 56px;
  }

  .seal-empty span {
    font-size: 26px;
  }

  .signature-name {
    font-size: 18px;
  }

  .profile-form {
    padding: 20px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .profile-card {
    animation: none;
  }
}
</style>
