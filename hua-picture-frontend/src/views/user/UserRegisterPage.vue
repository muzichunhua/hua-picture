<template>
  <div id="user-register-page">
    <div class="title-area">
      <h2 class="main-title">注册</h2>
      <p class="sub-title">从一张好图开始</p>
    </div>
    <a-form :model="form" layout="vertical" @finish="handleSubmit">
      <a-form-item
        label="邮箱"
        name="email"
        :rules="[
          { required: true, message: '请输入邮箱' },
          { pattern: /^[\w.%+-]+@[\w-]+(\.[\w-]+)+$/, message: '邮箱格式不正确' },
        ]"
      >
        <a-input v-model:value="form.email" size="large" placeholder="用于接收验证码邮件">
          <template #prefix><MailOutlined /></template>
        </a-input>
      </a-form-item>
      <a-form-item
        label="图形验证码"
        name="captchaCode"
        :rules="[{ required: true, message: '请输入图形验证码' }]"
      >
        <div class="captcha-row">
          <a-input v-model:value="form.captchaCode" size="large" :maxlength="4" placeholder="图中 4 位验证码">
            <template #prefix><SafetyOutlined /></template>
          </a-input>
          <img
            class="captcha-img"
            :class="{ 'captcha-img--loading': captchaLoading }"
            :src="captchaImage"
            alt="验证码"
            title="看不清?点击刷新"
            @click="refreshCaptcha"
          />
        </div>
      </a-form-item>
      <a-form-item
        label="邮箱验证码"
        name="code"
        :rules="[{ required: true, message: '请输入邮箱验证码' }]"
      >
        <div class="code-row">
          <a-input v-model:value="form.code" size="large" :maxlength="6" placeholder="6 位邮箱验证码">
            <template #prefix><MessageOutlined /></template>
          </a-input>
          <a-button
            size="large"
            class="code-btn"
            :disabled="countdown > 0"
            :loading="sending"
            @click="handleSendCode"
          >
            {{ countdown > 0 ? `${countdown}s 后重发` : '获取验证码' }}
          </a-button>
        </div>
      </a-form-item>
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
          { min: 8, max: 16, message: '密码长度需在 8-16 位之间' },
        ]"
      >
        <a-input-password v-model:value="form.userPassword" size="large" placeholder="8-16 位">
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
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  LockOutlined,
  MailOutlined,
  MessageOutlined,
  SafetyOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'
import {
  getCaptchaUsingGet,
  sendEmailCodeUsingPost,
  userRegisterUsingPost,
} from '@/api/userController'

const router = useRouter()
const loading = ref(false)
const sending = ref(false)
const countdown = ref(0)
const captchaLoading = ref(false)
const captchaImage = ref('')
const captchaId = ref('')
let timer: ReturnType<typeof setInterval> | undefined

// captchaCode 放在 form 里,和表单项 name 对应,红标状态才能正确联动;
// 提交时手动挑字段,不会把 captchaCode 发给注册接口
const form = reactive<API.UserRegisterRequest & { captchaCode?: string }>({
  email: '',
  code: '',
  userAccount: '',
  userPassword: '',
  checkPassword: '',
  captchaCode: '',
})

/** 获取图形验证码(点击图片可刷新) */
const refreshCaptcha = async () => {
  captchaLoading.value = true
  try {
    const res = await getCaptchaUsingGet()
    if (res.data.code === 0 && res.data.data) {
      captchaId.value = res.data.data.captchaId ?? ''
      captchaImage.value = res.data.data.imageBase64 ?? ''
      form.captchaCode = ''
    } else {
      message.error(res.data.message || '验证码获取失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    captchaLoading.value = false
  }
}

onMounted(refreshCaptcha)

/** 点击获取邮箱验证码:先校验邮箱和图形验证码 */
const handleSendCode = async () => {
  if (!/^[\w.%+-]+@[\w-]+(\.[\w-]+)+$/.test(form.email ?? '')) {
    message.warning('请先输入正确的邮箱')
    return
  }
  if (!form.captchaCode?.trim()) {
    message.warning('请先输入图形验证码')
    return
  }
  sending.value = true
  try {
    const res = await sendEmailCodeUsingPost({
      email: form.email,
      captchaId: captchaId.value,
      captchaCode: form.captchaCode,
    })
    if (res.data.code === 0) {
      message.success('验证码已发送,请查收邮件(本地开发请查看后端日志)', 2)
      countdown.value = 60
      timer = setInterval(() => {
        countdown.value--
        if (countdown.value <= 0) {
          clearInterval(timer)
          timer = undefined
        }
      }, 1000)
    } else {
      message.error(res.data.message || '发送失败,请稍后重试')
      // 图形验证码一次性使用,失败后刷新,避免反复报错
      refreshCaptcha()
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    sending.value = false
  }
}

onUnmounted(() => {
  if (timer) {
    clearInterval(timer)
  }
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
    const res = await userRegisterUsingPost({
      userAccount: form.userAccount,
      userPassword: form.userPassword,
      checkPassword: form.checkPassword,
      email: form.email,
      code: form.code,
    })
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

.captcha-row,
.code-row {
  display: flex;
  gap: 8px;
}

.captcha-row .ant-input-affix-wrapper,
.code-row .ant-input-affix-wrapper {
  flex: 1;
}

.captcha-img {
  width: 120px;
  height: 40px;
  border-radius: 6px;
  border: 1px solid var(--line, var(--line));
  cursor: pointer;
  flex-shrink: 0;
  object-fit: cover;
}

.captcha-img--loading {
  opacity: 0.5;
  pointer-events: none;
}

.code-btn {
  flex-shrink: 0;
  min-width: 118px;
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
