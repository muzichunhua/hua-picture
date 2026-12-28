import { createRouter, createWebHistory } from 'vue-router'
import type { Component } from 'vue'
import { markRaw } from 'vue'
import {
  AppstoreOutlined,
  CompassOutlined,
  HomeOutlined,
  PictureOutlined,
  StarOutlined,
} from '@ant-design/icons-vue'
import BasicLayout from '@/layouts/BasicLayout.vue'
import UserLayout from '@/layouts/UserLayout.vue'
import HomeView from '@/views/HomeView.vue'
import { useLoginUserStore } from '@/stores/useLoginUserStore'

declare module 'vue-router' {
  interface RouteMeta {
    /** 菜单标题:有值才会进入顶部导航菜单 */
    title?: string
    /** 菜单图标 */
    icon?: Component
    /** 访问权限:public 无需登录 / login 需登录 / admin 仅管理员(默认 public) */
    access?: 'public' | 'login' | 'admin'
  }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      // 主站页面:带页头页脚的布局
      path: '/',
      name: 'basicLayout',
      component: BasicLayout,
      children: [
        {
          path: '',
          name: 'home',
          component: HomeView,
          meta: { title: '首页', icon: markRaw(HomeOutlined) },
        },
        {
          path: 'explore',
          name: 'explore',
          component: () => import('@/views/ExploreView.vue'),
          meta: { title: '发现', icon: markRaw(CompassOutlined) },
        },
        {
          path: 'gallery',
          name: 'gallery',
          component: () => import('@/views/GalleryView.vue'),
          meta: { title: '作品', icon: markRaw(PictureOutlined), access: 'login' },
        },
        {
          // 我的收藏:点过收藏的图片
          path: 'favorites',
          name: 'favorites',
          component: () => import('@/views/FavoritePicturePage.vue'),
          meta: { title: '收藏', icon: markRaw(StarOutlined), access: 'login' },
        },
        {
          // 我的空间:私有空间 + 团队空间入口,出现在顶部菜单
          path: 'space/my',
          name: 'spaceMy',
          component: () => import('@/views/space/MySpacePage.vue'),
          meta: { title: '空间', icon: markRaw(AppstoreOutlined), access: 'login' },
        },
        {
          // 创建/编辑空间页(编辑带 ?id=)
          path: 'space/add',
          name: 'spaceAdd',
          component: () => import('@/views/space/AddSpacePage.vue'),
          meta: { access: 'login' },
        },
        {
          // 空间分析页(管理员可通过 ?queryPublic=1 / ?queryAll=1 分析公共图库/全部空间)
          path: 'space/analyze',
          name: 'spaceAnalyzeGlobal',
          component: () => import('@/views/space/SpaceAnalyzePage.vue'),
          meta: { access: 'admin' },
        },
        {
          // 空间详情:图片浏览 + 权限操作入口
          path: 'space/:id',
          name: 'spaceDetail',
          component: () => import('@/views/space/SpaceDetailPage.vue'),
          meta: { access: 'login' },
        },
        {
          // 空间成员管理
          path: 'space/:id/members',
          name: 'spaceMembers',
          component: () => import('@/views/space/SpaceUserManagePage.vue'),
          meta: { access: 'login' },
        },
        {
          // 空间分析
          path: 'space/:id/analyze',
          name: 'spaceAnalyze',
          component: () => import('@/views/space/SpaceAnalyzePage.vue'),
          meta: { access: 'login' },
        },
        {
          // 图片详情:不设 title,不出现在顶部菜单
          path: 'picture/:id',
          name: 'pictureDetail',
          component: () => import('@/views/PictureDetailPage.vue'),
        },
        {
          // 编辑图片页:入口在详情页/图片管理页,不出现在顶部菜单
          path: 'picture/:id/edit',
          name: 'pictureEdit',
          component: () => import('@/views/PictureEditPage.vue'),
          meta: { access: 'login' },
        },
        {
          // 上传作品页(带 ?id= 为更换图片):入口在作品页/图片管理页,不出现在顶部菜单
          path: 'upload',
          name: 'uploadPicture',
          component: () => import('@/views/UploadPicturePage.vue'),
          meta: { access: 'login' },
        },
        {
          // 个人中心:编辑自己的资料
          path: 'profile',
          name: 'userProfile',
          component: () => import('@/views/user/UserProfilePage.vue'),
          meta: { access: 'login' },
        },
        {
          // 回收站:删除的图片保留 7 天,入口在头像下拉
          path: 'recycle',
          name: 'recycleBin',
          component: () => import('@/views/RecycleBinPage.vue'),
          meta: { access: 'login' },
        },
        {
          // 管理页不进顶部菜单,入口在头像下拉「管理后台」+ 页内子导航
          path: 'admin/userManage',
          name: 'adminUserManage',
          component: () => import('@/views/admin/UserManagePage.vue'),
          meta: { access: 'admin' },
        },
        {
          // 新增/编辑用户表单页
          path: 'admin/userForm',
          name: 'adminUserForm',
          component: () => import('@/views/admin/UserFormPage.vue'),
          meta: { access: 'admin' },
        },
        {
          path: 'admin/pictureManage',
          name: 'adminPictureManage',
          component: () => import('@/views/admin/PictureManagePage.vue'),
          meta: { access: 'admin' },
        },
        {
          path: 'admin/spaceManage',
          name: 'adminSpaceManage',
          component: () => import('@/views/admin/SpaceManagePage.vue'),
          meta: { access: 'admin' },
        },
        {
          // 分类与标签配置:管理员维护上传/编辑/筛选用到的选项
          path: 'admin/categoryTagManage',
          name: 'adminCategoryTagManage',
          component: () => import('@/views/admin/CategoryTagManagePage.vue'),
          meta: { access: 'admin' },
        },
        {
          // 审核图片页
          path: 'admin/pictureReview/:id',
          name: 'adminPictureReview',
          component: () => import('@/views/admin/PictureReviewPage.vue'),
          meta: { access: 'admin' },
        },
        {
          // 无权限提示页
          path: 'noAuth',
          name: 'noAuth',
          component: () => import('@/views/NoAuthView.vue'),
        },
      ],
    },
    {
      // 登录 / 注册页:独立居中布局,不带页头
      path: '/user',
      name: 'userLayout',
      component: UserLayout,
      children: [
        {
          path: 'login',
          name: 'userLogin',
          component: () => import('@/views/user/UserLoginPage.vue'),
        },
        {
          path: 'register',
          name: 'userRegister',
          component: () => import('@/views/user/UserRegisterPage.vue'),
        },
      ],
    },
    {
      // 兜底:访问不存在的地址时,直接回到首页
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
})

/**
 * 全局权限守卫:根据路由 meta.access 统一校验拦截,
 * 页面组件内无需再写权限判断代码。
 * - login:未登录跳登录页,登录后回跳原页面
 * - admin:未登录跳登录页;已登录非管理员跳无权限页
 */
router.beforeEach(async (to) => {
  const loginUserStore = useLoginUserStore()
  // 刷新后 store 为空,先恢复登录态(已登录时直接复用,不重复请求)
  if (!loginUserStore.loginUser) {
    await loginUserStore.getLoginUser()
  }
  const user = loginUserStore.loginUser
  const access = to.meta.access ?? 'public'
  if (access === 'login' && !user) {
    return { path: '/user/login', query: { redirect: to.fullPath } }
  }
  if (access === 'admin') {
    if (!user) {
      return { path: '/user/login', query: { redirect: to.fullPath } }
    }
    if (user.userRole !== 'admin') {
      return { path: '/noAuth' }
    }
  }
  return true
})

export default router
