<template>
  <div class="detail">
    <!-- 返回 -->
    <div class="detail-back">
      <a-button type="text" @click="goBack">
        <template #icon><ArrowLeftOutlined /></template>
        返回
      </a-button>
    </div>

    <div v-if="loading" class="detail-loading">
      <a-spin size="large" />
    </div>
    <div v-else-if="picture" class="detail-body">
      <!-- 画卷展示区:白纸装裱,可点击放大 -->
      <div class="picture-stage">
        <a-image
          :src="toDisplayUrl(picture.url)"
          :preview="{ src: picture.url }"
          :alt="picture.name"
          class="stage-img"
        />
        <!-- 登录后可下载原图,同时可以点赞 / 收藏 -->
        <div v-if="loginUserStore.loginUser" class="stage-actions">
          <a-button v-magnetic :loading="downloading" @click="downloadPicture">
            <template #icon><DownloadOutlined /></template>
            下载图片
          </a-button>
          <a-button
            v-magnetic
            :class="{ 'interact-on': picture.liked }"
            :disabled="interactBusy"
            @click="toggleInteract(1)"
          >
            <template #icon>
              <HeartFilled v-if="picture.liked" />
              <HeartOutlined v-else />
            </template>
            {{ picture.liked ? '已点赞' : '点赞' }} {{ picture.likeCount ?? 0 }}
          </a-button>
          <a-button
            v-magnetic
            :class="{ 'interact-on favorite': picture.favorited }"
            :disabled="interactBusy"
            @click="toggleInteract(2)"
          >
            <template #icon>
              <StarFilled v-if="picture.favorited" />
              <StarOutlined v-else />
            </template>
            {{ picture.favorited ? '已收藏' : '收藏' }} {{ picture.favoriteCount ?? 0 }}
          </a-button>
        </div>
      </div>

      <!-- 信息区 -->
      <aside v-pointer-glow class="picture-info">
        <h1 class="picture-title">{{ picture.name || '未命名' }}</h1>
        <div class="picture-author">
          <a-avatar :size="36" :src="picture.user?.userAvatar">{{ authorText }}</a-avatar>
          <div class="author-text">
            <div class="author-name">{{ authorName }}</div>
            <div class="author-profile">{{ authorProfile }}</div>
          </div>
        </div>

        <div
          v-if="
            picture.category ||
            picture.tags?.length ||
            (picture.reviewStatus !== undefined && picture.reviewStatus !== 1)
          "
          class="picture-mark"
        >
          <a-tag v-if="picture.category" color="#2e5f8f">{{ picture.category }}</a-tag>
          <a-tag v-for="t in picture.tags" :key="t">{{ t }}</a-tag>
          <!-- 未过审状态:待审核(赭石)/ 已拒绝(印泥红) -->
          <a-tag
            v-if="picture.reviewStatus !== undefined && picture.reviewStatus !== 1"
            :color="picture.reviewStatus === 2 ? '#a63b2f' : '#b07a4f'"
          >
            {{ picture.reviewStatus === 2 ? '已拒绝' : '待审核' }}
          </a-tag>
        </div>

        <p v-if="picture.reviewStatus === 2 && picture.reviewMessage" class="review-note">
          审核意见:{{ picture.reviewMessage }}
        </p>

        <p v-if="picture.introduction" class="picture-intro">{{ picture.introduction }}</p>

        <!-- 原位展开:题签与详情在同一张绢面内平滑展开,关闭后缩回 -->
        <div class="inplace-expand" :class="{ 'is-open': metaOpen }">
          <div class="inplace-expand-inner">
            <dl class="picture-meta">
              <div class="meta-row">
                <dt>尺寸</dt>
                <dd>{{ picture.picWidth }} × {{ picture.picHeight }}</dd>
              </div>
              <div class="meta-row">
                <dt>格式</dt>
                <dd>{{ picture.picFormat || '-' }}</dd>
              </div>
              <div class="meta-row">
                <dt>大小</dt>
                <dd>{{ formatSize(picture.picSize) }}</dd>
              </div>
              <div class="meta-row">
                <dt>上传时间</dt>
                <dd>{{ formatTime(picture.createTime) }}</dd>
              </div>
              <div v-if="picture.editTime" class="meta-row">
                <dt>最近编辑</dt>
                <dd>{{ formatTime(picture.editTime) }}</dd>
              </div>
            </dl>
          </div>
        </div>
        <button type="button" class="meta-toggle" @click="metaOpen = !metaOpen">
          {{ metaOpen ? '收起画卷参数' : '展开画卷参数' }}
          <DownOutlined :class="{ flipped: metaOpen }" />
        </button>

        <div v-if="canManage" class="picture-actions">
          <a-button @click="router.push(`/picture/${picture.id}/edit`)">
            <template #icon><EditOutlined /></template>
            编辑
          </a-button>
          <a-popconfirm title="确定删除这幅作品吗?" @confirm="doDelete">
            <a-button danger>
              <template #icon><DeleteOutlined /></template>
              删除
            </a-button>
          </a-popconfirm>
        </div>
      </aside>
    </div>
    <div v-else class="empty">
      <div class="empty-mark"><FileImageOutlined /></div>
      <h2 class="empty-title">这幅画不见了</h2>
      <p class="empty-desc">它可能已被删除,去发现页看看别的作品吧。</p>
      <a-button type="primary" @click="router.push('/explore')">去发现</a-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  ArrowLeftOutlined,
  DeleteOutlined,
  DownOutlined,
  DownloadOutlined,
  EditOutlined,
  FileImageOutlined,
  HeartFilled,
  HeartOutlined,
  StarFilled,
  StarOutlined,
} from '@ant-design/icons-vue'
import {
  deletePictureUsingPost,
  getPictureVoByIdUsingGet,
  togglePictureInteractUsingPost,
} from '@/api/pictureController'
import request from '@/request'
import { formatSize, formatTime, toDisplayUrl } from '@/utils/format'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

