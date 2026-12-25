import axios from 'axios'
import { message } from 'ant-design-vue'
import router from '@/router'

// API 基础地址:
// 前后端同域部署(宝塔 Nginx 把 /api 反代到后端),留空即走同源相对路径
// 需要单独指定时,在 .env.production 里配置 VITE_API_BASE_URL
const baseURL = import.meta.env.VITE_API_BASE_URL ?? ''

const myAxios = axios.create({
  baseURL,
  timeout: 10000,
  withCredentials: true,
})

myAxios.interceptors.request.use(
  (config) => {
    // 登录态由 HttpOnly Cookie 自动携带,无需手动挂 token
    return config
  },
  (error) => {
    return Promise.reject(error)
  },
)

myAxios.interceptors.response.use(
  (response) => {
    const { data } = response
    if (data.code === 40100) {
      // 登录接口本身、或已处于登录页时,不提示不跳转
      if (
        !response.config.url?.includes('user/get/login') &&
        !window.location.pathname.includes('user/login')
      ) {
        message.warning('请先登录')
        // 携带当前路径,登录成功后可以跳回来
        router.push(`/user/login?redirect=${encodeURIComponent(window.location.pathname)}`)
      }
    } else if (data.code === 42900) {
      // 搜索被限流:节流提示,避免连续点击刷出一排 toast
      message.warning({
        content: data.message || '搜索太频繁,请稍后再试',
        key: 'rate-limit',
      })
    }
    return response
  },
  (error) => {
    // 后端挂了 / 网络异常:error.response 为空,统一提示(相同 key 只保留一条,避免刷屏)
    if (!error.response) {
      message.error({
        content: '无法连接服务器,请稍后再试',
        key: 'network-error',
      })
    } else if (error.response.status >= 500) {
      message.error({
        content: '服务器开小差了,请稍后再试',
        key: 'server-error',
      })
    }
    return Promise.reject(error)
  },
)

export default myAxios
