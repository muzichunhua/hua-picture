<template>
  <!-- 画作卡片:等比裁切的画心 + 题签,点击进入详情 -->
  <article
    ref="cardEl"
    class="picture-card"
    :class="{
      'reveal-ready': revealDelay !== undefined,
      'is-visible': visible,
      'is-masonry': masonry,
      [VARIANT_CLASS[props.revealVariant % VARIANT_CLASS.length] ?? 'reveal-clip']:
        revealDelay !== undefined,
    }"
    @pointermove="onPointerMove"
    @click="goDetail"
  >
    <div
      class="picture-mat"
      :style="revealDelay !== undefined ? { '--reveal-delay': `${revealDelay}ms` } : undefined"
    >
      <div class="picture-frame" :style="frameStyle">
        <img
          class="picture-img"
          :class="{ 'is-loaded': imgLoaded }"
          :src="cardSrc"
          :alt="picture.name"
          loading="lazy"
          @load="imgLoaded = true"
          @error="handleImgError"
        />
        <!-- 未过审状态角标:待审核(赭石)/ 已拒绝(印泥红),悬停看说明 -->
        <a-tooltip
          :title="
            picture.reviewStatus === 2
              ? picture.reviewMessage || '已被拒绝'
              : '审核通过后才会在发现页展示'
          "
        >
          <span
            v-if="picture.reviewStatus !== undefined && picture.reviewStatus !== 1"
            class="review-badge"
            :class="{ rejected: picture.reviewStatus === 2 }"
          >
            {{ picture.reviewStatus === 2 ? '已拒绝' : '待审核' }}
          </span>
        </a-tooltip>
      </div>
      <!-- 装裱边掠光:悬停时一道淡青光沿纸面划过 -->
      <span class="mat-sheen" aria-hidden="true" />
      <!-- 卡片追光:指针附近亮起一圈柔光 -->
      <span ref="haloEl" class="cursor-halo" aria-hidden="true" />
    </div>
    <div class="picture-meta">
      <h3 class="picture-name">{{ picture.name || '未命名' }}</h3>
      <p class="picture-sub">{{ subtitle }}</p>
      <div class="picture-interact" @click.stop>
        <button
          type="button"
          class="interact-btn"
          :class="{ active: isLiked }"
          :title="isLiked ? '取消点赞' : '点赞'"
          :disabled="interactBusy"
          @click="toggleInteract(1)"
        >
          <HeartFilled v-if="isLiked" />
          <HeartOutlined v-else />
          <span>{{ likeCount }}</span>
        </button>
        <button
          type="button"
          class="interact-btn favorite"
          :class="{ active: isFavorited }"
          :title="isFavorited ? '取消收藏' : '收藏'"
          :disabled="interactBusy"
          @click="toggleInteract(2)"
        >
          <StarFilled v-if="isFavorited" />
          <StarOutlined v-else />
          <span>{{ favoriteCount }}</span>
        </button>
      </div>
    </div>
  </article>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { HeartFilled, HeartOutlined, StarFilled, StarOutlined } from '@ant-design/icons-vue'
import { message } from 'ant-design-vue'
import { togglePictureInteractUsingPost } from '@/api/pictureController'
import { toThumbUrl } from '@/utils/format'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const props = withDefaults(
  defineProps<{
    picture: API.PictureVO
    /** 入视口交错显现延迟(ms) */
    revealDelay?: number
    /** 入场动效变体:0 裁切揭示 / 1 模糊渐显 / 2 错落浮现 */
    revealVariant?: number
    /** 瀑布流模式:按原图宽高比展示,不再裁成 1:1 */
    masonry?: boolean
  }>(),
  { revealDelay: undefined, revealVariant: 0, masonry: false },
)

const VARIANT_CLASS = ['reveal-clip', 'reveal-blur', 'reveal-stagger']

const router = useRouter()
const loginUserStore = useLoginUserStore()
const cardEl = ref<HTMLElement | null>(null)
const haloEl = ref<HTMLElement | null>(null)
const visible = ref(false)
const imgLoaded = ref(false)
let observer: IntersectionObserver | undefined

