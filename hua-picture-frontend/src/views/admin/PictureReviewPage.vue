<template>
  <div class="review-page">
    <header class="page-header">
      <h1>审核图片</h1>
      <p>{{ picture ? picture.name : '' }}</p>
    </header>

    <a-card v-if="picture" class="review-card frosted-panel">
      <!-- 画作小样 -->
      <div class="picture-sample">
        <a-image
          class="sample-img"
          :src="toThumbUrl({ url: picture.url })"
          :preview="{ src: picture.url }"
          :fallback="picture.url"
          :alt="picture.name"
          :height="140"
        />
        <div class="sample-meta">
          <div class="sample-name">{{ picture.name || '未命名' }}</div>
          <div class="sample-size">
            {{ picture.picWidth }} × {{ picture.picHeight }} · {{ formatSize(picture.picSize) }}
          </div>
          <div class="sample-status">
            <a-tag :color="statusTag(picture).color">{{ statusTag(picture).text }}</a-tag>
            <span class="sample-owner">上传者 ID {{ picture.userId }}</span>
          </div>
        </div>
      </div>

      <!-- 简介(题跋):审核时需要查看 -->
      <p v-if="picture.introduction" class="picture-intro">{{ picture.introduction }}</p>
      <p v-else class="no-intro">该图片还没有简介</p>

      <div class="divider"></div>

      <a-form layout="vertical">
        <a-form-item label="审核状态">
          <a-radio-group v-model:value="reviewStatus">
            <a-radio :value="1" :disabled="picture.reviewStatus === 1">通过</a-radio>
            <a-radio :value="2" :disabled="picture.reviewStatus === 2">拒绝</a-radio>
          </a-radio-group>
          <div class="field-tip">待审核状态不能重新设置,只能改为通过或拒绝</div>
        </a-form-item>
        <a-form-item label="审核备注(可选)">
          <a-textarea
            v-model:value="reviewMessage"
            :rows="3"
            :maxlength="512"
            placeholder="如拒绝原因,会展示给作者"
          />
        </a-form-item>
      </a-form>

      <div class="review-actions">
        <a-button size="large" @click="goBack">返回</a-button>
        <a-button type="primary" size="large" :loading="saving" @click="handleSubmit">
          提交审核
        </a-button>
      </div>
    </a-card>

    <div v-else-if="loading" class="review-loading">
      <a-spin size="large" />
    </div>
    <div v-else class="empty">
      <div class="empty-mark"><FileImageOutlined /></div>
      <h2 class="empty-title">这幅画不见了</h2>
      <p class="empty-desc">它可能已被删除,回图片列表看看吧。</p>
      <a-button type="primary" @click="router.push('/admin/pictureManage')">返回图片管理</a-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { FileImageOutlined } from '@ant-design/icons-vue'
import { doPictureReviewUsingPost, getPictureByIdUsingGet } from '@/api/pictureController'
import { formatSize, toThumbUrl } from '@/utils/format'

const route = useRoute()
const router = useRouter()

/** id 是雪花 Long,超 JS 安全整数,必须按字符串原样传递(后端按 Long 解析) */
const pictureId = computed(() => String(route.params.id))

const picture = ref<API.Picture | null>(null)
const loading = ref(false)
const saving = ref(false)

/** 选中的新审核状态:1 通过 / 2 拒绝,默认与当前状态不同 */
const reviewStatus = ref<number>(1)
const reviewMessage = ref('')

/** 审核状态展示:颜色对应赭石(待审核)/石绿(通过)/印泥红(拒绝) */
const statusTag = (p: API.Picture) => {
  if (p.reviewStatus === 1) {
    return { text: '通过', color: '#3e8e6e' }
  }
  if (p.reviewStatus === 2) {
    return { text: '拒绝', color: '#a63b2f' }
  }
  return { text: '待审核', color: '#b07a4f' }
}

/** 加载图片(管理员接口,含审核信息) */
const loadData = async () => {
  loading.value = true
  try {
    const res = await getPictureByIdUsingGet({ id: pictureId.value as unknown as number })
    if (res.data.code === 0 && res.data.data) {
      const p = res.data.data
      picture.value = p
      // 默认选中与当前状态不同的选项:待审核默认通过,已通过默认改拒绝,已拒绝默认改通过
      reviewStatus.value = p.reviewStatus === 1 ? 2 : 1
      reviewMessage.value = p.reviewMessage ?? ''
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

/** 提交审核结果 */
const handleSubmit = async () => {
  if (!picture.value?.id) {
    return
  }
  saving.value = true
  try {
    const res = await doPictureReviewUsingPost({
      id: picture.value.id,
      reviewStatus: reviewStatus.value,
      reviewMessage: reviewMessage.value.trim() || undefined,
    })
    if (res.data.code !== 0) {
      message.error(res.data.message || '审核失败')
      return
    }
    message.success('审核已提交', 1.5)
    router.push('/admin/pictureManage')
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    saving.value = false
  }
}

/** 返回图片管理页 */
const goBack = () => {
  router.push('/admin/pictureManage')
}

onMounted(loadData)
</script>

<style scoped>
.review-page {
  max-width: var(--page-form);
  margin: 0 auto;
  /* 整页只保留一个入场动画 */
  animation: review-in 0.5s ease both;
}

.page-header {
  margin-bottom: 24px;
  text-align: center;
}

.page-header h1 {
  margin: 0;
  font-family: var(--font-display);
  font-size: 28px;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.page-header p {
  margin: 8px 0 0;
  color: var(--mist);
}

.review-card :deep(.ant-card-body) {
  padding: 32px;
}

/* 画作小样:白纸装裱 */
.picture-sample {
  display: flex;
  align-items: center;
  gap: 16px;
}

.sample-img :deep(img) {
  object-fit: cover;
  border-radius: 4px;
}

.sample-meta {
  min-width: 0;
}

.sample-name {
  font-family: var(--font-display);
  font-size: 18px;
  letter-spacing: 0.02em;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sample-size {
  margin-top: 6px;
  font-size: 13px;
  color: var(--mist);
}

.sample-status {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 10px;
}

.sample-owner {
  font-size: 13px;
  color: var(--mist);
}

/* 简介:题跋样式,绢底 + 细线侧边 */
.picture-intro {
  margin: 16px 0 0;
  padding: 12px 16px;
  font-size: 14px;
  line-height: 1.8;
  color: var(--mist);
  background: var(--silk);
  border-left: 2px solid var(--line);
  border-radius: 0 6px 6px 0;
  word-break: break-all;
}

.no-intro {
  margin: 16px 0 0;
  font-size: 13px;
  color: var(--mist);
}

.divider {
  height: 1px;
  background: var(--line);
  margin: 24px 0;
}

.field-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--mist);
}

.review-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 24px;
}

.review-loading {
  display: flex;
  justify-content: center;
  padding: 120px 0;
}

.empty {
  padding: 96px 0;
  text-align: center;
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

@keyframes review-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .review-page {
    animation: none;
  }
}
</style>
