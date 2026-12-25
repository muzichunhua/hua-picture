# hua-picture-frontend

华图图库前端,基于 Vue 3 + Vite + TypeScript + Pinia + Ant Design Vue 4。

完整项目介绍、功能特性与后端配置请见仓库根目录的 [README.md](../README.md)。

## 开发环境

```bash
npm install
npm run dev
```

开发环境已将 `/api` 代理到 `http://localhost:8123`(见 `vite.config.ts`)。

## 常用脚本

```bash
npm run build        # 类型检查 + 生产构建
npm run type-check   # vue-tsc --build
npm run lint         # oxlint + eslint
npm run format       # prettier 格式化 src/
npm run openapi2ts   # 根据后端 OpenAPI 重新生成 src/api 接口文件
```

## 目录说明

- `src/api/`:由 OpenAPI 生成的接口客户端
- `src/components/`:公共组件(导航、图片卡片、山水背景等)
- `src/composables/`、`src/directives/`:组合式函数与自定义动效指令
- `src/layouts/`:页面布局
- `src/router/`:路由与权限守卫(`meta.access`: `public` / `login` / `admin`)
- `src/stores/`:Pinia 状态(登录用户、分类标签)
- `src/assets/main.css`:全局设计变量与公共样式
- `src/views/`:页面(首页、发现、上传、编辑、空间、管理后台等)

## 推荐 IDE 配置

[VS Code](https://code.visualstudio.com/) + [Vue (Official)](https://marketplace.visualstudio.com/items?itemName=Vue.volar)
