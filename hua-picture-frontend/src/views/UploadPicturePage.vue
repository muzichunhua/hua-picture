<template>
  <div class="upload-page">
    <header class="page-header">
      <h1>{{ pictureId ? '更换图片' : '上传作品' }}</h1>
      <p v-if="pictureId">
        只更换图片文件{{ replacingName ? `,《${replacingName}》的名称与标签保持不变` : ',名称与标签保持不变' }}
      </p>
      <p v-else-if="spaceId">
        上传到空间{{ spaceName ? `「${spaceName}」` : '' }} · 空间成员共享可见
      </p>
      <p v-else>
        {{
          isAdmin
            ? '挂上新画,与同好分享 · 可一次拖入多幅,单张不超过 2M'
            : '挂上新画,与同好分享 · 审核通过后才会公开,可一次拖入多幅,单张不超过 2M'
        }}
      </p>
    </header>

    <a-card class="upload-card">
      <!--
        换图模式只能选一张(替换的是同一幅画的文件);
        新上传模式支持多选,拖进来的每张图都进入队列。
      -->
      <a-upload-dragger
        :show-upload-list="false"
        :multiple="!pictureId"
        :before-upload="beforeUpload"
        accept=".jpg,.jpeg,.png,.webp"
      >
        <p class="ant-upload-drag-icon"><CloudUploadOutlined /></p>
        <p class="ant-upload-text">{{ pictureId ? '点击或拖拽图片到此处' : '点击或拖拽图片到此处,可多选' }}</p>
        <p class="ant-upload-hint">支持 jpg / jpeg / png / webp,单张不超过 2M</p>
      </a-upload-dragger>

      <!--
        新上传:元信息表单保持单份
        这里是刻意的取舍:每张图单独填分类/标签会让批量变成负担,
        所以表单值统一作用于本批所有图,单张差异交给 AI 旁批逐个补齐。
      -->
      <template v-if="!pictureId">
        <div class="divider"></div>
        <a-form class="upload-form" :model="formData" layout="vertical">
          <a-form-item label="分类(作用于本批所有图)" name="category">
            <a-select v-model:value="formData.category" allow-clear placeholder="选择分类(可留空)">
              <a-select-option v-for="c in categoryList" :key="c" :value="c">
                {{ c }}
              </a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="标签(作用于本批所有图)" name="tags">
            <a-select
              v-model:value="formData.tags"
              :search-value="tagSearch"
              mode="tags"
              placeholder="输入后按回车或点击空白处添加"
              :options="tagOptions"
              :max-tag-count="6"
              @search="onTagSearch"
              @change="onTagsChange"
              @blur="commitTagSearch"
            />
          </a-form-item>
        </a-form>
      </template>

      <!--
        队列:新上传时列出所有待传/已传的图。
        换图模式只有一个文件,沿用旧的单图预览。
      -->
      <div v-if="!pictureId && tasks.length" class="queue">
        <div class="queue-head">
          <span class="queue-title">本批 {{ tasks.length }} 幅</span>
          <span class="queue-summary">{{ queueSummary }}</span>
        </div>
        <ul class="queue-list">
          <UploadQueueItem
            v-for="task in tasks"
            :key="task.uid"
            :task="task"
            @remove="removeTask"
            @retry="retryTask"
          />
        </ul>
      </div>

      <!-- 换图模式:单文件预览 -->
      <div v-if="pictureId && selectedFile" class="file-preview">
        <img class="file-preview-img" :src="previewUrl" alt="预览" />
        <div class="file-preview-info">
          <div class="file-preview-name">{{ selectedFile.name }}</div>
          <div class="file-preview-size">{{ formatSize(selectedFile.size) }}</div>
        </div>
        <a-button type="text" danger @click="clearFile">
          <template #icon><DeleteOutlined /></template>
        </a-button>
      </div>

      <div class="upload-actions">
        <a-button size="large" @click="goBack">返回</a-button>
        <a-button
          v-if="pictureId"
          type="primary"
          size="large"
          :disabled="!selectedFile"
          :loading="uploading"
          @click="handleSubmit"
        >
          确认更换
        </a-button>
        <a-button
          v-else
          type="primary"
          size="large"
          :disabled="!hasWaiting"
          :loading="running"
          @click="startUpload"
        >
          {{ running ? '上传中…' : uploadButtonText }}
        </a-button>
      </div>

      <!-- 单图上传成功后的旁批(换图/空间模式) -->
      <PictureAiSuggestion
        v-if="uploadedPictureId"
        :picture-id="uploadedPictureId"
        @accepted="onSuggestionAccepted"
      />
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { CloudUploadOutlined, DeleteOutlined } from '@ant-design/icons-vue'
import {
  getPictureVoByIdUsingGet,
  listPictureTagCategoryUsingGet,
  uploadPictureUsingPost,
} from '@/api/pictureController'
import { getSpaceVoByIdUsingGet } from '@/api/spaceController'
import { formatSize } from '@/utils/format'
import { useLoginUserStore } from '@/stores/useLoginUserStore'
import PictureAiSuggestion from '@/components/PictureAiSuggestion.vue'
import UploadQueueItem from '@/components/UploadQueueItem.vue'
import type { UploadTask } from '@/types/upload'

