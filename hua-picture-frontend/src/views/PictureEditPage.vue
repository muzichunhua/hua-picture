<template>
  <div class="edit-page">
    <header class="page-header">
      <h1>编辑图片</h1>
      <p>{{ picture ? picture.name : '题写名称与题跋' }}</p>
    </header>

    <a-card v-if="picture" class="edit-card">
      <!-- 画作小样 -->
      <div class="picture-sample">
        <img class="sample-img" :src="toDisplayUrl(picture.url)" :alt="picture.name" />
        <div class="sample-meta">
          <div class="sample-name">{{ picture.name || '未命名' }}</div>
          <div class="sample-size">
            {{ picture.picWidth }} × {{ picture.picHeight }} · {{ formatSize(picture.picSize) }}
          </div>
        </div>
      </div>

      <div class="divider"></div>

      <a-form ref="formRef" :model="formData" layout="vertical">
        <a-form-item
          label="名称"
          name="name"
          :rules="[
            { required: true, message: '请输入名称' },
            { max: 100, message: '名称不能超过 100 字' },
          ]"
        >
          <a-input v-model:value="formData.name" placeholder="给这幅画题个名" />
        </a-form-item>
        <a-form-item label="分类" name="category">
          <a-select v-model:value="formData.category" allow-clear placeholder="选择分类(可留空)">
            <a-select-option v-for="c in categoryList" :key="c" :value="c">
              {{ c }}
            </a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="标签" name="tags">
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
        <a-form-item
          label="简介"
          name="introduction"
          :rules="[{ max: 800, message: '简介不能超过 800 字' }]"
        >
          <a-textarea
            v-model:value="formData.introduction"
            placeholder="如画卷上的题跋,写几句介绍"
            :rows="4"
            :maxlength="800"
            show-count
          />
        </a-form-item>
      </a-form>

      <div class="edit-actions">
        <a-button size="large" @click="goBack">返回</a-button>
        <a-button type="primary" size="large" :loading="saving" @click="handleSubmit">
          保存
        </a-button>
      </div>
    </a-card>

    <div v-else-if="loading" class="edit-loading">
      <a-spin size="large" />
    </div>
    <div v-else class="empty">
      <div class="empty-mark"><FileImageOutlined /></div>
      <h2 class="empty-title">这幅画不见了</h2>
      <p class="empty-desc">它可能已被删除,回发现页看看别的作品吧。</p>
      <a-button type="primary" @click="router.push('/explore')">去发现</a-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import { FileImageOutlined } from '@ant-design/icons-vue'
import {
  editPictureUsingPost,
  getPictureVoByIdUsingGet,
  listPictureTagCategoryUsingGet,
} from '@/api/pictureController'
import { formatSize, toDisplayUrl } from '@/utils/format'

const route = useRoute()
const router = useRouter()

/** id 是雪花 Long,超 JS 安全整数,必须按字符串原样传递(后端按 Long 解析) */
const pictureId = computed(() => String(route.params.id))

const picture = ref<API.PictureVO | null>(null)
const loading = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

const categoryList = ref<string[]>([])
const tagList = ref<string[]>([])

const formData = reactive({
  id: undefined as number | undefined,
  name: '',
  introduction: '',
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

/** 加载图片并回填表单 */
const loadData = async () => {
  loading.value = true
  try {
    const res = await getPictureVoByIdUsingGet({ id: pictureId.value as unknown as number })
    if (res.data.code === 0 && res.data.data) {
      const p = res.data.data
      picture.value = p
      Object.assign(formData, {
        id: p.id,
        name: p.name ?? '',
        introduction: p.introduction ?? '',
        category: p.category,
        tags: p.tags ? [...p.tags] : [],
      })
      tagSearch.value = ''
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

/** 保存编辑(本人或管理员,权限由后端校验) */
const handleSubmit = async () => {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    const res = await editPictureUsingPost({
      id: formData.id,
      name: formData.name,
      introduction: formData.introduction || undefined,
      category: formData.category || undefined,
      tags: formData.tags.length ? formData.tags : undefined,
    })
    if (res.data.code !== 0) {
      message.error(res.data.message || '保存失败')
      return
    }
    message.success('保存成功', 1.5)
    goBack()
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    saving.value = false
  }
}

/** 返回来源页面;直接打开本页时回图片详情 */
const goBack = () => {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.push(`/picture/${pictureId.value}`)
  }
}

onMounted(async () => {
  loadData()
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
})
</script>

<style scoped>
.edit-page {
  max-width: var(--page-form);
  margin: 0 auto;
  /* 整页只保留一个入场动画 */
  animation: edit-in 0.5s ease both;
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

.edit-card :deep(.ant-card-body) {
  padding: 32px;
}

/* 画作小样:白纸装裱 */
.picture-sample {
  display: flex;
  align-items: center;
  gap: 16px;
}

.sample-img {
  width: 140px;
  height: 140px;
  object-fit: cover;
  border-radius: 4px;
  background: var(--silk);
  border: 1px solid var(--line);
  padding: 4px;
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

.divider {
  height: 1px;
  background: var(--line);
  margin: 24px 0;
}

.edit-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 24px;
}

.edit-loading {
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

@keyframes edit-in {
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
  .edit-page {
    animation: none;
  }
}
</style>
