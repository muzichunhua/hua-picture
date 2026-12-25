import { computed, onMounted, onUnmounted, ref, type Ref } from 'vue'

const REDUCED_QUERY = '(prefers-reduced-motion: reduce)'

/** 当前系统是否要求减弱动效 */
export const isReducedMotion = (): boolean =>
  typeof window !== 'undefined' && window.matchMedia(REDUCED_QUERY).matches

/** 响应系统「减弱动效」开关 */
export function useReducedMotion(): Ref<boolean> {
  const reduced = ref(isReducedMotion())
  let media: MediaQueryList | undefined
  const onMediaChange = () => {
    reduced.value = !!media?.matches
  }
  onMounted(() => {
    media = window.matchMedia(REDUCED_QUERY)
    onMediaChange()
    media.addEventListener('change', onMediaChange)
  })
  onUnmounted(() => media?.removeEventListener('change', onMediaChange))
  return reduced
}

/** 页面滚动进度 0~1,用 rAF 节流,供顶部墨线进度条使用 */
export function useScrollProgress(): Ref<number> {
  const progress = ref(0)
  let raf = 0
  const update = () => {
    raf = 0
    const max = document.documentElement.scrollHeight - window.innerHeight
    progress.value = max > 0 ? Math.min(1, Math.max(0, window.scrollY / max)) : 0
  }
  const onScroll = () => {
    if (!raf) raf = requestAnimationFrame(update)
  }
  onMounted(() => {
    update()
    window.addEventListener('scroll', onScroll, { passive: true })
    window.addEventListener('resize', onScroll, { passive: true })
  })
  onUnmounted(() => {
    window.removeEventListener('scroll', onScroll)
    window.removeEventListener('resize', onScroll)
    if (raf) cancelAnimationFrame(raf)
  })
  return progress
}

const clamp = (value: number, limit: number) => Math.max(-limit, Math.min(limit, value))

/**
 * 磁吸按钮:事件挂在外层感应区,只位移内层目标元素,避免 rect 反馈抖动。
 * 仅对精细指针(鼠标)生效,触屏与减弱动效自动降级。
 */
export function useMagnetic(strength = 0.22, max = 9) {
  const target = ref<HTMLElement | null>(null)
  const reduced = useReducedMotion()

  const onPointerMove = (event: PointerEvent) => {
    const zone = event.currentTarget as HTMLElement | null
    const node = target.value
    if (!zone || !node || reduced.value || event.pointerType !== 'mouse') {
      return
    }
    const rect = zone.getBoundingClientRect()
    const dx = event.clientX - (rect.left + rect.width / 2)
    const dy = event.clientY - (rect.top + rect.height / 2)
    const x = clamp(dx * strength, max)
    const y = clamp(dy * strength, max)
    node.style.transform = `translate3d(${x.toFixed(2)}px, ${y.toFixed(2)}px, 0)`
  }

  const onPointerLeave = () => {
    if (target.value) {
      target.value.style.transform = ''
    }
  }

  return { target, onPointerMove, onPointerLeave }
}
