import { computed, onMounted, onUnmounted, ref, type Ref } from 'vue'

export type MasonryPicture = {
  id?: number
  picWidth?: number
  picHeight?: number
}

export type MasonryEntry<T> = { item: T; index: number }

/**
 * 两列错落排布:按阅读顺序交替落到左右两列,不做高度找平,
 * 让卡片沿用原图比例自然参差,再由样式给右列一个下沉错位。
 */
export function useMasonryColumns<T extends MasonryPicture>(
  items: Ref<T[]>,
  container: Ref<HTMLElement | null>,
) {
  const columnCount = ref(2)
  let observer: ResizeObserver | undefined

  const updateColumns = () => {
    const width = container.value?.clientWidth ?? window.innerWidth
    columnCount.value = width < 620 ? 1 : 2
  }

  onMounted(() => {
    updateColumns()
    if (typeof ResizeObserver !== 'undefined' && container.value) {
      observer = new ResizeObserver(updateColumns)
      observer.observe(container.value)
    } else {
      window.addEventListener('resize', updateColumns, { passive: true })
    }
  })

  onUnmounted(() => {
    observer?.disconnect()
    window.removeEventListener('resize', updateColumns)
  })

  const columns = computed(() => {
    const buckets: MasonryEntry<T>[][] = Array.from({ length: columnCount.value }, () => [])
    items.value.forEach((item, index) => {
      buckets[index % columnCount.value]!.push({ item, index })
    })
    return buckets
  })

  return { columns, columnCount }
}