const route = useRoute()
const router = useRouter()

/** 空间上传模式:URL 带 ?spaceId= 时,作品上传到指定空间 */
const spaceId = computed(() => (route.query.spaceId ? String(route.query.spaceId) : undefined))
const spaceName = ref('')
const loginUserStore = useLoginUserStore()

/** 管理员上传自动过审;普通用户需等审核 */
const isAdmin = computed(() => loginUserStore.loginUser?.userRole === 'admin')

/** 换图模式:query 带图片 id。id 是雪花 Long,超 JS 安全整数,必须按字符串原样传递 */
const pictureId = computed(() => (route.query.id ? String(route.query.id) : undefined))

/** 空间上传模式时,获取空间名称用于页头提示 */
const fetchSpaceName = async () => {
  if (!spaceId.value) {
    return
  }
  try {
    const res = await getSpaceVoByIdUsingGet({ id: spaceId.value as unknown as number })
    if (res.data.code === 0 && res.data.data) {
      spaceName.value = res.data.data.spaceName || ''
    }
  } catch {
    // 获取空间名失败不阻塞上传,页头退回通用文案
  }
}

onMounted(fetchSpaceName)

/** 换图模式时原图片名称,用于页头提示 */
const replacingName = ref('')

// ==================== 换图模式:单文件 ====================

const selectedFile = ref<File>()
const previewUrl = ref<string>()
const uploading = ref(false)

/** 单图上传成功后的图片 id(换图/空间模式),用于展示旁批 */
const uploadedPictureId = ref<string>()

// ==================== 新上传模式:队列 ====================

/** 上传队列;每张图一项,各自拥有状态 */
const tasks = ref<UploadTask[]>([])
/** 是否正在跑队列(按钮 loading) */
const running = ref(false)

/**
 * 同时上传的数量上限
 * 为什么限流:并发太多会争抢带宽与后端线程池,反而整体更慢;
 * 2 个并发在本地与一般网络下已经是稳定吞吐。
 */
const CONCURRENCY = 2

/** 队列里还有多少张等着传 */
const hasWaiting = computed(() => tasks.value.some((t) => t.status === 'waiting'))

const uploadButtonText = computed(() => {
  const count = tasks.value.filter((t) => t.status === 'waiting').length
  return count > 0 ? `上传 ${count} 幅` : '上传'
})

/** 队列概览:一句说明本批进度 */
const queueSummary = computed(() => {
  const done = tasks.value.filter((t) => t.status === 'done').length
  const failed = tasks.value.filter((t) => t.status === 'error').length
  const busy = tasks.value.filter((t) => t.status === 'uploading').length
  const waiting = tasks.value.filter((t) => t.status === 'waiting').length
  const parts: string[] = []
  if (done) parts.push(`已挂上 ${done}`)
  if (busy) parts.push(`正在挂 ${busy}`)
  if (waiting) parts.push(`排队 ${waiting}`)
  if (failed) parts.push(`失败 ${failed}`)
  return parts.join(' · ')
})

// ==================== 表单 ====================

/** 新上传时一并填写的元信息(作用于本批所有图) */
const categoryList = ref<string[]>([])
const tagList = ref<string[]>([])
const formData = reactive({
  category: undefined as string | undefined,
  tags: [] as string[],
})

/** 已知标签作为下拉建议,仍可自由输入新标签 */
const tagOptions = computed(() => tagList.value.map((t) => ({ label: t, value: t })))

/** 标签输入框中的未提交文字:按回车或点击空白处时落为标签 */
const tagSearch = ref('')

const onTagSearch = (value: string) => {
  tagSearch.value = value
}

