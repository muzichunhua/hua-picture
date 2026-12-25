<template>
  <div id="category-tag-manage-page" class="admin-page">
    <!-- 管理后台子导航 -->
    <AdminNav />

    <header class="page-header">
      <h1>分类与标签</h1>
      <p>配置图片的分类与标签,上传、编辑和筛选页面统一使用这里的数据</p>
    </header>

    <div class="taxonomy-grid">
      <!-- 分类 -->
      <a-card class="frosted-panel taxonomy-card">
        <template #title>
          <div class="card-title">
            <span>分类</span>
            <span class="count-pill">{{ categoryStore.categories.length }}</span>
          </div>
        </template>
        <template #extra>
          <a-button type="primary" ghost @click="openModal('category')">
            <template #icon><PlusOutlined /></template>
            新增分类
          </a-button>
        </template>
        <a-table
          :columns="columns"
          :data-source="categoryStore.categories"
          :loading="categoryStore.loading"
          :pagination="false"
          row-key="id"
          size="middle"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.dataIndex === 'createTime'">
              {{ formatTime(record.createTime) }}
            </template>
            <template v-else-if="column.key === 'action'">
              <a-space>
                <a-button type="link" size="small" @click="openModal('category', record)">
                  编辑
                </a-button>
                <a-popconfirm
                  title="确定删除该分类?"
                  description="已有图片上的该分类会被移除,且不可恢复"
                  @confirm="doDelete('category', record)"
                >
                  <a-button type="link" size="small" danger>删除</a-button>
                </a-popconfirm>
              </a-space>
            </template>
          </template>
        </a-table>
      </a-card>

      <!-- 标签 -->
      <a-card class="frosted-panel taxonomy-card">
        <template #title>
          <div class="card-title">
            <span>标签</span>
            <span class="count-pill">{{ categoryStore.tags.length }}</span>
          </div>
        </template>
        <template #extra>
          <a-button type="primary" ghost @click="openModal('tag')">
            <template #icon><PlusOutlined /></template>
            新增标签
          </a-button>
        </template>
        <a-table
          :columns="columns"
          :data-source="categoryStore.tags"
          :loading="categoryStore.loading"
          :pagination="false"
          row-key="id"
          size="middle"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.dataIndex === 'createTime'">
              {{ formatTime(record.createTime) }}
            </template>
            <template v-else-if="column.key === 'action'">
              <a-space>
                <a-button type="link" size="small" @click="openModal('tag', record)">
                  编辑
                </a-button>
                <a-popconfirm
                  title="确定删除该标签?"
                  description="已有图片上的该标签会被移除,且不可恢复"
                  @confirm="doDelete('tag', record)"
                >
                  <a-button type="link" size="small" danger>删除</a-button>
                </a-popconfirm>
              </a-space>
            </template>
          </template>
        </a-table>
      </a-card>
    </div>

    <!-- 新增 / 编辑弹窗 -->
    <a-modal
      v-model:open="modalOpen"
      :title="modalTitle"
      :confirm-loading="submitting"
      ok-text="保存"
      cancel-text="取消"
      @ok="handleSubmit"
    >
      <a-form ref="formRef" :model="formData" layout="vertical" class="taxonomy-form">
        <a-form-item
          label="名称"
          name="name"
          :rules="[
            { required: true, message: '请输入名称' },
            { max: 64, message: '名称不能超过 64 个字' },
          ]"
        >
          <a-input
            v-model:value="formData.name"
            :placeholder="`请输入${entityLabel}名称`"
            :maxlength="64"
            show-count
          />
        </a-form-item>
        <a-form-item label="排序值" name="sortOrder">
          <a-input-number
            v-model:value="formData.sortOrder"
            :min="0"
            :max="99999"
            :precision="0"
            placeholder="数值越小越靠前,留空则排到最后"
            style="width: 100%"
          />
        </a-form-item>
        <p class="form-hint">
          {{
            editingId
              ? `修改名称会同步更新所有已使用该${entityLabel}的图片(含回收站)`
              : `保存后即可在上传与编辑图片时选择该${entityLabel}`
          }}
        </p>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import type { FormInstance, TableProps } from 'ant-design-vue'
