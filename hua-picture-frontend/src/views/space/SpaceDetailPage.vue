<template>
  <div class="space-detail-page">
    <!-- 空间信息头 -->
    <header class="space-header">
      <div class="space-title-row">
        <h1>{{ space.spaceName || '加载中…' }}</h1>
        <a-tag v-if="space.spaceType !== undefined" color="#2e5f8f">{{ SPACE_TYPE_MAP[space.spaceType ?? 0] }}</a-tag>
        <a-tag v-if="space.spaceLevel !== undefined">{{ SPACE_LEVEL_MAP[space.spaceLevel ?? 0] }}</a-tag>
      </div>
      <div class="space-actions">
        <a-tooltip :title="`占用空间 ${formatSize(space.totalSize)} / ${formatSize(space.maxSize)}`">
          <a-progress
            type="circle"
            :size="44"
            :percent="usagePercent"
          />
        </a-tooltip>
        <a-button v-if="canUploadPicture" type="primary" @click="router.push(`/upload?spaceId=${id}`)">
          + 上传图片
        </a-button>
        <a-button v-if="isTeamSpace && canManageSpaceUser" :icon="h(TeamOutlined)" @click="router.push(`/space/${id}/members`)">
          成员管理
        </a-button>
        <a-button v-if="canManageSpaceUser" :icon="h(BarChartOutlined)" @click="router.push(`/space/${id}/analyze`)">
          空间分析
        </a-button>
        <a-button v-if="canManageSpaceUser" :icon="h(EditOutlined)" @click="router.push(`/space/add?id=${id}`)">
          编辑空间
        </a-button>
        <a-popconfirm
          v-if="canDeleteSpace"
          title="删除后空间内所有图片将一并删除,且不可恢复。确定删除?"
          @confirm="doDeleteSpace"
        >
          <a-button danger :icon="h(DeleteOutlined)">删除空间</a-button>
        </a-popconfirm>
      </div>
    </header>

    <!-- 检索条:与发现页一致的磨砂绢面 + 宋体题签 + 石青胶囊 -->
    <section class="filter-bar frosted-panel">
      <div class="filter-row filter-row-search">
        <span class="filter-label">检索</span>
        <a-input-search
          v-model:value="searchText"
          class="search-input"
          placeholder="搜索名称、简介、分类或发布者"
          allow-clear
          @search="doSearch"
        />
      </div>
      <div class="filter-row">
        <span class="filter-label">分类</span>
        <div class="filter-pills">
          <button
            type="button"
            class="pill"
            :class="{ active: !category }"
            @click="selectCategory(undefined)"
          >
            全部分类
          </button>
          <button
            v-for="item in categoryList"
            :key="item.value"
            type="button"
            class="pill"
            :class="{ active: category === item.value }"
            @click="selectCategory(item.value)"
          >
            {{ item.label }}
          </button>
        </div>
      </div>
    </section>

    <!-- 图片网格 -->
    <PictureGrid v-if="dataList.length">
      <PictureCard v-for="picture in dataList" :key="picture.id" :picture="picture" />
    </PictureGrid>
    <a-empty v-else-if="!loading" description="空间里还没有图片" style="margin: 60px 0" />

    <!-- 分页 -->
    <div class="pagination-row">
      <a-pagination
        v-model:current="pageNum"
        v-model:pageSize="pageSize"
        :total="total"
        :show-total="(t: number) => `共 ${t} 条`"
        @change="fetchData"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, h, onMounted, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import { BarChartOutlined, DeleteOutlined, EditOutlined, TeamOutlined } from '@ant-design/icons-vue'
import { useRoute, useRouter } from 'vue-router'
import { deleteSpaceUsingPost, getSpaceVoByIdUsingGet } from '@/api/spaceController'
import { useLoginUserStore } from '@/stores/useLoginUserStore'
import { listPictureVoByPageUsingPost, listPictureTagCategoryUsingGet } from '@/api/pictureController'
import { SPACE_LEVEL_MAP, SPACE_PERMISSION_ENUM, SPACE_TYPE_ENUM, SPACE_TYPE_MAP } from '@/constants/space'
import { formatSize } from '@/utils/format'
import PictureCard from '@/components/PictureCard.vue'
import PictureGrid from '@/components/PictureGrid.vue'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

const id = computed(() => String(route.params.id ?? ''))

const space = ref<API.SpaceVO>({})
const dataList = ref<API.PictureVO[]>([])
const total = ref(0)
const loading = ref(true)

