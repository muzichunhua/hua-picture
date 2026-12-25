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
      <a-form-item
        v-if="needCaptcha"
        label="图形验证码"
        name="captchaCode"
        :rules="[{ required: true, message: '连续登录失败,请输入图形验证码' }]"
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
import { onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { LockOutlined, SafetyOutlined, UserOutlined } from '@ant-design/icons-vue'
import { getCaptchaUsingGet, userLoginUsingPost } from '@/api/userController'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const router = useRouter()
const route = useRoute()
const loginUserStore = useLoginUserStore()
const loading = ref(false)
const captchaLoading = ref(false)

// 连续登录失败达到后端阈值(3 次)后显示图形验证码,防密码暴力穷举
const needCaptcha = ref(false)
const captchaImage = ref('')
const captchaId = ref('')

const form = reactive<API.UserLoginRequest>({
  userAccount: '',
  userPassword: '',
  captchaId: '',
  captchaCode: '',
})

/** 获取图形验证码 */
const refreshCaptcha = async () => {
  captchaLoading.value = true
  try {
    const res = await getCaptchaUsingGet()
    if (res.data.code === 0 && res.data.data) {
      captchaId.value = res.data.data.captchaId ?? ''
      form.captchaId = captchaId.value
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

/** 提交登录:成功后回跳来源页或首页 */
const handleSubmit = async () => {
  loading.value = true
  try {
    const res = await userLoginUsingPost({
      userAccount: form.userAccount,
      userPassword: form.userPassword,
      captchaId: needCaptcha.value ? form.captchaId : undefined,
      captchaCode: needCaptcha.value ? form.captchaCode : undefined,
    })
    if (res.data.code === 0 && res.data.data) {
      loginUserStore.setLoginUser(res.data.data)
      message.success('登录成功', 1.5)
      const redirect = route.query.redirect
      router.replace(typeof redirect === 'string' && redirect ? redirect : '/')
    } else {
      // 失败次数达到阈值后,后端要求图形验证码:展示并刷新图形验证码
      const msg = res.data.message || ''
      if (msg.includes('图形验证码') || msg.includes('验证码不能为空')) {
        needCaptcha.value = true
        await refreshCaptcha()
      } else if (needCaptcha.value) {
        // 已展示验证码时,失败后图形验证码已一次性消费,需刷新
        await refreshCaptcha()
      }
      message.error(msg || '登录失败,请检查账号和密码')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  // 若本次会话携带了 need-captcha 标记则预加载验证码(无则首次登录不带验证码)
  refreshCaptcha()
  // 初始只拉取一次,不展示;达到阈值后再展示
  needCaptcha.value = false
})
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

.captcha-row {
  display: flex;
  gap: 8px;
}

.captcha-row .ant-input-affix-wrapper {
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
