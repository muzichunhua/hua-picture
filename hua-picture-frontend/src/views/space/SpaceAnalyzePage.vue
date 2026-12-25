<template>
  <div class="space-analyze-page">
    <header class="page-header">
      <h1>
        空间图库分析 -
        <span v-if="queryAll" class="scope">全部空间</span>
        <span v-else-if="queryPublic" class="scope">公共图库</span>
        <router-link v-else :to="`/space/${spaceId}`" class="scope">空间 id:{{ spaceId }}</router-link>
      </h1>
    </header>

    <a-row :gutter="[16, 16]">
      <!--
        没有指定分析范围时(spaceId / queryAll / queryPublic 全为空),
        不渲染任何分析组件:它们各自都会立刻发请求,必然全部报参数错误。
      -->
      <a-col v-if="!hasScope" :span="24">
        <a-empty description="没有指定要分析的空间。请从空间管理页选择「分析」,或直接查看公共图库分析。" />
      </a-col>

      <template v-else>
        <!-- 空间使用分析 -->
        <a-col :xs="24" :md="12">
          <SpaceUsageAnalyze :space-id="spaceId" :query-all="queryAll" :query-public="queryPublic" />
        </a-col>
        <!-- 空间分类分析 -->
        <a-col :xs="24" :md="12">
          <SpaceCategoryAnalyze :space-id="spaceId" :query-all="queryAll" :query-public="queryPublic" />
        </a-col>
        <!-- 标签分析 -->
        <a-col :xs="24" :md="12">
          <SpaceTagAnalyze :space-id="spaceId" :query-all="queryAll" :query-public="queryPublic" />
        </a-col>
        <!-- 图片大小分段分析 -->
        <a-col :xs="24" :md="12">
          <SpaceSizeAnalyze :space-id="spaceId" :query-all="queryAll" :query-public="queryPublic" />
        </a-col>
        <!-- 用户上传行为分析 -->
        <a-col :xs="24" :md="12">
          <SpaceUserAnalyze :space-id="spaceId" :query-all="queryAll" :query-public="queryPublic" />
        </a-col>
        <!-- 空间使用排行分析(仅管理员可见) -->
        <a-col v-if="isAdmin" :xs="24" :md="12">
          <SpaceRankAnalyze />
        </a-col>
      </template>
    </a-row>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import SpaceUsageAnalyze from '@/components/analyze/SpaceUsageAnalyze.vue'
import SpaceCategoryAnalyze from '@/components/analyze/SpaceCategoryAnalyze.vue'
import SpaceTagAnalyze from '@/components/analyze/SpaceTagAnalyze.vue'
import SpaceSizeAnalyze from '@/components/analyze/SpaceSizeAnalyze.vue'
import SpaceUserAnalyze from '@/components/analyze/SpaceUserAnalyze.vue'
import SpaceRankAnalyze from '@/components/analyze/SpaceRankAnalyze.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const route = useRoute()

/** 空间 id(公共图库/全部空间分析时为 undefined) */
const spaceId = computed(() => {
  // 两种来源:空间详情页跳转时走 query(?spaceId=xx),路由里也可能带 params
  const fromQuery = route.query.spaceId
  const fromParams = route.params.id
  return (fromQuery ? String(fromQuery) : fromParams ? String(fromParams) : undefined)
})

/** 是否分析全部空间(仅管理员) */
const queryAll = computed(() => !!route.query.queryAll)

/** 是否分析公共图库(仅管理员) */
const queryPublic = computed(() => !!route.query.queryPublic)

/** 是否管理员(排行分析仅管理员可见) */
const loginUserStore = useLoginUserStore()
const isAdmin = computed(() => loginUserStore.loginUser?.userRole === 'admin')

/** 是否明确了分析范围;三者皆空时不应发起任何分析请求 */
const hasScope = computed(() => !!(spaceId.value || queryAll.value || queryPublic.value))
</script>

<style scoped>
.space-analyze-page {
  max-width: var(--page-wide);
  margin: 0 auto;
}

.page-header {
  margin-bottom: 16px;
}

.page-header h1 {

  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
}

.scope {
  font-size: 16px;
  font-weight: 400;
  color: var(--mist);
}
</style>
