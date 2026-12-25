<template>
  <div class="my-space-page">
    <header class="page-header">
      <h1>我的空间</h1>
      <a-space>
        <a-button type="primary" @click="router.push('/space/add?type=1')">+ 创建团队空间</a-button>
      </a-space>
    </header>

    <!-- 私有空间 -->
    <h2 class="section-title">私有空间</h2>
    <div v-if="privateSpace" class="space-card-row">
      <a-card hoverable class="space-card frosted-panel" @click="goSpace(privateSpace.id)">
        <div class="space-card-head">
          <span class="space-card-name">{{ privateSpace.spaceName }}</span>
          <a-tag color="#2e5f8f">{{ SPACE_TYPE_MAP[privateSpace.spaceType ?? 0] }}</a-tag>
        </div>
        <div class="space-card-usage">
          大小:{{ formatSize(privateSpace.totalSize) }} / {{ formatSize(privateSpace.maxSize) }}
        </div>
        <div class="space-card-usage">
          数量:{{ privateSpace.totalCount }} / {{ privateSpace.maxCount }}
        </div>
      </a-card>
    </div>
    <a-card v-else class="space-card frosted-panel" @click="router.push('/space/add')">
      <div class="space-card-empty">
        <PictureOutlined />
        <span>还没有私有空间,点击创建</span>
      </div>
    </a-card>

    <!-- 团队空间 -->
    <h2 class="section-title">团队空间</h2>
    <div v-if="teamSpaceList.length" class="space-card-row">
      <a-card
        v-for="item in teamSpaceList"
        :key="item.id"
        hoverable
        class="space-card frosted-panel"
        @click="goSpace(item.spaceId)"
      >
        <div class="space-card-head">
          <span class="space-card-name">{{ item.space?.spaceName }}</span>
          <a-tag color="#2e5f8f">{{ SPACE_ROLE_MAP[item.spaceRole ?? 'viewer'] }}</a-tag>
        </div>
        <div class="space-card-usage">创建者:{{ item.space?.user?.userName || '佚名' }}</div>
        <div class="space-card-usage">
          大小:{{ formatSize(item.space?.totalSize) }} / {{ formatSize(item.space?.maxSize) }}
        </div>
      </a-card>
    </div>
    <a-card v-else class="space-card frosted-panel" @click="router.push('/space/add?type=1')">
      <div class="space-card-empty">
        <TeamOutlined />
        <span>还没有团队空间,点击创建</span>
      </div>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import { PictureOutlined, TeamOutlined } from '@ant-design/icons-vue'
import { useRouter } from 'vue-router'
import { listSpaceVoByPageUsingPost } from '@/api/spaceController'
import { listMyTeamSpaceUsingPost } from '@/api/spaceUserController'
import { SPACE_ROLE_MAP, SPACE_TYPE_ENUM, SPACE_TYPE_MAP } from '@/constants/space'
import { formatSize } from '@/utils/format'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const router = useRouter()
const loginUserStore = useLoginUserStore()

const privateSpace = ref<API.SpaceVO>()
const teamSpaceList = ref<API.SpaceUserVO[]>([])

/** 查询我的私有空间 */
const fetchPrivateSpace = async () => {
  const loginUser = loginUserStore.loginUser
  if (!loginUser?.id) {
    return
  }
  const res = await listSpaceVoByPageUsingPost({
    userId: loginUser.id,
    pageNum: 1,
    pageSize: 1,
    spaceType: SPACE_TYPE_ENUM.PRIVATE,
  })
  if (res.data.code === 0) {
    privateSpace.value = res.data.data?.records?.[0]
  } else {
    message.error('加载私有空间失败,' + res.data.message)
  }
}

/** 查询我加入的团队空间 */
const fetchTeamSpaces = async () => {
  const res = await listMyTeamSpaceUsingPost()
  if (res.data.code === 0) {
    teamSpaceList.value = res.data.data ?? []
  } else {
    message.error('加载团队空间失败,' + res.data.message)
  }
}

onMounted(() => {
  fetchPrivateSpace()
  fetchTeamSpaces()
})

/** 进入空间详情 */
const goSpace = (id?: number) => {
  if (id) {
    router.push(`/space/${id}`)
  }
}
</script>

<style scoped>
.my-space-page {
  max-width: var(--page-mid);
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.page-header h1 {

  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  margin: 24px 0 12px;
}

.space-card-row {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 16px;
}

.space-card {
  cursor: pointer;
}

.space-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.space-card-name {
  font-size: 16px;
  font-weight: 600;
}

.space-card-usage {
  color: var(--mist);
  font-size: 13px;
  margin-top: 4px;
}

.space-card-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: var(--mist);
  font-size: 14px;
  padding: 8px 0;
}

.space-card-empty :deep(.anticon) {
  font-size: 28px;
}
</style>
