<template>
  <!--
    AI 建议(旁批):画卷旁的一道批注,不是浮起的对话框。
    设计约束:
    - 无阴影、无圆角气泡,只用一根 --line 细线与正文隔开;
    - 建议内容用宋体(画卷在说话),操作按钮用 UI 字体(人在操作);
    - 只有石青一种强调色,印泥红留给不可撤销的动作。
  -->
  <section v-if="visible" class="ai-colophon" :class="{ compact }" aria-live="polite">
    <header class="colophon-head">
      <span class="colophon-title">旁批</span>
      <span class="colophon-state">{{ stateText }}</span>
    </header>

    <!-- 生成中:一段安静的等待,不要转圈 -->
    <div v-if="isThinking" class="colophon-thinking">
      <span class="thinking-line" />
      <span class="thinking-line short" />
      <p class="thinking-hint">正在端详这幅画</p>
    </div>

    <!-- 生成失败:说明原因并给出下一步 -->
    <div v-else-if="isFailed" class="colophon-failed">
      <p class="failed-text">这幅画没能读出来。可以再试一次,或者自己填写。</p>
      <button type="button" class="colophon-action" @click="retag">再读一次</button>
    </div>

    <!-- 已生成建议 -->
    <div v-else-if="isReady" class="colophon-body">
      <dl class="suggest-list">
        <div v-if="suggestion.aiName" class="suggest-row">
          <dt>题名</dt>
          <dd class="suggest-serif">{{ suggestion.aiName }}</dd>
        </div>
        <div v-if="suggestion.aiCategory" class="suggest-row">
          <dt>归类</dt>
          <dd class="suggest-serif">{{ suggestion.aiCategory }}</dd>
        </div>
        <div v-if="suggestion.aiCaption && !compact" class="suggest-row">
          <dt>题跋</dt>
          <dd class="suggest-serif">{{ suggestion.aiCaption }}</dd>
        </div>
      </dl>

      <div v-if="suggestion.aiTags?.length" class="suggest-tags">
        <span class="tags-label">标签</span>
        <div class="tags-wrap">
          <button
            v-for="tag in suggestion.aiTags"
            :key="tag"
            type="button"
            class="tag-chip"
            :class="{ picked: pickedTags.includes(tag) }"
            :title="pickedTags.includes(tag) ? '再点一次取消' : '点一下收下这个标签'"
            @click="toggleTag(tag)"
          >
            {{ tag }}
          </button>
        </div>
      </div>

      <footer class="colophon-actions">
        <button type="button" class="colophon-action primary" :disabled="saving" @click="acceptAll">
          全部收下
        </button>
        <button type="button" class="colophon-action" :disabled="saving" @click="reject">
          不采纳
        </button>
      </footer>
      <p v-if="!compact" class="colophon-note">只填补你留空的字段,已填写的不会被覆盖。</p>
    </div>

    <!-- 已采纳 / 已驳回:一事已了,不再打扰 -->
    <div v-else class="colophon-done">
      <p class="done-text">{{ doneText }}</p>
      <button v-if="isAccepted" type="button" class="colophon-action" @click="retag">再读一次</button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import {
  acceptAiSuggestionUsingPost,
  getAiSuggestionUsingGet,
  rejectAiSuggestionUsingPost,
  retagPictureUsingPost,
} from '@/api/aiController'

const props = defineProps<{
  /** 图片 id;换图模式或未上传成功时为 undefined */
  pictureId?: string | number
  /** 是否允许重新生成(只在已上传的图片上有意义) */
  retaggable?: boolean
  /**
   * 紧凑模式:用于批量上传队列
   * 省去题跋长文与外层留白,只保留题名、归类、标签和操作。
   */
  compact?: boolean
}>()

const emit = defineEmits<{
  /** 用户采纳了建议,父组件可据此刷新表单 */
  accepted: []
}>()

const suggestion = ref<API.PictureAiSuggestionVO>({})
const saving = ref(false)
/** 已逐个点选的标签 */
const pickedTags = ref<string[]>([])
/** 轮询定时器 */
let pollTimer: number | undefined
let pollCount = 0

