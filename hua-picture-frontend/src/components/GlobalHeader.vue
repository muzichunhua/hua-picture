<template>
  <div id="global-header" class="global-header">
    <!-- 左侧:logo + 品牌名,固定不收缩 -->
    <RouterLink to="/" v-pointer-glow class="logo">
      <img class="logo-mark" src="@/assets/logo.jpg" alt="logo" />
      <span class="logo-text">华图</span>
    </RouterLink>

    <!-- 中间:菜单,自适应剩余宽度;放不下时 antd 自动折叠成 "⋯" 下拉 -->
    <a-menu
      v-model:selectedKeys="current"
      mode="horizontal"
      :items="items"
      class="header-menu glass-dock"
    />

    <!-- 右侧:已登录显示用户信息,未登录显示登录按钮,固定不收缩 -->
    <a-dropdown v-if="loginUserStore.loginUser" :trigger="['click']" class="user-dropdown">
      <div class="user-info">
        <a-avatar :src="loginUserStore.loginUser.userAvatar" :size="32">
          {{ avatarText }}
        </a-avatar>
        <span class="user-name">
          {{ loginUserStore.loginUser.userName || loginUserStore.loginUser.userAccount }}
        </span>
      </div>
      <template #overlay>
        <a-menu @click="handleMenuClick">
          <a-menu-item key="profile">
            <UserOutlined />
            <span>个人中心</span>
          </a-menu-item>
          <a-menu-item key="favorites">
            <StarOutlined />
            <span>我的收藏</span>
          </a-menu-item>
          <a-menu-item key="recycle">
            <DeleteOutlined />
            <span>回收站</span>
          </a-menu-item>
          <a-menu-item v-if="loginUserStore.loginUser.userRole === 'admin'" key="admin">
            <SettingOutlined />
            <span>管理后台</span>
          </a-menu-item>
          <a-menu-item key="logout">
            <LogoutOutlined />
            <span>退出登录</span>
          </a-menu-item>
        </a-menu>
      </template>
    </a-dropdown>
    <a-button
      v-else
      v-magnetic
      type="primary"
      shape="round"
      class="login-btn"
      @click="router.push('/user/login')"
    >
      登录
    </a-button>
  </div>
</template>

<script lang="ts" setup>
import { computed, h } from 'vue'
import type { Component } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  DeleteOutlined,
  LogoutOutlined,
  SettingOutlined,
  StarOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'
import type { MenuProps } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

/** 根据路由 meta.access 判断当前用户是否可见该菜单项 */
const hasAccess = (access: 'public' | 'login' | 'admin') => {
  const user = loginUserStore.loginUser
  if (access === 'login') {
    return !!user
  }
  if (access === 'admin') {
    return user?.userRole === 'admin'
  }
  return true
}

/**
 * 顶部菜单:由路由 meta 自动生成(有 title 的路由才会出现),
 * 并按 meta.access 过滤,无权限的菜单项自动隐藏,无需维护第二份配置。
 * 管理入口(用户管理/图片管理)注册在主菜单之后,自然排在末尾。
 */
const items = computed<MenuProps['items']>(() =>
  router
    .getRoutes()
    .filter((r) => r.meta.title && hasAccess(r.meta.access ?? 'public'))
    .map((r) => ({
      key: r.path,
      icon: r.meta.icon ? () => h(r.meta.icon as Component) : undefined,
      label: r.meta.title,
      title: r.meta.title,
    })),
)

// 选中项与当前路由双向同步:点菜单跳路由,路由变化时高亮跟随
const current = computed<NonNullable<MenuProps['selectedKeys']>>({
  get: () => [route.path],
  set: (keys) => {
    router.push(String(keys[0] ?? '/'))
  },
})

/** 头像兜底文字:取用户名或账号首字符 */
const avatarText = computed(() => {
  const name = loginUserStore.loginUser?.userName || loginUserStore.loginUser?.userAccount
  return name ? name.slice(0, 1) : 'U'
})

