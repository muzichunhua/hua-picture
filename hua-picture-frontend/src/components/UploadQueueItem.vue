<template>
  <!--
    批量上传队列中的一项:一行一幅画。
    设计约束:无卡片、无阴影,行与行之间只有一根 --line;
    状态用文字与颜色表达(在队列中 / 正在挂上 / 已挂上 / 没能挂上),不用转圈。
  -->
  <li class="queue-item" :class="task.status">
    <div class="item-row">
      <img class="item-thumb" :src="task.previewUrl" :alt="task.file.name" />

      <div class="item-info">
        <div class="item-name" :title="task.file.name">{{ task.file.name }}</div>
        <div class="item-meta">
          <span class="item-size">{{ formatSize(task.file.size) }}</span>
          <span class="item-dot">·</span>
          <span class="item-status">{{ statusText }}</span>
        </div>
        <!-- 失败原因单独一行,避免把长文案挤进元信息 -->
        <p v-if="task.status === 'error' && task.error" class="item-error">{{ task.error }}</p>
      </div>

      <div class="item-actions">
        <button
          v-if="task.status === 'error'"
          type="button"
          class="item-action"
          @click="emit('retry', task.uid)"
        >
          再试一次
        </button>
        <button
          v-if="task.status !== 'uploading'"
          type="button"
          class="item-action quiet"
          @click="emit('remove', task.uid)"
        >
          移除
        </button>
      </div>
    </div>

    <!-- 上传中:一根呼吸的线,与旁批的等待同语言 -->
    <div v-if="task.status === 'uploading'" class="item-progress">
      <span class="progress-line" />
    </div>

    <!-- 已挂上:就地展开这幅画的旁批 -->
    <PictureAiSuggestion
      v-if="task.status === 'done' && task.pictureId"
      :picture-id="task.pictureId"
      compact
    />
  </li>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import PictureAiSuggestion from '@/components/PictureAiSuggestion.vue'
import { formatSize } from '@/utils/format'
import type { UploadTask } from '@/types/upload'

const props = defineProps<{
  task: UploadTask
}>()

const emit = defineEmits<{
  remove: [uid: string]
  retry: [uid: string]
}>()

const statusText = computed(() => {
  switch (props.task.status) {
    case 'waiting':
      return '在队列中'
    case 'uploading':
      return '正在挂上'
    case 'done':
      return '已挂上'
    default:
      return '没能挂上'
  }
})
</script>

<style scoped>
.queue-item {
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
  list-style: none;
}

.queue-item:last-child {
  border-bottom: none;
}

.item-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.item-thumb {
  flex: 0 0 48px;
  width: 48px;
  height: 48px;
  object-fit: cover;
  border-radius: 4px;
  background: var(--paper);
  border: 1px solid var(--line);
}

.item-info {
  flex: 1;
  min-width: 0;
}

.item-name {
  font-size: 13px;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-meta {
  margin-top: 2px;
  font-size: 12px;
  color: var(--mist);
}

.item-dot {
  margin: 0 6px;
}

/* 状态色:成功石绿,失败印泥,其余黛色 */
.queue-item.done .item-status {
  color: var(--jade);
}

.queue-item.error .item-status {
  color: var(--seal);
}

.item-error {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--seal);
}

.item-actions {
  display: flex;
  gap: 4px;
}

/* 行内动作:与旁批按钮同语言 */
.item-action {
  padding: 2px 10px;
  font-family: var(--font-ui);
  font-size: 12px;
  color: var(--azure);
  background: transparent;
  border: 1px solid var(--line);
  border-radius: 4px;
  cursor: pointer;
  transition:
    border-color 0.2s ease,
    color 0.2s ease;
}

.item-action:hover {
  border-color: var(--azure);
}

.item-action.quiet {
  color: var(--mist);
}

.item-action.quiet:hover {
  color: var(--seal);
  border-color: var(--seal);
}

.item-action:focus-visible {
  outline: 2px solid var(--azure);
  outline-offset: 2px;
}

.item-progress {
  margin-top: 10px;
}

.progress-line {
  display: block;
  height: 1px;
  background: linear-gradient(90deg, var(--line), var(--azure), var(--line));
  background-size: 200% 100%;
  animation: queue-breathe 1.8s ease-in-out infinite;
}

@keyframes queue-breathe {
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

@media (prefers-reduced-motion: reduce) {
  .progress-line {
    animation: none;
    opacity: 0.6;
  }
}
</style>