/** AI 状态:0-待处理 1-已生成 2-失败 3-已采纳 4-已驳回 */
const status = computed(() => suggestion.value.aiStatus ?? 0)
const isThinking = computed(() => status.value === 0)
const isReady = computed(() => status.value === 1)
const isFailed = computed(() => status.value === 2)
const isAccepted = computed(() => status.value === 3)
const isRejected = computed(() => status.value === 4)

/** 没拿到图片 id(未上传)时整个旁批不出现 */
const visible = computed(() => !!props.pictureId)

const stateText = computed(() => {
  if (isThinking.value) return '端详中'
  if (isReady.value) return '已备好一份建议'
  if (isFailed.value) return '没能读出来'
  if (isAccepted.value) return '已采纳'
  return '已略过'
})

const doneText = computed(() =>
  isAccepted.value ? '这些内容已经写进画作了。' : '这份建议已略过,不会再打扰你。',
)

/** 停止轮询 */
const stopPolling = () => {
  if (pollTimer !== undefined) {
    window.clearInterval(pollTimer)
    pollTimer = undefined
  }
}

/** 拉一次建议;返回是否已达终态 */
const fetchOnce = async () => {
  if (!props.pictureId) return true
  try {
    const res = await getAiSuggestionUsingGet({ pictureId: props.pictureId })
    if (res.data.code === 0 && res.data.data) {
      suggestion.value = res.data.data
    }
  } catch {
    // 网络异常交给 request 拦截器统一提示
  }
  return status.value !== 0
}

/**
 * 开始轮询
 * 为什么轮询而不是等待:AI 是异步的,上传接口已经返回了。
 * 每 2 秒一次,最多 30 次(约 1 分钟),之后放弃,避免无限打接口。
 */
const startPolling = () => {
  stopPolling()
  pollCount = 0
  pollTimer = window.setInterval(async () => {
    pollCount++
    const finished = await fetchOnce()
    if (finished || pollCount >= 30) {
      stopPolling()
    }
  }, 2000)
}

/** 图片 id 变化时重置并重新开始 */
watch(
  () => props.pictureId,
  async (id) => {
    stopPolling()
    suggestion.value = {}
    pickedTags.value = []
    if (!id) return
    const finished = await fetchOnce()
    // 还没出结果就进入轮询
    if (!finished) {
      startPolling()
    }
  },
  { immediate: true },
)

onUnmounted(stopPolling)

/** 点选标签:再次点击取消 */
const toggleTag = (tag: string) => {
  const index = pickedTags.value.indexOf(tag)
  if (index >= 0) {
    pickedTags.value.splice(index, 1)
  } else {
    pickedTags.value.push(tag)
  }
}

/**
 * 收下建议
 * 若用户点选了部分标签,则只采纳点选的标签;其余字段全收。
 */
const acceptAll = async () => {
  if (!props.pictureId) return
  saving.value = true
  try {
    const fields = ['name', 'category', 'introduction']
    // 有点选标签时,标签单独传,后端会以点选结果为准
    if (suggestion.value.aiTags?.length) {
      fields.push('tags')
    }
    const res = await acceptAiSuggestionUsingPost({
      pictureId: props.pictureId,
      fields,
      // 没点选就传空数组,让后端收下 AI 给的全部标签
      tags: pickedTags.value.length ? pickedTags.value : undefined,
    })
    if (res.data.code === 0) {
      message.success('已写进画作', 1.5)
      await fetchOnce()
      emit('accepted')
    } else {
      message.error(res.data.message || '收下失败')
    }
  } finally {
    saving.value = false
  }
}

/** 不采纳 */
const reject = async () => {
  if (!props.pictureId) return
  saving.value = true
  try {
    const res = await rejectAiSuggestionUsingPost({ pictureId: props.pictureId })
    if (res.data.code === 0) {
      await fetchOnce()
    } else {
      message.error(res.data.message || '操作失败')
    }
  } finally {
    saving.value = false
  }
}