/** 用户下拉菜单:个人中心 / 回收站 / 管理后台 / 退出登录 */
const handleMenuClick = ({ key }: { key: string | number }) => {
  if (key === 'profile') {
    router.push('/profile')
  } else if (key === 'favorites') {
    router.push('/favorites')
  } else if (key === 'recycle') {
    router.push('/recycle')
  } else if (key === 'admin') {
    router.push('/admin/userManage')
  } else if (key === 'logout') {
    loginUserStore.userLogout()
  }
}
</script>

<style scoped>
.global-header {
  display: flex;
  align-items: center;
  gap: 16px;
  height: 100%;
  line-height: normal;
}

/* 左侧 logo:原 logo 图 + 宋体品牌名 */
.logo {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  text-decoration: none;
}

.logo-mark {
  display: block;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  object-fit: cover;
}

.logo-text {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--ink);
}

/* 右侧登录按钮固定不收缩 */
.login-btn {
  flex-shrink: 0;
  font-weight: 500;
}

/* 已登录用户信息区 */
.user-dropdown {
  flex-shrink: 0;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 0 4px;
}

.user-name {
  font-size: 14px;
  color: var(--ink);
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 中间菜单:占满剩余宽度、内容居中,空间不足时由 antd 折叠溢出项 */
.header-menu {
  flex: 1 1 auto;
  min-width: 0;
  align-self: center;
  height: 50px;
  justify-content: center;
  background: transparent;
  border-bottom: none;
  font-family: var(--font-ui);
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
  font-size: 16px;
  line-height: 50px;
}

/* 去掉选中项底部的 ink bar */
.header-menu :deep(.ant-menu-item::after),
.header-menu :deep(.ant-menu-submenu::after) {
  display: none;
}

/*
 * antd 有条规则 `.ant-layout-header .ant-menu { line-height: inherit }`,
 * 会把菜单行高压回头部(我们设了 normal),导致胶囊只包住文字。
 * 菜单本身撑满头部高度,菜单项用 flex 垂直居中,摆脱行高的影响。
 */
.header-menu :deep(.ant-menu-item),
.header-menu :deep(.ant-menu-submenu-title) {
  top: 0;
  margin-top: 0;
  margin-inline: 3px;
  padding-inline: 18px;
  height: 38px;
  line-height: 38px;
  display: inline-flex;
  transform-origin: bottom center;
  align-items: center;
  border: 1px solid transparent;
  border-radius: 980px; /* 胶囊 */
  color: var(--mist);
  font-size: 14px;
  transition:
    background-color 0.25s ease,
    border-color 0.25s ease,
    color 0.25s ease,
    transform 0.25s var(--ease-scroll);
}

/* 胶囊加宽后,图标和文字的间距也跟着放大 */
.header-menu :deep(.ant-menu-item .anticon) {
  margin-inline-end: 8px;
}

/* 悬停:石青描边 + 微微上浮,与检索胶囊一致 */
.header-menu :deep(.ant-menu-item:hover),
.header-menu :deep(.ant-menu-submenu-title:hover) {
  color: var(--azure);
  border-color: var(--azure);
  background: rgba(255, 255, 255, 0.85);
  transform: translateY(-4px) scale(1.06);
}

/* 选中:石青文字 + 淡青胶囊 */
.header-menu :deep(.ant-menu-item-selected),
.header-menu :deep(.ant-menu-submenu-selected > .ant-menu-submenu-title) {
  color: var(--azure);
  border-color: var(--azure);
  background: var(--azure-soft);
  font-weight: 500;
  transform: translateY(-2px) scale(1.03);
}

.header-menu :deep(.ant-menu-item-selected:hover) {
  color: var(--azure);
  border-color: var(--azure);
  background: var(--azure-hover);
  transform: translateY(-4px) scale(1.06);
}
</style>
