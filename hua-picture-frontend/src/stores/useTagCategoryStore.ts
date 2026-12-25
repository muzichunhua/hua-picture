import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { listCategoryUsingGet } from '@/api/categoryController'
import { listTagUsingGet } from '@/api/tagController'

/**
 * 分类与标签字典状态
 * <p>
 * 分类 / 标签由管理员在后台「分类标签」中配置,上传、编辑、筛选等页面统一从这里取选项,
 * 避免每个页面各自请求、各自缓存不一致。
 */
export const useTagCategoryStore = defineStore('tagCategory', () => {
  const categories = ref<API.Category[]>([])
  const tags = ref<API.Tag[]>([])
  const loading = ref(false)
  const loaded = ref(false)
  /** 并发去重:同一时刻多个页面同时请求只发一次网络请求 */
  let pending: Promise<void> | null = null

  /** 分类名称列表(按后端排序) */
  const categoryNames = computed(() =>
    categories.value.map((c) => c.name ?? '').filter((name) => name !== ''),
  )

  /** 标签名称列表(按后端排序) */
  const tagNames = computed(() => tags.value.map((t) => t.name ?? '').filter((name) => name !== ''))

  /**
   * 拉取分类与标签
   * @param force 是否强制刷新(已加载过且非强制时直接复用缓存)
   */
  async function fetch(force = false) {
    if (loaded.value && !force) {
      return
    }
    if (pending) {
      await pending
      if (!force) {
        return
      }
    }
    loading.value = true
    pending = Promise.all([listCategoryUsingGet(), listTagUsingGet()])
      .then(([catRes, tagRes]) => {
        if (catRes.data.code === 0 && catRes.data.data) {
          categories.value = catRes.data.data
        }
        if (tagRes.data.code === 0 && tagRes.data.data) {
          tags.value = tagRes.data.data
        }
        loaded.value = true
      })
      .catch(() => {
        // 网络异常已由 request 拦截器统一提示
      })
      .finally(() => {
        loading.value = false
        pending = null
      })
    return pending
  }

  /** 强制刷新(后台增删改分类 / 标签后调用) */
  async function refresh() {
    return fetch(true)
  }

  /** 清空缓存 */
  function reset() {
    categories.value = []
    tags.value = []
    loaded.value = false
  }

  return {
    categories,
    tags,
    loading,
    loaded,
    categoryNames,
    tagNames,
    fetch,
    refresh,
    reset,
  }
})
