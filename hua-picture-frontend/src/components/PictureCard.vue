<template>
  <!-- 画作卡片:等比裁切的画心 + 题签,点击进入详情 -->
  <article class="picture-card" @click="goDetail">
    <div class="picture-mat">
      <div class="picture-frame">
        <img
          class="picture-img"
          :src="cardSrc"
          :alt="picture.name"
          loading="lazy"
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
    </div>
    <div class="picture-meta">
      <h3 class="picture-name">{{ picture.name || '未命名' }}</h3>
      <p class="picture-sub">{{ subtitle }}</p>
    </div>
  </article>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { toDisplayUrl } from '@/utils/format'

const props = defineProps<{
  picture: API.PictureVO
}>()

const router = useRouter()

/** 卡片用云端压缩的 webp 变体展示,加载省流量;老图无变体时回退原图 */
const cardSrc = computed(() => toDisplayUrl(props.picture.url))

/** 缩放图加载失败(老图/处理服务不可用)时,回退原图 */
const handleImgError = (e: Event) => {
  const img = e.target as HTMLImageElement
  if (img.dataset.fallback !== '1') {
    img.dataset.fallback = '1'
    img.src = props.picture.url || ''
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
  padding: 6px;
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 4px;
  transition:
    border-color 0.25s ease,
    box-shadow 0.25s ease;
}

.picture-card:hover .picture-mat {
  border-color: var(--azure);
  box-shadow: 0 6px 20px -12px rgba(34, 48, 58, 0.4);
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

@media (prefers-reduced-motion: reduce) {
  .picture-mat,
  .picture-img {
    transition: none;
  }

  .picture-card:hover .picture-img {
    transform: none;
  }
}
</style>
