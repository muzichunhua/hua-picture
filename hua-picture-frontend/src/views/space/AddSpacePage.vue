<template>
  <div class="add-space-page">
    <header class="page-header">
      <h1>{{ isEdit ? '编辑空间' : '创建空间' }}<span class="space-type"> · {{ SPACE_TYPE_MAP[spaceType] }}</span></h1>
    </header>

    <a-card class="form-card frosted-panel">
      <a-form name="spaceForm" layout="vertical" :model="spaceForm" @finish="handleSubmit">
        <a-form-item name="spaceName" label="空间名称" :rules="[{ required: true, message: '请输入空间名称' }]">
          <a-input v-model:value="spaceForm.spaceName" placeholder="例如:我的画室" allow-clear maxlength="30" />
        </a-form-item>
        <a-form-item name="spaceLevel" label="空间级别">
          <a-select
            v-model:value="spaceForm.spaceLevel"
            style="min-width: 180px"
            placeholder="请选择空间级别"
            :options="levelOptions"
          />
        </a-form-item>
        <a-form-item>
          <a-button type="primary" html-type="submit" :loading="loading" style="width: 100%">
            提交
          </a-button>
        </a-form-item>
      </a-form>
    </a-card>

    <!-- 空间级别介绍 -->
    <a-card title="空间级别介绍" class="frosted-panel">
      <a-typography-paragraph v-if="!isAdmin">
        * 普通用户目前仅支持开通普通版,如需升级空间,请联系管理员
      </a-typography-paragraph>
      <a-typography-paragraph v-for="level in spaceLevelList" :key="level.value">
        {{ level.text }}:大小 {{ formatSize(level.maxSize) }},数量 {{ level.maxCount }}
      </a-typography-paragraph>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { message } from 'ant-design-vue'
import {
  addSpaceUsingPost,
  editSpaceUsingPost,
  getSpaceVoByIdUsingGet,
  listSpaceLevelUsingGet,
} from '@/api/spaceController'
import { useRoute, useRouter } from 'vue-router'
import {
  SPACE_LEVEL_ENUM,
  SPACE_LEVEL_OPTIONS,
  SPACE_TYPE_ENUM,
  SPACE_TYPE_MAP,
} from '@/constants/space'
import { formatSize } from '@/utils/format'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

const isAdmin = computed(() => loginUserStore.loginUser?.userRole === 'admin')

/** 空间类别:默认私有,创建团队空间时 URL 带 ?type=1 */
const spaceType = computed(() => {
  if (route.query.type) {
    return Number(route.query.type)
  }
  return SPACE_TYPE_ENUM.PRIVATE
})

/** 编辑模式:URL 带 ?id= 时修改已有空间 */
const isEdit = computed(() => !!route.query.id)
const spaceId = computed(() => (route.query.id ? String(route.query.id) : undefined))

const loading = ref(false)
/** 表单数据:创建时带级别,编辑时只提交名称 */
const spaceForm = reactive<{ spaceName?: string; spaceLevel?: number }>({
  spaceName: '',
  spaceLevel: SPACE_LEVEL_ENUM.COMMON,
})

/** 非管理员只开放普通版 */
const levelOptions = computed(() =>
  isAdmin.value ? SPACE_LEVEL_OPTIONS : SPACE_LEVEL_OPTIONS.filter((o) => o.value === SPACE_LEVEL_ENUM.COMMON),
)

const spaceLevelList = ref<API.SpaceLevel[]>([])

/** 获取空间级别 */
const fetchSpaceLevelList = async () => {
  const res = await listSpaceLevelUsingGet()
  if (res.data.code === 0 && res.data.data) {
    spaceLevelList.value = res.data.data
  } else {
    message.error('获取空间级别失败,' + res.data.message)
  }
}

/** 编辑模式:回填老数据 */
const getOldSpace = async () => {
  if (!spaceId.value) {
    return
  }
  const res = await getSpaceVoByIdUsingGet({ id: spaceId.value as unknown as number })
  if (res.data.code === 0 && res.data.data) {
    const data = res.data.data
    spaceForm.spaceName = data.spaceName || ''
    spaceForm.spaceLevel = data.spaceLevel
  } else {
    message.error('获取空间信息失败,' + res.data.message)
  }
}

onMounted(() => {
  fetchSpaceLevelList()
  getOldSpace()
})

/** 提交表单 */
const handleSubmit = async () => {
  loading.value = true
  let res
  if (spaceId.value) {
    // 更新空间名称
    res = await editSpaceUsingPost({
      id: spaceId.value as unknown as number,
      spaceName: spaceForm.spaceName,
    })
  } else {
    // 创建空间
    res = await addSpaceUsingPost({
      spaceName: spaceForm.spaceName,
      spaceLevel: spaceForm.spaceLevel,
      spaceType: spaceType.value,
    })
  }
  loading.value = false
  if (res.data.code === 0 && res.data.data) {
    message.success(spaceId.value ? '修改成功' : '创建成功')
    // 跳转到空间详情页
    router.push(`/space/${spaceId.value ?? res.data.data}`)
  } else {
    message.error('操作失败,' + res.data.message)
  }
}
</script>

<style scoped>
.add-space-page {
  max-width: var(--page-form);
  margin: 0 auto;
}

.page-header h1 {

  font-family: var(--font-display);
  letter-spacing: 0.04em;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 16px;
}

.space-type {
  font-size: 15px;
  font-weight: 400;
  color: var(--mist);
}

.form-card {
  margin-bottom: 16px;
}
</style>