import { PlusOutlined } from '@ant-design/icons-vue'
import AdminNav from '@/components/AdminNav.vue'
import {
  addCategoryUsingPost,
  deleteCategoryUsingPost,
  updateCategoryUsingPost,
} from '@/api/categoryController'
import { addTagUsingPost, deleteTagUsingPost, updateTagUsingPost } from '@/api/tagController'
import { useTagCategoryStore } from '@/stores/useTagCategoryStore'
import { formatTime } from '@/utils/format'

type TaxonomyKind = 'category' | 'tag'
type TaxonomyItem = API.Category | API.Tag

const categoryStore = useTagCategoryStore()

const columns: TableProps['columns'] = [
  { title: '排序值', dataIndex: 'sortOrder', key: 'sortOrder', width: 90 },
  { title: '名称', dataIndex: 'name', key: 'name', ellipsis: true },
  { title: '创建时间', dataIndex: 'createTime', key: 'createTime', width: 180 },
  { title: '操作', key: 'action', width: 140 },
]

// ==================== 新增 / 编辑 ====================

const modalOpen = ref(false)
const modalKind = ref<TaxonomyKind>('category')
const editingId = ref<number | undefined>(undefined)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const formData = reactive({
  name: '',
  sortOrder: undefined as number | undefined,
})

const entityLabel = computed(() => (modalKind.value === 'category' ? '分类' : '标签'))

const modalTitle = computed(() => {
  const prefix = editingId.value ? '编辑' : '新增'
  return `${prefix}${entityLabel.value}`
})

const openModal = (kind: TaxonomyKind, record?: TaxonomyItem) => {
  modalKind.value = kind
  editingId.value = record?.id
  formData.name = record?.name ?? ''
  formData.sortOrder = record?.sortOrder
  modalOpen.value = true
}

/** 提交新增或修改;改名由后端同步到已有图片 */
const handleSubmit = async () => {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  const name = formData.name.trim()
  if (!name) {
    message.error('请输入名称')
    return
  }
  submitting.value = true
  try {
    const payload = { name, sortOrder: formData.sortOrder }
    const res =
      modalKind.value === 'category'
        ? editingId.value
          ? await updateCategoryUsingPost({ id: editingId.value, ...payload })
          : await addCategoryUsingPost(payload)
        : editingId.value
          ? await updateTagUsingPost({ id: editingId.value, ...payload })
          : await addTagUsingPost(payload)
    if (res.data.code !== 0) {
      message.error(res.data.message || '保存失败')
      return
    }
    message.success(editingId.value ? '修改成功' : '新增成功')
    modalOpen.value = false
    await categoryStore.refresh()
  } catch {
    // 网络异常已由 request 拦截器统一提示
  } finally {
    submitting.value = false
  }
}

/** 删除分类 / 标签;已有图片上的该值由后端自动移除 */
const doDelete = async (kind: TaxonomyKind, record: TaxonomyItem) => {
  if (record.id === undefined) {
    return
  }
  try {
    const res =
      kind === 'category'
        ? await deleteCategoryUsingPost({ id: record.id })
        : await deleteTagUsingPost({ id: record.id })
    if (res.data.code !== 0) {
      message.error(res.data.message || '删除失败')
      return
    }
    message.success('删除成功')
    await categoryStore.refresh()
  } catch {
    // 网络异常已由 request 拦截器统一提示
  }
}

onMounted(() => {
  categoryStore.fetch()
})
</script>

<style scoped>
.admin-page {
  max-width: var(--page-mid);
  margin: 0 auto;
}

.page-header {
  margin-bottom: 24px;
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

.taxonomy-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(360px, 1fr));
  gap: 20px;
  align-items: start;
}

.taxonomy-card :deep(.ant-card-head) {
  padding: 0 20px;
}

.taxonomy-card :deep(.ant-card-body) {
  padding: 12px 20px 20px;
}

.card-title {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.count-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 24px;
  height: 22px;
  padding: 0 8px;
  border-radius: 980px;
  background: var(--azure-soft);
  color: var(--azure);
  font-family: var(--font-ui);
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0;
}

.form-hint {
  margin: 4px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--mist);
}
</style>