/** 卡片追光:指针靠近时,柔光停在指针旁的边框上,不跟随整页滚动 */
const onPointerMove = (e: PointerEvent) => {
  if (e.pointerType !== 'mouse' || !haloEl.value || !cardEl.value) return
  const rect = cardEl.value.getBoundingClientRect()
  haloEl.value.style.setProperty('--halo-x', `${e.clientX - rect.left}px`)
  haloEl.value.style.setProperty('--halo-y', `${e.clientY - rect.top}px`)
}

onMounted(() => {
  if (props.revealDelay === undefined || typeof IntersectionObserver === 'undefined') {
    visible.value = true
    return
  }
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    visible.value = true
    return
  }
  observer = new IntersectionObserver(
    (entries) => {
      if (entries.some((e) => e.isIntersecting)) {
        visible.value = true
        observer?.disconnect()
      }
    },
    { threshold: 0.06, rootMargin: '0px 0px -16px 0px' },
  )
  if (cardEl.value) {
    observer.observe(cardEl.value)
  } else {
    visible.value = true
  }
})

onUnmounted(() => observer?.disconnect())

/** 瀑布流占位比例:优先用后端记录的真实宽高,未知时用稳妥的 4:5 避免加载抖动 */
const frameStyle = computed(() => {
  if (!props.masonry) return undefined
  const { picWidth, picHeight } = props.picture
  const ratio =
    picWidth && picHeight && picWidth > 0 && picHeight > 0 ? picWidth / picHeight : 0.8
  // 极端长图限制在 1:2.6 ~ 2.2:1,避免单张卡片撑破版面
  const bounded = Math.min(2.2, Math.max(0.38, ratio))
  return { aspectRatio: String(bounded) }
})

/** 卡片用列表缩略图展示(600px webp),加载省流量;老图无缩略图时回退 webp 变体/原图 */
const cardSrc = computed(() => toThumbUrl(props.picture))

/** 缩略图加载失败(老图/处理服务不可用)时,先回退 webp 变体,再回退原图 */
const handleImgError = (e: Event) => {
  const img = e.target as HTMLImageElement
  const webpUrl = props.picture.url
    ? props.picture.url.replace(/\.[^./]+$/, '.webp')
    : ''
  if (img.dataset.fallback === '1' && webpUrl && img.src !== webpUrl) {
    img.dataset.fallback = '2'
    img.src = webpUrl
  } else if (img.dataset.fallback !== '3') {
    img.dataset.fallback = '3'
    img.src = props.picture.url || ''
  }
}