/** 再读一次 */
const retag = async () => {
  if (!props.pictureId) return
  saving.value = true
  try {
    const res = await retagPictureUsingPost({ pictureId: props.pictureId })
    if (res.data.code === 0) {
      suggestion.value = { ...suggestion.value, aiStatus: 0 }
      pickedTags.value = []
      startPolling()
    } else {
      message.error(res.data.message || '重新读取失败')
    }
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
/* 旁批:写在绢上的一道批注,与正文之间只有一根细线 */
.ai-colophon {
  margin-top: 20px;
  padding: 18px 18px 16px;
  background: var(--silk);
  border-top: 1px solid var(--line);
  /* 不加阴影、不加圆角:它不是浮起的卡片 */
}

/* 紧凑模式:嵌在批量上传队列的每一行里,省去留白与底色 */
.ai-colophon.compact {
  margin-top: 10px;
  padding: 10px 0 0;
  background: transparent;
  border-top: 1px dashed var(--line);
}

.ai-colophon.compact .colophon-head {
  margin-bottom: 8px;
}

.ai-colophon.compact .colophon-actions {
  margin-top: 10px;
  gap: 8px;
}

.ai-colophon.compact .colophon-action {
  padding: 3px 12px;
  font-size: 12px;
}

.colophon-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

/* 旁批二字用宋体,和画作题签同族 */
.colophon-title {
  font-family: var(--font-display);
  font-size: 15px;
  letter-spacing: 0.08em;
  color: var(--ink);
}

.colophon-state {
  font-size: 12px;
  color: var(--mist);
}

/* 生成中:两条呼吸的线,代替转圈 */
.colophon-thinking {
  padding: 4px 0;
}

.thinking-line {
  display: block;
  height: 1px;
  margin-bottom: 10px;
  background: linear-gradient(90deg, var(--line), var(--azure-soft), var(--line));
  background-size: 200% 100%;
  animation: breathe 1.8s ease-in-out infinite;
}

.thinking-line.short {
  width: 55%;
}

.thinking-hint {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--mist);
}

@keyframes breathe {
  0%,
  100% {
    background-position: 0% 0;
    opacity: 0.5;
  }
  50% {
    background-position: 100% 0;
    opacity: 1;
  }
}

/* 建议内容 */
.suggest-list {
  margin: 0;
}

.suggest-row {
  display: flex;
  gap: 12px;
  padding: 6px 0;
}

.suggest-row dt {
  flex: 0 0 32px;
  font-size: 12px;
  line-height: 1.8;
  color: var(--mist);
}

.suggest-row dd {
  margin: 0;
  flex: 1;
  min-width: 0;
}

/* 建议值用宋体:像是画卷自己说的话 */
.suggest-serif {
  font-family: var(--font-display);
  font-size: 14px;
  line-height: 1.8;
  letter-spacing: 0.02em;
  color: var(--ink);
  word-break: break-word;
}

.suggest-tags {
  margin-top: 12px;
}

.tags-label {
  display: block;
  margin-bottom: 8px;
  font-size: 12px;
  color: var(--mist);
}

.tags-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* 标签胶囊:点选态用石青描边,和筛选胶囊同语言 */
.tag-chip {
  padding: 3px 12px;
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--mist);
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 980px;
  cursor: pointer;
  transition:
    border-color 0.2s ease,
    color 0.2s ease,
    background-color 0.2s ease;
}

.tag-chip:hover {
  border-color: var(--azure);
  color: var(--azure);
}

.tag-chip.picked {
  border-color: var(--azure);
  color: var(--azure);
  background: var(--azure-soft);
}

.tag-chip:focus-visible {
  outline: 2px solid var(--azure);
  outline-offset: 2px;
}

/* 操作区 */
.colophon-actions {
  display: flex;
  gap: 10px;
  margin-top: 18px;
}

.colophon-action {
  padding: 6px 16px;
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--ink);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 4px;
  cursor: pointer;
  transition:
    border-color 0.2s ease,
    color 0.2s ease;
}

.colophon-action:hover:not(:disabled) {
  border-color: var(--azure);
  color: var(--azure);
}

.colophon-action.primary {
  color: var(--azure);
  border-color: var(--azure);
}

.colophon-action.primary:hover:not(:disabled) {
  background: var(--azure-soft);
}

.colophon-action:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.colophon-action:focus-visible {
  outline: 2px solid var(--azure);
  outline-offset: 2px;
}

.colophon-note {
  margin: 12px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--mist);
}

/* 失败 / 已完成 */
.failed-text,
.done-text {
  margin: 0 0 12px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--mist);
}

@media (prefers-reduced-motion: reduce) {
  .thinking-line {
    animation: none;
    opacity: 0.6;
  }
}
</style>
