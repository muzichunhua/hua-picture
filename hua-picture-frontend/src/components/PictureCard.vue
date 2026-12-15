<template>
  <!-- 画作卡片:白纸装裱 + 名称落款,点击进入详情 -->
  <article class="picture-card" @click="goDetail">
    <div class="picture-mat">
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
    <div class="picture-meta">
      <h3 class="picture-name">{{ picture.name || '未命名' }}</h3>
      <div class="picture-author">
        <a-avatar :size="20" :src="picture.user?.userAvatar">{{ avatarText }}</a-avatar>
        <span>{{ authorName }}</span>
      </div>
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

/** 头像兜底文字:取作者名首字符 */
const avatarText = computed(() => {
  const name = authorName.value
  return name !== '佚名' ? name.slice(0, 1) : '华'
})

const goDetail = () => {
  router.push(`/picture/${props.picture.id}`)
}
</script>

<style scoped>
.picture-card {
  break-inside: avoid;
  margin-bottom: 16px;
  cursor: pointer;
}

/* 装裱:白纸 + 细线描边,四周留出绢边 */
.picture-mat {
  position: relative;
  padding: 8px;
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 6px;
  transition: border-color 0.25s ease;
}

/* 未过审角标:落在画面右上角 */
.review-badge {
  position: absolute;
  top: 16px;
  right: 16px;
  padding: 2px 10px;
  font-size: 12px;
  color: #fff;
  background: var(--ochre);
  border-radius: 980px;
}

.review-badge.rejected {
  background: var(--seal);
}

.picture-card:hover .picture-mat {
  border-color: var(--azure);
}

.picture-img {
  display: block;
  width: 100%;
  height: auto;
  border-radius: 2px;
  background: var(--silk);
}

.picture-meta {
  padding: 10px 4px 0;
}

/* 画作名:宋体题签 */
.picture-name {
  margin: 0;
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 500;
  letter-spacing: 0.02em;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.picture-author {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 6px;
  font-size: 12px;
  color: var(--mist);
  overflow: hidden;
}

.picture-author span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