/** 点赞 / 收藏切换(需登录) */
const interactBusy = ref(false)
// 本地覆盖状态与计数:避免直接修改 picture prop
const likedLocal = ref<boolean | undefined>(undefined)
const likeCountLocal = ref<number | undefined>(undefined)
const favoritedLocal = ref<boolean | undefined>(undefined)
const favoriteCountLocal = ref<number | undefined>(undefined)
const isLiked = computed(() => likedLocal.value ?? props.picture.liked ?? false)
const likeCount = computed(() => likeCountLocal.value ?? props.picture.likeCount ?? 0)
const isFavorited = computed(() => favoritedLocal.value ?? props.picture.favorited ?? false)
const favoriteCount = computed(
  () => favoriteCountLocal.value ?? props.picture.favoriteCount ?? 0,
)
const toggleInteract = async (type: 1 | 2) => {
  if (!loginUserStore.loginUser) {
    message.info('登录后才能点赞和收藏')
    router.push({ path: '/user/login', query: { redirect: router.currentRoute.value.fullPath } })
    return
  }
  if (!props.picture.id || interactBusy.value) {
    return
  }
  interactBusy.value = true
  try {
    const res = await togglePictureInteractUsingPost({ pictureId: props.picture.id, type })
    if (res.data.code === 0 && res.data.data) {
      const { active, count } = res.data.data
      if (type === 1) {
        likedLocal.value = !!active
        likeCountLocal.value = count ?? 0
      } else {
        favoritedLocal.value = !!active
        favoriteCountLocal.value = count ?? 0
      }
    } else {
      message.error(res.data.message || '操作失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    interactBusy.value = false
  }
}

/** 作者展示名:用户名或账号,都没有则称"佚名" */
const authorName = computed(
  () => props.picture.user?.userName || props.picture.user?.userAccount || '佚名',
)

/** 落款:作者 · 分类(无分类时只留作者) */
const subtitle = computed(() => {
  const category = props.picture.category
  return category ? `${authorName.value} · ${category}` : authorName.value
})

const goDetail = () => {
  router.push(`/picture/${props.picture.id}`)
}
</script>

<style scoped>
.picture-card {
  cursor: pointer;
  min-width: 0;
}

/* 装裱:纸面 + 细线描边,悬停时描边转青 */
.picture-mat {
  position: relative;
  padding: 6px;
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 4px;
  overflow: hidden;
  transition:
    border-color var(--dur-mid) ease,
    box-shadow var(--dur-mid) ease;
}

.picture-card:hover .picture-mat {
  border-color: var(--azure);
  box-shadow: 0 6px 20px -12px rgba(34, 48, 58, 0.4);
}

/* 掠光:从左到右一次划过,呼应「展卷」 */
.mat-sheen {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0;
  background: linear-gradient(
    105deg,
    transparent 30%,
    rgba(46, 95, 143, 0.09) 48%,
    rgba(255, 255, 255, 0.55) 52%,
    transparent 70%
  );
  transform: translateX(-110%);
}

.picture-card:hover .mat-sheen {
  opacity: 1;
  transform: translateX(110%);
  transition:
    transform 0.85s var(--ease-scroll),
    opacity 0.2s ease;
}

/* 画心:固定 1:1 画框,图片居中铺满,网格因此每张等高 */
.picture-frame {
  position: relative;
  aspect-ratio: 1;
  overflow: hidden;
  background: var(--silk);
  border-radius: 2px;
  box-shadow: inset 0 0 0 1px rgba(34, 48, 58, 0.04);
}

.picture-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.5s ease;
}

.picture-card:hover .picture-img {
  transform: scale(1.03);
}

/* 瀑布流模式:画面保持原图比例,图片以自然宽高填满,高度自然错落 */
.picture-card.is-masonry .picture-frame {
  aspect-ratio: auto;
  min-height: 120px;
}

.picture-card.is-masonry .picture-img {
  display: block;
  width: 100%;
  height: auto;
  opacity: 0;
  transition:
    opacity 0.45s ease,
    transform 0.5s ease;
}

.picture-card.is-masonry .picture-img.is-loaded {
  opacity: 1;
}

.picture-card.is-masonry:hover .picture-img {
  transform: scale(1.02);
}

/* 未过审角标:落在画面右上角 */
.review-badge {
  position: absolute;
  top: 8px;
  right: 8px;
  padding: 2px 10px;
  font-size: 12px;
  color: #fff;
  background: var(--ochre);
  border-radius: 980px;
}

.review-badge.rejected {
  background: var(--seal);
}

.picture-meta {
  padding: 10px 4px 2px;
}

/* 画作名:宋体题签,单行截断 */
.picture-name {
  margin: 0;
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 500;
  letter-spacing: 0.02em;
  line-height: 1.5;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 落款:作者 · 分类,固定单行高度 */
.picture-sub {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--mist);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 点赞 / 收藏:卡片底部小按钮 */
.picture-interact {
  display: flex;
  gap: 12px;
  margin-top: 6px;
}

.interact-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0;
  font-size: 12px;
  color: var(--mist);
  background: transparent;
  border: none;
  cursor: pointer;
  transition: color 0.2s ease;
}

.interact-btn:hover {
  color: var(--azure);
}

.interact-btn.active {
  color: var(--seal);
}

.interact-btn.favorite.active {
  color: var(--ochre);
}

.interact-btn:disabled {
  cursor: wait;
  opacity: 0.6;
}

/* ① 裁切揭示 Clip Reveal:画卷自下而上缓缓展开,画心从 1.06 慢慢回正 */
.reveal-clip {
  transform: translate3d(0, 28px, 0);
}

.reveal-clip .picture-mat {
  clip-path: inset(0 0 100% 0);
}

.reveal-clip .picture-img {
  transform: scale(1.06);
}

.reveal-clip .picture-meta {
  opacity: 0;
  transform: translateY(12px);
}

.reveal-clip.is-visible {
  opacity: 1;
  transform: none;
  transition:
    opacity 1100ms var(--ease-scroll) var(--reveal-delay, 0ms),
    transform 1150ms var(--ease-scroll) var(--reveal-delay, 0ms);
}

.reveal-clip.is-visible .picture-mat {
  clip-path: inset(0 0 0 0);
  transition:
    clip-path 1300ms var(--ease-scroll) var(--reveal-delay, 0ms),
    border-color var(--dur-mid) ease,
    box-shadow var(--dur-mid) ease;
}

.reveal-clip.is-visible .picture-img {
  transform: scale(1);
  transition: transform 1400ms var(--ease-scroll) var(--reveal-delay, 0ms);
}

.reveal-clip.is-visible .picture-meta {
  opacity: 1;
  transform: none;
  transition:
    opacity 900ms var(--ease-scroll) calc(var(--reveal-delay, 0ms) + 280ms),
    transform 900ms var(--ease-scroll) calc(var(--reveal-delay, 0ms) + 280ms);
}

/* ② 模糊渐显 Blur-to-sharp Fade:从柔焦里慢慢对焦出画面 */
.reveal-blur {
  opacity: 0;
  filter: blur(10px);
  transform: translateY(18px);
}

.reveal-blur .picture-meta {
  opacity: 0;
}

.reveal-blur.is-visible {
  opacity: 1;
  filter: blur(0);
  transform: none;
  transition:
    opacity 1200ms var(--ease-scroll) var(--reveal-delay, 0ms),
    filter 1350ms var(--ease-scroll) var(--reveal-delay, 0ms),
    transform 1200ms var(--ease-scroll) var(--reveal-delay, 0ms);
}

.reveal-blur.is-visible .picture-meta {
  opacity: 1;
  transition: opacity 900ms var(--ease-scroll) calc(var(--reveal-delay, 0ms) + 260ms);
}

/* ③ 错落浮现 Stagger:画心先淡入上移,题签晚一拍跟上 */
.reveal-stagger {
  opacity: 0;
}

.reveal-stagger .picture-mat {
  opacity: 0;
  transform: translateY(24px);
}

.reveal-stagger .picture-meta {
  opacity: 0;
  transform: translateY(12px);
}

.reveal-stagger.is-visible {
  opacity: 1;
  transition: opacity 1050ms var(--ease-scroll) var(--reveal-delay, 0ms);
}

.reveal-stagger.is-visible .picture-mat {
  opacity: 1;
  transform: none;
  transition:
    opacity 1150ms var(--ease-scroll) var(--reveal-delay, 0ms),
    transform 1150ms var(--ease-scroll) var(--reveal-delay, 0ms),
    border-color var(--dur-mid) ease,
    box-shadow var(--dur-mid) ease;
}

.reveal-stagger.is-visible .picture-meta {
  opacity: 1;
  transform: none;
  transition:
    opacity 900ms var(--ease-scroll) calc(var(--reveal-delay, 0ms) + 300ms),
    transform 900ms var(--ease-scroll) calc(var(--reveal-delay, 0ms) + 300ms);
}
/* 卡片追光 Card Spotlight:指针停在附近时,边缘亮起一圈石青柔光 */
.cursor-halo {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0;
  background: radial-gradient(
    180px circle at var(--halo-x, 50%) var(--halo-y, 50%),
    rgba(46, 95, 143, 0.13),
    rgba(255, 255, 255, 0.32) 38%,
    transparent 68%
  );
  transition: opacity 220ms var(--ease-scroll);
}

.picture-card:hover .cursor-halo {
  opacity: 1;
}
@media (prefers-reduced-motion: reduce) {
  .picture-mat,
  .picture-img,
  .mat-sheen,
  .reveal-clip,
  .reveal-blur,
  .reveal-stagger,
  .cursor-halo,
  .reveal-ready .picture-mat,
  .reveal-ready .picture-meta {
    transition: none;
    animation: none;
    opacity: 1;
    transform: none;
    clip-path: none;
    filter: none;
  }
  .picture-card.is-masonry .picture-img {
    opacity: 1;
  }

  .picture-card:hover .picture-img {
    transform: none;
  }

  .picture-card:hover .mat-sheen {
    display: none;
  }
}
</style>
