<template>
  <a-config-provider :theme="theme" :locale="zhCN">
    <div id="app">
      <!-- 由路由决定使用哪个布局:BasicLayout(带页头)或 UserLayout(登录/注册) -->
      <router-view />
    </div>
  </a-config-provider>
</template>

<script setup lang="ts">
import zhCN from 'ant-design-vue/es/locale/zh_CN'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'

// antd 组件内置文案(确定/取消、分页、空状态等)统一中文,日期组件随 dayjs 中文
dayjs.locale('zh-cn')

/** 青绿画卷主题:让 antd 组件的主色跟随设计系统 */
const theme = {
  token: {
    colorPrimary: '#2e5f8f', // 石青
    colorError: '#a63b2f', // 印泥红
    colorSuccess: '#3e8e6e', // 石绿
    colorWarning: '#b07a4f', // 赭石
    colorBgLayout: '#f7f6f1', // 绢
    borderRadius: 8,
  },
}
</script>
