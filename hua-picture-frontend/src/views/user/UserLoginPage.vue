<template>
  <div id="user-login-page">
    <div class="title-area">
      <h2 class="main-title">登录</h2>
      <p class="sub-title">欢迎回到华图</p>
    </div>
    <a-form :model="form" layout="vertical" @finish="handleSubmit">
      <a-form-item
        label="账号"
        name="userAccount"
        :required="false"
        :rules="[{ required: true, message: '请输入账号' }]"
      >
        <a-input v-model:value="form.userAccount" size="large" placeholder="请输入账号">
          <template #prefix><UserOutlined /></template>
        </a-input>
      </a-form-item>
      <a-form-item
        label="密码"
        name="userPassword"
        :required="false"
        :rules="[{ required: true, message: '请输入密码' }]"
      >
        <a-input-password v-model:value="form.userPassword" size="large" placeholder="请输入密码">
          <template #prefix><LockOutlined /></template>
        </a-input-password>
      </a-form-item>
      <a-form-item>
        <a-button type="primary" size="large" block html-type="submit" :loading="loading">
          登录
        </a-button>
      </a-form-item>
    </a-form>
    <div class="switch-row">
      <span>还没有账号?</span>
      <RouterLink to="/user/register">注册一个</RouterLink>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { LockOutlined, UserOutlined } from '@ant-design/icons-vue'
import { userLoginUsingPost } from '@/api/userController'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const router = useRouter()
const route = useRoute()
const loginUserStore = useLoginUserStore()
const loading = ref(false)

const form = reactive<API.UserLoginRequest>({
  userAccount: '',
  userPassword: '',
})

/** 提交登录:成功后回跳来源页或首页 */
const handleSubmit = async () => {
  loading.value = true
  try {
    const res = await userLoginUsingPost(form)
    if (res.data.code === 0 && res.data.data) {
      loginUserStore.setLoginUser(res.data.data)
      message.success('登录成功', 1.5)
      const redirect = route.query.redirect
      router.replace(typeof redirect === 'string' && redirect ? redirect : '/')
    } else {
      message.error(res.data.message || '登录失败,请检查账号和密码')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.title-area {
  text-align: center;
  margin-bottom: 32px;
}

.main-title {
  margin: 0;
  font-family: var(--font-display);
  font-size: 30px;
  letter-spacing: 0.06em;
  color: var(--ink);
}

.sub-title {
  margin: 10px 0 0;
  font-size: 14px;
  color: var(--mist);
}

.switch-row {
  text-align: center;
  font-size: 14px;
  color: var(--mist);
}

.switch-row a {
  color: var(--azure);
  font-weight: 500;
  text-decoration: none;
}

.switch-row a:hover {
  text-decoration: underline;
}
</style>