const picture = ref<API.PictureVO | null>(null)
const loading = ref(false)
const downloading = ref(false)
const interactBusy = ref(false)
const metaOpen = ref(true)

/** 点赞 / 收藏切换:直接更新当前详情数据,给出即时反馈 */
const toggleInteract = async (type: 1 | 2) => {
  if (!picture.value?.id || interactBusy.value) {
    return
  }
  interactBusy.value = true
  try {
    const res = await togglePictureInteractUsingPost({ pictureId: picture.value.id, type })
    if (res.data.code === 0 && res.data.data) {
      const { active, count } = res.data.data
      if (type === 1) {
        picture.value.liked = active
        picture.value.likeCount = count
      } else {
        picture.value.favorited = active
        picture.value.favoriteCount = count
      }
      message.success(active ? (type === 1 ? '已点赞' : '已收藏') : '已取消', 1.2)
    } else {
      message.error(res.data.message || '操作失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    interactBusy.value = false
  }
}

/** id 是雪花 Long,超出 JS 安全整数范围,必须按字符串原样传递(后端按 Long 解析) */
const pictureId = computed(() => String(route.params.id))

/** 当前登录用户是作者本人 */
const isOwner = computed(
  () => !!loginUserStore.loginUser && picture.value?.userId === loginUserStore.loginUser.id,
)

/** 本人或管理员可编辑、删除 */
const canManage = computed(() => isOwner.value || loginUserStore.loginUser?.userRole === 'admin')

const authorName = computed(
  () => picture.value?.user?.userName || picture.value?.user?.userAccount || '佚名',
)

/** 作者简介:没有则展示占位题跋 */
const authorProfile = computed(
  () => picture.value?.user?.userProfile || '这个人很懒,还没有留下题跋',
)

/** 头像兜底文字:取作者名首字符 */
const authorText = computed(() => {
  const name = authorName.value
  return name !== '佚名' ? name.slice(0, 1) : '华'
})

/** 加载图片详情 */
const loadData = async () => {
  loading.value = true
  try {
    // typings 声明为 number,实际按字符串传参(精度原因,见 pictureId 注释)
    const res = await getPictureVoByIdUsingGet({ id: pictureId.value as unknown as number })
    if (res.data.code === 0 && res.data.data) {
      picture.value = res.data.data
    } else {
      picture.value = null
      message.error(res.data.message || '加载图片失败')
    }
  } catch {
    picture.value = null
    // 网络异常已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

/** 删除图片 */
const doDelete = async () => {
  if (!picture.value?.id) {
    return
  }
  try {
    const res = await deletePictureUsingPost({ id: picture.value.id })
    if (res.data.code === 0) {
      message.success('删除成功', 1.5)
      goBack()
    } else {
      message.error(res.data.message || '删除失败')
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  }
}

/** 下载原图:后端按 id 流式返回文件(登录可用),前端转 Blob 触发浏览器下载 */
const downloadPicture = async () => {
  if (!picture.value) {
    return
  }
  downloading.value = true
  try {
    const res = await request.get<Blob>('/api/file/download', {
      params: { id: picture.value.id },
      responseType: 'blob',
    })
    // 后端业务异常会以 JSON 形式返回(HTTP 200),此时不要当成文件下载
    if (res.data.type === 'application/json') {
      const text = JSON.parse(await res.data.text())
      message.error(text.message || '下载失败')
      return
    }
    const blobUrl = URL.createObjectURL(res.data)
    const link = document.createElement('a')
    link.href = blobUrl
    link.download = `${picture.value.name || '图片'}.${picture.value.picFormat || 'jpg'}`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(blobUrl)
    message.success('开始下载', 1.5)
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    downloading.value = false
  }
}

/** 返回来源页面;直接打开本页时回发现页 */
const goBack = () => {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.push('/explore')
  }
}

onMounted(loadData)
</script>

<style scoped>
.detail {
  max-width: var(--page-wide);
  margin: 0 auto;
}

.detail-back {
  margin-bottom: 8px;
}

.detail-loading {
  display: flex;
  justify-content: center;
  padding: 120px 0;
}

/* 画卷与题跋并排 */
.detail-body {
  display: flex;
  align-items: flex-start;
  gap: 24px;
  animation: detail-in 0.5s ease both;
}

/* 展示区:白纸装裱 + 细线描边 */
.picture-stage {
  flex: 1;
  min-width: 0;
  padding: 12px;
  background: var(--panel-bg);
  -webkit-backdrop-filter: blur(12px);
  backdrop-filter: blur(12px);
  border: 1px solid var(--panel-border);
  border-radius: 10px;
  text-align: center;
}

.picture-stage :deep(.ant-image) {
  display: block;
}

.picture-stage :deep(.ant-image-img) {
  display: block;
  max-width: 100%;
  max-height: 72vh;
  margin: 0 auto;
  border-radius: 2px;
  object-fit: contain;
}

/* 下载按钮:居中排在画卷下方 */
.stage-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px;
  margin-top: 16px;
}

/* 详情页互动按钮选中态:点赞用印泥红,收藏用赭石 */
.stage-actions :deep(.interact-on) {
  color: var(--seal);
  border-color: rgba(166, 59, 47, 0.5);
  background: rgba(166, 59, 47, 0.06);
}

.stage-actions :deep(.interact-on.favorite) {
  color: var(--ochre);
  border-color: rgba(176, 122, 79, 0.5);
  background: rgba(176, 122, 79, 0.08);
}

/* 信息区 */
.picture-info {
  flex-shrink: 0;
  width: 340px;
  padding: 20px;
  background: var(--panel-bg);
  -webkit-backdrop-filter: blur(12px);
  backdrop-filter: blur(12px);
  border: 1px solid var(--panel-border);
  border-radius: 10px;
}

.picture-title {
  margin: 0;
  font-family: var(--font-display);
  font-size: 28px;
  font-weight: 600;
  letter-spacing: 0.04em;
  line-height: 1.3;
  color: var(--ink);
  word-break: break-all;
}

.picture-author {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 20px;
}

.author-text {
  min-width: 0;
}

.author-name {
  font-size: 14px;
  font-weight: 500;
  color: var(--ink);
}

.author-profile {
  margin-top: 2px;
  font-size: 12px;
  color: var(--mist);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 240px;
}

/* 分类与标签 */
.picture-mark {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 16px;
}

/* 拒绝原因:印泥红题注 */
.review-note {
  margin: 16px 0 0;
  padding: 10px 14px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--seal);
  background: rgba(166, 59, 47, 0.06);
  border-left: 2px solid var(--seal);
  border-radius: 0 6px 6px 0;
  word-break: break-all;
}

/* 题跋 */
.picture-intro {
  margin: 20px 0 0;
  padding: 12px 16px;
  font-size: 14px;
  line-height: 1.8;
  color: var(--mist);
  background: var(--silk);
  border-left: 2px solid var(--line);
  border-radius: 0 6px 6px 0;
  word-break: break-all;
}

/* 尺寸等信息 */
.picture-meta {
  margin: 16px 0 0;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}

.meta-toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  padding: 5px 14px;
  font-size: 13px;
  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--mist);
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid var(--line);
  border-radius: 980px;
  cursor: pointer;
  transition:
    color 0.22s ease,
    border-color 0.22s ease,
    background-color 0.22s ease;
}