/** 标签值变化(回车落标签、点选项、删除标签)时,清空受控搜索文本 */
const onTagsChange = () => {
  tagSearch.value = ''
}

/** 失焦时把输入中的文字落为标签(去重),不必非得按回车 */
const commitTagSearch = () => {
  const text = tagSearch.value.trim()
  if (text && !formData.tags.includes(text)) {
    formData.tags.push(text)
  }
  tagSearch.value = ''
}

// ==================== 文件校验 ====================

/** 校验规则与后端一致:jpg / jpeg / png / webp,不超过 2M */
const checkFile = (file: File): string | undefined => {
  const suffix = file.name.split('.').pop()?.toLowerCase()
  const allowed = ['jpg', 'jpeg', 'png', 'webp']
  if (!suffix || !allowed.includes(suffix)) {
    return '仅支持 jpg / jpeg / png / webp 格式'
  }
  if (file.size > 2 * 1024 * 1024) {
    return '文件大小不能超过 2M'
  }
  return undefined
}

/**
 * antd 选择文件后的回调
 * 返回 false 阻止 antd 自动上传,文件进我们的队列自行调度。
 */
const beforeUpload = (file: File) => {
  const error = checkFile(file)
  if (error) {
    message.error(`${file.name}:${error}`)
    return false
  }
  if (pictureId.value) {
    // 换图模式:只保留一个文件
    if (previewUrl.value) {
      URL.revokeObjectURL(previewUrl.value)
    }
    selectedFile.value = file
    previewUrl.value = URL.createObjectURL(file)
  } else {
    // 批量模式:排队。同一文件重复拖入只提示一次,避免整批重复计费
    const duplicated = tasks.value.some(
      (t) => t.file.name === file.name && t.file.size === file.size && t.status !== 'error',
    )
    if (duplicated) {
      message.info(`${file.name} 已在队列中`)
      return false
    }
    tasks.value.push({
      uid: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
      file,
      previewUrl: URL.createObjectURL(file),
      status: 'waiting',
    })
  }
  return false
}

const clearFile = () => {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }
  selectedFile.value = undefined
  previewUrl.value = undefined
}

/** 移除队列中的一项:释放预览地址,防止内存泄漏 */
const removeTask = (uid: string) => {
  const removed = tasks.value.find((t) => t.uid === uid)
  if (!removed) return
  tasks.value = tasks.value.filter((t) => t.uid !== uid)
  URL.revokeObjectURL(removed.previewUrl)
}

/** 重试失败的一项:状态回到排队,清掉错误信息 */
const retryTask = (uid: string) => {
  const task = tasks.value.find((t) => t.uid === uid)
  if (!task) return
  task.status = 'waiting'
  task.error = undefined
}

onUnmounted(() => {
  clearFile()
  // 页面离开时释放所有预览地址
  tasks.value.forEach((t) => URL.revokeObjectURL(t.previewUrl))
})

// ==================== 上传执行 ====================

/** 上传单张图,成功则记下 pictureId 供旁批使用 */
const uploadOne = async (task: UploadTask) => {
  task.status = 'uploading'
  task.error = undefined
  try {
    const res = await uploadPictureUsingPost(
      { spaceId: spaceId.value as unknown as number },
      {
        category: formData.category || undefined,
        tags: formData.tags.length ? formData.tags : undefined,
      },
      task.file,
    )
    if (res.data.code !== 0 || !res.data.data) {
      task.status = 'error'
      task.error = res.data.message || '上传失败'
      return
    }
    task.status = 'done'
    task.pictureId = res.data.data.id as unknown as string
  } catch {
    // 网络异常已由 request 拦截器统一提示,这里只落状态
    task.status = 'error'
    task.error = '网络异常,稍后可再试一次'
  }
}

/**
 * 跑队列
 * 用「工作槽」模型:启动 CONCURRENCY 个循环,每个循环不断取下一张排队的图,
 * 直到队列取空。比一次性 Promise.all 更稳,失败一张不影响其余。
 */
const startUpload = async () => {
  if (running.value) return
  running.value = true
  try {
    const worker = async () => {
      for (;;) {
        const next = tasks.value.find((t) => t.status === 'waiting')
        if (!next) return
        await uploadOne(next)
      }
    }
    await Promise.all(Array.from({ length: CONCURRENCY }, worker))
    // 全部结束后统计一次,给出一句结论
    const done = tasks.value.filter((t) => t.status === 'done').length
    const failed = tasks.value.filter((t) => t.status === 'error').length
    if (done && !failed) {
      message.success(`本批 ${done} 幅都已挂上`, 2)
    } else if (done || failed) {
      message.warning(`已挂上 ${done} 幅,${failed} 幅没能挂上`, 3)
    }
    // 空间模式下整批完成后回空间页(与单张行为一致)
    if (spaceId.value && done && !failed) {
      router.push(`/space/${spaceId.value}`)
    }
  } finally {
    running.value = false
  }
}

