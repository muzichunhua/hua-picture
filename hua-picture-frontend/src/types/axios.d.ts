import 'axios'

declare module 'axios' {
  export interface AxiosRequestConfig {
    /**
     * openapi2ts 生成表单请求时附带的自定义标记字段,
     * 非 axios 官方属性,仅用于消除生成代码的类型报错。
     */
    requestType?: string
  }
}
