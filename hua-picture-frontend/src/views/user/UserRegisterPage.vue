<template>
  <div id="user-register-page">
    <div class="title-area">
      <h2 class="main-title">注册</h2>
      <p class="sub-title">从一张好图开始</p>
    </div>
    <a-form :model="form" layout="vertical" @finish="handleSubmit">
      <a-form-item
        label="账号"
        name="userAccount"
        :required="false"
        :rules="[
          { required: true, message: '请输入账号' },
          { min: 2, max: 16, message: '账号长度需在 2-16 位之间' },
        ]"
      >
        <a-input v-model:value="form.userAccount" size="large" placeholder="2-16 位,登录时使用">
          <template #prefix><UserOutlined /></template>
        </a-input>
      </a-form-item>
      <a-form-item
        label="密码"
        name="userPassword"
        :required="false"
        :rules="[
          { required: true, message: '请输入密码' },
          { min: 8, message: '密码长度不能小于 8 位' },
        ]"
      >
        <a-input-password v-model:value="form.userPassword" size="large" placeholder="不少于 8 位">
          <template #prefix><LockOutlined /></template>
        </a-input-password>
      </a-form-item>
      <a-form-item
        label="确认密码"
        name="checkPassword"
        :rules="[{ validator: validateCheckPassword, trigger: 'blur' }]"
      >
        <a-input-password v-model:value="form.checkPassword" size="large" placeholder="再输入一次密码">
          <template #prefix><LockOutlined /></template>
        </a-input-password>
      </a-form-item>
      <a-form-item>
        <a-button type="primary" size="large" block html-type="submit" :loading="loading">
          注册
        </a-button>
      </a-form-item>
    </a-form>
    <p class="agreement">注册即表示同意遵守社区规范</p>
    <div class="switch-row">
      <span>已有账号?</span>
      <RouterLink to="/user/login">直接登录</RouterLink>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { LockOutlined, UserOutlined } from '@ant-design/icons-vue'
import { userRegisterUsingPost } from '@/api/userController'

const router = useRouter()
const loading = ref(false)

const form = reactive<API.UserRegisterRequest>({
  userAccount: '',
  userPassword: '',
  checkPassword: '',
})

/** 校验两次输入的密码是否一致 */
const validateCheckPassword = async (_rule: unknown, value: string) => {
  if (!value) {
    return Promise.reject('请再次输入密码')
  }
  if (value !== form.userPassword) {
    return Promise.reject('两次输入的密码不一致')
  }
  return Promise.resolve()
}

/** 提交注册:成功后跳转登录页 */
const handleSubmit = async () => {
  loading.value = true
  try {
    const res = await userRegisterUsingPost(form)
    if (res.data.code === 0) {
      message.success('注册成功,请登录', 1.5)
      router.push('/user/login')
    } else {
      message.error(res.data.message || '注册失败,请稍后重试')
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

.agreement {
  text-align: center;
  font-size: 12px;
  color: var(--mist);
  margin: -4px 0 16px;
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