// 搜索条件
const searchText = ref('')
const category = ref<string>()
const categoryList = ref<{ label: string; value: string }[]>([])
const pageNum = ref(1)
const pageSize = ref(12)

/** 通用权限检查:space.permissionList 由后端按当前用户填充 */
const hasPermission = (permission: string) =>
  computed(() => (space.value.permissionList ?? []).includes(permission))

const canManageSpaceUser = hasPermission(SPACE_PERMISSION_ENUM.SPACE_USER_MANAGE)
const canUploadPicture = hasPermission(SPACE_PERMISSION_ENUM.PICTURE_UPLOAD)

/** 团队空间才有成员概念,私有空间的成员管理入口隐藏 */
const isTeamSpace = computed(() => space.value.spaceType === SPACE_TYPE_ENUM.TEAM)

/** 删除空间:仅空间创建者本人或系统管理员(与后端 checkSpaceAuth 一致) */
const canDeleteSpace = computed(() => {
  const user = loginUserStore.loginUser
  if (!user) {
    return false
  }
  return space.value.userId === user.id || user.userRole === 'admin'
})

/** 删除空间(级联删除空间内全部图片,不可恢复) */
const doDeleteSpace = async () => {
  const res = await deleteSpaceUsingPost({ id: id.value as unknown as number })
  if (res.data.code === 0) {
    message.success('空间已删除')
    router.replace('/space/my')
  } else {
    message.error('删除失败,' + res.data.message)
  }
}

/** 空间用量百分比 */
const usagePercent = computed(() => {
  const totalSize = space.value.totalSize ?? 0
  const maxSize = space.value.maxSize ?? 0
  if (!maxSize) {
    return 0
  }
  return Number(((totalSize * 100) / maxSize).toFixed(1))
})

/** 获取空间详情 */
const fetchSpaceDetail = async () => {
  if (!id.value) {
    return
  }
  const res = await getSpaceVoByIdUsingGet({ id: id.value as unknown as number })
  if (res.data.code === 0 && res.data.data) {
    space.value = res.data.data
  } else {
    message.error('获取空间详情失败,' + res.data.message)
  }
}

/** 获取图片分类下拉数据 */
const fetchCategory = async () => {
  const res = await listPictureTagCategoryUsingGet()
  if (res.data.code === 0 && res.data.data) {
    categoryList.value = (res.data.data.categoryList ?? []).map((c) => ({ label: c, value: c }))
  }
}

/** 查询空间图片 */
const fetchData = async () => {
  loading.value = true
  const res = await listPictureVoByPageUsingPost({
    spaceId: id.value as unknown as number,
    pageNum: pageNum.value,
    pageSize: pageSize.value,
    sortField: 'createTime',
    sortOrder: 'descend',
    searchText: searchText.value.trim() || undefined,
    category: category.value,
  })
  if (res.data.code === 0 && res.data.data) {
    dataList.value = res.data.data.records ?? []
    total.value = res.data.data.total ?? 0
  } else {
    message.error('获取图片失败,' + res.data.message)
  }
  loading.value = false
}

/** 搜索:重置页码后查询 */
const selectCategory = (value?: string) => {
  category.value = value
  doSearch()
}

const doSearch = () => {
  pageNum.value = 1
  fetchData()
}

onMounted(() => {
  fetchSpaceDetail()
  fetchCategory()
  fetchData()
})

// 路由参数变化(从一个空间切到另一个空间)时刷新
watch(id, () => {
  pageNum.value = 1
  fetchSpaceDetail()
  fetchData()
})
</script>

<style scoped>
.space-detail-page {
  max-width: var(--page-wide);
  margin: 0 auto;
}

.space-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}

.space-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.space-title-row h1 {
  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
}

.space-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 检索条:与发现页一致的磨砂绢面 + 宋体题签 + 石青胶囊 */
.filter-bar {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-bottom: 28px;
  padding: 20px 26px;
}

.filter-row {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.filter-row + .filter-row {
  padding-top: 12px;
  border-top: 1px solid var(--panel-divider);
}

.filter-row-search {
  align-items: center;
}

.filter-label {
  flex-shrink: 0;
  width: 40px;
  line-height: 32px;
  font-family: var(--font-display);
  font-size: 14px;
  letter-spacing: 0.1em;
  color: var(--ink);
  text-align: justify;
  text-align-last: justify;
}

.search-input {
  flex: 1 1 auto;
  max-width: none;
}

.search-input :deep(.ant-input) {
  background: var(--input-bg);
}

.search-input :deep(.ant-input-search-button) {
  border-color: var(--azure);
  box-shadow: none;
}

.pagination-row {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}
</style>
