<template>
  <!-- 管理后台子导航:用户管理 / 图片管理 / 空间管理 / 分类标签,胶囊选中态与顶部菜单一致 -->
  <nav v-pointer-glow class="admin-nav">
    <RouterLink
      to="/admin/userManage"
      class="admin-nav-item"
      :class="{ active: activeKey === 'user' }"
    >
      <UserOutlined />
      <span>用户管理</span>
    </RouterLink>
    <RouterLink
      to="/admin/pictureManage"
      class="admin-nav-item"
      :class="{ active: activeKey === 'picture' }"
    >
      <PictureOutlined />
      <span>图片管理</span>
    </RouterLink>
    <RouterLink
      to="/admin/spaceManage"
      class="admin-nav-item"
      :class="{ active: activeKey === 'space' }"
    >
      <AppstoreOutlined />
      <span>空间管理</span>
    </RouterLink>
    <RouterLink
      to="/admin/categoryTagManage"
      class="admin-nav-item"
      :class="{ active: activeKey === 'categoryTag' }"
    >
      <TagsOutlined />
      <span>分类标签</span>
    </RouterLink>
  </nav>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import {
  AppstoreOutlined,
  PictureOutlined,
  TagsOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'

const route = useRoute()

/** 子页面(表单/审核)也高亮对应的管理项 */
const activeKey = computed(() => {
  if (route.path.startsWith('/admin/userManage') || route.path.startsWith('/admin/userForm')) {
    return 'user'
  }
  if (
    route.path.startsWith('/admin/pictureManage') ||
    route.path.startsWith('/admin/pictureReview')
  ) {
    return 'picture'
  }
  if (route.path.startsWith('/admin/spaceManage')) {
    return 'space'
  }
  if (route.path.startsWith('/admin/categoryTagManage')) {
    return 'categoryTag'
  }
  return ''
})
</script>

<style scoped>
.admin-nav {
  display: flex;
  gap: 8px;
  margin-bottom: 24px;
  padding: 6px;
  background: var(--panel-bg);
  -webkit-backdrop-filter: blur(12px);
  backdrop-filter: blur(12px);
  border: 1px solid var(--panel-border);
  border-radius: 980px;
  width: fit-content;
  transform-origin: bottom center;
}

.admin-nav-item {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 20px;
  border: 1px solid transparent;
  border-radius: 980px; /* 胶囊 */
  font-size: 14px;
  color: var(--mist);
  text-decoration: none;
  transition:
    background-color 0.25s ease,
    border-color 0.25s ease,
    color 0.25s ease,
    transform 0.25s var(--ease-scroll);
}

.admin-nav-item:hover {
  color: var(--azure);
  border-color: var(--azure);
  background: rgba(255, 255, 255, 0.85);
  transform: translateY(-3px) scale(1.04);
}

/* 选中:石青文字 + 淡青胶囊 */
.admin-nav-item.active {
  color: var(--azure);
  border-color: var(--azure);
  background: var(--azure-soft);
  font-weight: 500;
}

.admin-nav-item.active:hover {
  background: var(--azure-hover);
}
</style>