.meta-toggle:hover {
  color: var(--azure);
  border-color: var(--azure);
  background: var(--azure-soft);
}

.meta-toggle .anticon {
  transition: transform 0.3s var(--ease-scroll);
}

.meta-toggle .anticon.flipped {
  transform: rotate(180deg);
}

.meta-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding: 6px 0;
  font-size: 13px;
}

.meta-row dt {
  flex-shrink: 0;
  color: var(--mist);
}

.meta-row dd {
  margin: 0;
  color: var(--ink);
  text-align: right;
}

.picture-actions {
  display: flex;
  gap: 12px;
  margin-top: 24px;
}

.empty {
  padding: 96px 0;
  text-align: center;
  animation: detail-in 0.5s ease both;
}

.empty-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border: 1px solid var(--line);
  border-radius: 50%;
  font-size: 22px;
  color: var(--azure);
}

.empty-title {
  margin: 24px 0 0;
  font-family: var(--font-display);
  font-size: 26px;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.empty-desc {
  margin: 12px 0 28px;
  color: var(--mist);
}

@keyframes detail-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

/* 窄屏:画卷在上,题跋在下 */
@media (max-width: 900px) {
  .detail-body {
    flex-direction: column;
  }

  .picture-info {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .detail-body,
  .empty {
    animation: none;
  }
}
</style>
