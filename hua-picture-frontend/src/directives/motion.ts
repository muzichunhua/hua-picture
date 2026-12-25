import type { Directive, DirectiveBinding } from 'vue'

type RevealOptions = {
  /** 交错延迟(ms),用于网格卡片按序入场 */
  delay?: number
  /** 入场位移(px) */
  distance?: number
}

const reducedMotion = () =>
  typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches

function apply(el: HTMLElement, binding: DirectiveBinding<RevealOptions | undefined>) {
  if (reducedMotion() || typeof IntersectionObserver === 'undefined') {
    el.style.opacity = ''
    el.style.transform = ''
    return
  }

  const { delay = 0, distance = 14 } = binding.value ?? {}
  el.style.opacity = '0'
  el.style.transform = `translate3d(0, ${distance}px, 0)`
  el.style.transition = 'none'

  const observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue
        observer.disconnect()
        el.style.transition = `opacity 620ms var(--ease-scroll) ${delay}ms, transform 620ms var(--ease-scroll) ${delay}ms`
        el.style.opacity = ''
        el.style.transform = ''
      }
    },
    { threshold: 0.08, rootMargin: '0px 0px -24px 0px' },
  )

  observer.observe(el)
  ;(el as HTMLElement & { __revealObserver?: IntersectionObserver }).__revealObserver = observer
}

/** v-reveal:进入视口时交错显现一次,不随回滚重复播放 */
export const vReveal: Directive<HTMLElement, RevealOptions | undefined> = {
  mounted: apply,
  unmounted(el) {
    ;(el as HTMLElement & { __revealObserver?: IntersectionObserver }).__revealObserver?.disconnect()
  },
}

/**
 * v-pointer-glow:绢面聚光灯,跟踪精细指针位置,作为「光」的隐喻。
 * 触屏、减弱动效、非精细指针不启用。
 */
export const vPointerGlow: Directive<HTMLElement> = {
  mounted(el) {
    if (reducedMotion() || !window.matchMedia('(hover: hover) and (pointer: fine)').matches) {
      return
    }
    el.classList.add('has-pointer-glow', 'has-fluid-glow')
    const onMove = (event: PointerEvent) => {
      if (event.pointerType !== 'mouse') return
      const rect = el.getBoundingClientRect()
      el.style.setProperty('--glow-x', `${event.clientX - rect.left}px`)
      el.style.setProperty('--glow-y', `${event.clientY - rect.top}px`)
      el.style.setProperty('--glow-active', '1')
    }
    const onLeave = () => el.style.setProperty('--glow-active', '0')
    el.addEventListener('pointermove', onMove, { passive: true })
    el.addEventListener('pointerleave', onLeave)
    ;(el as HTMLElement & { __glowCleanup?: () => void }).__glowCleanup = () => {
      el.removeEventListener('pointermove', onMove)
      el.removeEventListener('pointerleave', onLeave)
    }
  },
  unmounted(el) {
    ;(el as HTMLElement & { __glowCleanup?: () => void }).__glowCleanup?.()
  },
}

/** 磁吸按钮 v-magnetic:光标靠近时按钮迎过来,按下微缩,离开弹回;触屏与减弱动效自动降级 */
export const vMagnetic: Directive<HTMLElement> = {
  mounted(el) {
    if (reducedMotion() || !window.matchMedia('(hover: hover) and (pointer: fine)').matches) {
      return
    }
    el.classList.add('has-magnetic')
    let raf = 0
    const onMove = (event: PointerEvent) => {
      if (event.pointerType !== 'mouse') return
      const rect = el.getBoundingClientRect()
      const cx = rect.left + rect.width / 2
      const cy = rect.top + rect.height / 2
      const dx = event.clientX - cx
      const dy = event.clientY - cy
      // 只在靠近按钮 36px 范围内被吸引,位移上限 8px,避免抢占其他控件
      if (Math.hypot(dx, dy) > Math.max(rect.width, rect.height) / 2 + 36) {
        el.style.setProperty('--mag-x', '0px')
        el.style.setProperty('--mag-y', '0px')
        return
      }
      cancelAnimationFrame(raf)
      raf = requestAnimationFrame(() => {
        el.style.setProperty('--mag-x', `${(dx * 0.16).toFixed(1)}px`)
        el.style.setProperty('--mag-y', `${(dy * 0.16).toFixed(1)}px`)
      })
    }
    const onLeave = () => {
      cancelAnimationFrame(raf)
      el.style.setProperty('--mag-x', '0px')
      el.style.setProperty('--mag-y', '0px')
    }
    const onDown = () => el.classList.add('is-pressed')
    const onUp = () => el.classList.remove('is-pressed')
    el.addEventListener('pointermove', onMove, { passive: true })
    el.addEventListener('pointerleave', onLeave)
    el.addEventListener('pointerdown', onDown)
    window.addEventListener('pointerup', onUp)
    ;(el as HTMLElement & { __magCleanup?: () => void }).__magCleanup = () => {
      cancelAnimationFrame(raf)
      el.removeEventListener('pointermove', onMove)
      el.removeEventListener('pointerleave', onLeave)
      el.removeEventListener('pointerdown', onDown)
      window.removeEventListener('pointerup', onUp)
    }
  },
  unmounted(el) {
    ;(el as HTMLElement & { __magCleanup?: () => void }).__magCleanup?.()
  },
}