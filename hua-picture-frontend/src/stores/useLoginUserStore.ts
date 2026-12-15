import { ref, computed } from 'vue'
import { defineStore } from 'pinia'
import { message } from 'ant-design-vue'
import router from '@/router'
import {
  getLoginUserUsingGet,
  userLoginUsingPost,
  userLogoutUsingPost,
} from '@/api/userController'

/**
 * 登录用户状态管理
 */
export const useLoginUserStore = defineStore('loginUser', () => {
  const loginUser = ref<API.LoginUserVO | null>(null)

  /** 是否已登录 */
  const isLoggedIn = computed(() => loginUser.value !== null)

  /** 设置登录用户(登录成功或获取到用户信息后调用) */
  function setLoginUser(user: API.LoginUserVO | null) {
    loginUser.value = user
  }

  /** 获取当前登录用户,页面刷新后用于恢复登录态 */
  async function getLoginUser() {
    try {
      const res = await getLoginUserUsingGet()
      if (res.data.code === 0 && res.data.data) {
        setLoginUser(res.data.data)
      }
    } catch {
      // 网络异常已由 request 拦截器统一提示,保持未登录状态
    }
    return loginUser.value
  }

  /** 用户登录,成功返回登录用户信息 */
  async function userLogin(userAccount: string, userPassword: string) {
    try {
      const res = await userLoginUsingPost({ userAccount, userPassword })
      if (res.data.code === 0 && res.data.data) {
        setLoginUser(res.data.data)
        return res.data.data
      }
    } catch {
      // 网络异常已由 request 拦截器统一提示
    }
    return null
  }

  /** 退出登录:调后端接口,清空本地状态,回到首页 */
  async function userLogout() {
    try {
      const res = await userLogoutUsingPost()
      if (res.data.code === 0) {
        setLoginUser(null)
        localStorage.removeItem('token')
        message.success('已退出登录', 1.5)
        router.push('/')
      } else {
        message.error(res.data.message || '退出登录失败')
      }
    } catch {
      // 网络异常已由 request 拦截器统一提示
    }
  }

  return { loginUser, isLoggedIn, setLoginUser, getLoginUser, userLogin, userLogout }
})