/**
 * 换图模式提交
 * 仅替换文件,元信息不变,所以走独立分支。
 */
const handleSubmit = async () => {
  if (!selectedFile.value) {
    message.warning('请先选择图片')
    return
  }
  uploading.value = true
  try {
    const res = await uploadPictureUsingPost(
      { id: pictureId.value as unknown as number },
      {},
      selectedFile.value,
    )
    if (res.data.code !== 0) {
      message.error(res.data.message || '上传失败')
      return
    }
    message.success('图片已更换', 1.5)
    router.push('/admin/pictureManage')
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    uploading.value = false
  }
}

/**
 * 用户采纳了 AI 建议
 * 建议已写进后端,这里给出下一步动作的提示即可,不需要重新拉表单
 */
const onSuggestionAccepted = () => {
  message.success('建议已写进画作', 1.5)
}

/** 返回:换图模式固定回图片管理页;新上传回来源页面,直接打开本页时回作品页 */
const goBack = () => {
  if (pictureId.value) {
    router.push('/admin/pictureManage')
    return
  }
  if (window.history.state?.back) {
    router.back()
  } else {
    router.push('/gallery')
  }
}

onMounted(async () => {
  // 分类与标签选项
  try {
    const res = await listPictureTagCategoryUsingGet()
    if (res.data.code === 0 && res.data.data) {
      categoryList.value = res.data.data.categoryList ?? []
      tagList.value = res.data.data.tagList ?? []
    }
  } catch {
    // 网络异常已由 request 拦截器统一提示
  }
  // 换图模式:取原图名称用于页头提示
  if (pictureId.value) {
    try {
      const res = await getPictureVoByIdUsingGet({
        id: pictureId.value as unknown as number,
      })
      if (res.data.code === 0 && res.data.data) {
        replacingName.value = res.data.data.name || ''
      }
    } catch {
      // 网络异常已由 request 拦截器统一提示
    }
  }
})
</script>

<style scoped>
.upload-page {
  max-width: 720px;
  margin: 0 auto;
  /* 整页只保留一个入场动画 */
  animation: upload-in 0.5s ease both;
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

.upload-card :deep(.ant-card-body) {
  padding: 32px;
}

/* 拖拽区:描线对齐绢线 */
.upload-card :deep(.ant-upload-drag) {
  border-color: var(--line);
  background: var(--silk);
}

.upload-card :deep(.ant-upload-drag:hover) {
  border-color: var(--azure);
}

.upload-card :deep(.ant-upload-drag-icon .anticon) {
  color: var(--azure);
}

/* 队列:一段连续的行,不加卡片 */
.queue {
  margin-top: 20px;
}

.queue-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 6px;
  border-bottom: 1px solid var(--line);
}

.queue-title {
  font-family: var(--font-display);
  font-size: 14px;
  color: var(--ink);
}

.queue-summary {
  font-size: 12px;
  color: var(--mist);
}

.queue-list {
  margin: 0;
  padding: 0;
}

/* 换图模式的单文件预览 */
.file-preview {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  padding: 10px 12px;
  background: var(--silk);
  border: 1px solid var(--line);
  border-radius: 8px;
}

.file-preview-img {
  width: 56px;
  height: 56px;
  object-fit: cover;
  border-radius: 4px;
  background: var(--paper);
}

.file-preview-info {
  flex: 1;
  min-width: 0;
}

.file-preview-name {
  font-size: 13px;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-preview-size {
  margin-top: 2px;
  font-size: 12px;
  color: var(--mist);
}

.divider {
  height: 1px;
  background: var(--line);
  margin: 24px 0;
}

/* 画作信息表单:标签用黛色,输入框描线对齐绢线 */
.upload-form :deep(.ant-form-item-label > label) {
  color: var(--mist);
  font-size: 13px;
}

.upload-form :deep(.ant-select-selector) {
  border-color: var(--line);
}

.upload-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 24px;
}

@keyframes upload-in {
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
  .upload-page {
    animation: none;
  }
}
</style>
