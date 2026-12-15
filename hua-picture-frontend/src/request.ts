import axios from 'axios'
import { message } from 'ant-design-vue'
import router from '@/router'

// 区分开发和生产环境
const DEV_BASE_URL = 'http://localhost:8123'
const PROD_BASE_URL = 'http://lyingflatstudio.online'
// http://lyingflatstudio.online/api

const myAxios = axios.create({
  baseURL: DEV_BASE_URL,
  timeout: 10000,
  withCredentials: true,
})

myAxios.interceptors.request.use(
  (config) => {
    // TODO: 在这里挂登录 token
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
