# 华图图库(hua-picture)

一个前后端分离的图片分享与管理平台:用户可以上传图片、管理个人作品、创建私有/团队空间;管理员可以审核图片、管理用户与空间,并在后台自定义分类与标签。

项目前端采用「青绿画卷」视觉风格(绢底、墨字、石青主色、磨砂面板),后端基于 Spring Boot 3 + MyBatis-Plus + Sa-Token + Redis。

## 功能特性

### 用户侧
- 图片上传与编辑:支持填写名称、简介、选择分类与标签(标签只能从管理员配置的列表中多选)
- 图片浏览与搜索:首页、发现页瀑布流展示,支持按分类、标签、名称/简介搜索,详情页可下载原图
- 我的作品:查看、编辑、删除自己的作品
- 回收站:删除的图片保留 7 天,期间可恢复或彻底删除,过期由定时任务自动清理
- 空间:支持私有空间与团队空间,团队空间可管理成员与角色权限
- 空间分析:按分类、标签、大小、用户等维度统计空间图片用量
- 个人中心:修改昵称、头像、简介等资料
- 账号体系:账号密码登录、图形验证码、邮箱验证码注册、登录失败防暴破

### 管理侧
- 图片审核:待审核图片通过/拒绝,发现页只展示已过审图片
- 图片管理:查看、编辑、删除全站图片
- 用户管理:新增(随机初始密码)、编辑、封禁/解封
- 空间管理:查看与管理全站空间
- **分类与标签管理**:在「管理后台 -> 分类标签」自由新增、编辑、删除分类与标签;改名会同步更新已有图片,删除分类会清空图片上的该分类,删除标签会从图片标签中移除(不会删除图片本身)
- 全空间分析:管理员可分析公共图库或全部空间

### 安全与限制
- 登录态统一以 Sa-Token 为准,不再信任客户端可伪造的请求体权限字段
- 密码使用 BCrypt 哈希,兼容存量 MD5 自动升级;失败次数过多触发验证码/临时锁定
- 普通用户单张图片上限 20MB,管理员 50MB;普通用户累计上传上限 300MB
- 上传图片校验文件后缀与文件头魔数(JPEG / PNG / WebP)
- 搜索接口限流,分页参数归一化(每页最多 50 条)
- Cookie 设置 HttpOnly / SameSite,生产环境可开启 Secure 与 CSP 安全响应头

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 前端 | Vue 3、Vite 8、TypeScript、Pinia、Vue Router、Ant Design Vue 4、Axios |
| 后端 | Java 17、Spring Boot 3.5、MyBatis-Plus 3.5、Sa-Token 1.44、Redis、Caffeine、Hutool、Knife4j(OpenAPI3) |
| 数据库 | MySQL 8.0(需支持 ngram 全文解析器与 JSON_TABLE) |
| 存储 | 腾讯云 COS(图片存储) |
| 部署 | Nginx 反向代理 + 安全响应头,配置参考 `deploy/nginx/` |

## 项目结构

```text
hua_picture/
├── hua-picture-backend/          # Spring Boot 后端
│   ├── sql/
│   │   ├── create_table.sql      # 全量建表脚本(含分类/标签表与种子数据)
│   │   └── migrate_existing_db.sql # 存量库增量迁移脚本(保留现有数据,可重复执行)
│   ├── src/main/java/com/example/huapicturebackend/
│   │   ├── controller/           # 接口层:Picture / User / Space / SpaceAnalyze / SpaceUser / Category / Tag / File
│   │   ├── service/              # 业务层及实现
│   │   ├── manager/              # 文件上传、缓存、权限、限流、密码哈希、客户端 IP 等
│   │   ├── mapper/               # MyBatis-Plus Mapper
│   │   ├── model/                # entity / dto / vo / enums
│   │   ├── config/               # CORS、COS、Sa-Token、安全响应头等配置
│   │   ├── aop/                  # 权限校验切面
│   │   └── job/                  # 回收站定时清理任务
│   └── src/main/resources/
│       ├── application.yaml      # 公共配置(本地/生产敏感配置不打包)
│       └── mapper/PictureMapper.xml
├── hua-picture-frontend/         # Vue 3 前端
│   ├── src/
│   │   ├── api/                  # 由 OpenAPI 生成的接口客户端
│   │   ├── components/           # 公共组件(导航、图片卡片、山水背景等)
│   │   ├── composables/          # 组合式函数(瀑布流分栏、动效)
│   │   ├── directives/           # 自定义指令(reveal / pointer-glow / magnetic)
│   │   ├── layouts/              # 页面布局
│   │   ├── router/               # 路由与权限守卫
│   │   ├── stores/               # Pinia 状态(登录用户、分类标签)
│   │   ├── assets/               # 全局样式与设计变量
│   │   └── views/                # 页面(首页、发现、上传、编辑、空间、管理后台等)
│   └── vite.config.ts
├── deploy/nginx/                 # Nginx 站点与安全响应头配置参考
└── docs/                         # 项目文档
```

## 快速开始

### 1. 环境要求

- JDK 17+
- Maven 3.9+
- Node.js 22.18+ 或 24.12+(见前端 `package.json` 的 `engines`)
- MySQL 8.0
- Redis
- 一个腾讯云 COS 存储桶(用于图片上传;本地开发也需要配置)

### 2. 初始化数据库

- 全新部署:在 MySQL 中执行 `hua-picture-backend/sql/create_table.sql`
- 已有数据的旧库升级:执行 `hua-picture-backend/sql/migrate_existing_db.sql`(脚本只补列/补索引/补表,可重复执行)

### 3. 配置后端

`application.yaml` 默认激活 `local` profile,并约定本地敏感配置放在 `application-local.yaml`(该文件已被 `.gitignore` 忽略,不会提交到仓库)。请参考下方示例在 `hua-picture-backend/src/main/resources/` 下自行创建 `application-local.yaml`:

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/hua_picture
    username: root
    password: your-mysql-password

cos:
  client:
    host: https://your-bucket.cos.ap-guangzhou.myqcloud.com
    region: ap-guangzhou
    bucket: your-bucket-1250000000
    secret-id: your-secret-id
    secret-key: your-secret-key
```

生产环境使用 `application-prod.yaml`(同样不入库),数据库、Redis、COS、邮箱等敏感项通过环境变量注入,变量名见 `application-prod.yaml` 中的 `${...}` 占位符,例如 `DB_HOST`、`DB_USERNAME`、`DB_PASSWORD`、`REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`、`COS_SECRET_ID`、`COS_SECRET_KEY`、`COS_BUCKET`、`COS_REGION`、`COS_HOST`、`MAIL_USERNAME`、`MAIL_PASSWORD`、`CORS_ALLOWED_ORIGINS`、`SA_TOKEN_COOKIE_SECURE`、`SECURITY_CSP_ENABLED`、`SECURITY_SECURE_COOKIE`。

> 注意:`application-local.yaml` 与 `application-prod.yaml` 已在 `.gitignore` 中排除,且 Maven 打包时会排除它们,请勿将真实密钥提交到仓库。

### 4. 启动后端

```bash
cd hua-picture-backend
mvn clean package -DskipTests
java -jar target/hua-picture-backend-0.0.1-SNAPSHOT.jar
```

后端默认端口 `8123`,接口前缀 `/api`,启动后可访问接口文档(Knife4j):`http://localhost:8123/api/doc.html`。

### 5. 启动前端

```bash
cd hua-picture-frontend
npm install
npm run dev
```

开发环境 Vite 已配置代理,将 `/api` 转发到 `http://localhost:8123`。前端构建与检查命令:

```bash
npm run build        # 类型检查 + 生产构建
npm run type-check   # vue-tsc 类型检查
npm run lint         # oxlint + eslint
npm run format       # prettier 格式化 src/
```

## 核心接口概览

所有接口以 `/api` 为前缀,统一返回 `{ code, data, message }`。

| 模块 | 路径 | 说明 |
| --- | --- | --- |
| 图片 | `POST /api/picture/upload` | 上传/替换图片(带 `id` 为替换) |
| 图片 | `POST /api/picture/edit` | 编辑图片信息 |
| 图片 | `POST /api/picture/delete` | 删除图片(进回收站) |
| 图片 | `POST /api/picture/list/page/vo` | 分页查询图片 VO |
| 图片 | `POST /api/picture/list/page/vo/cache` | 带缓存的公开列表查询 |
| 图片 | `POST /api/picture/review` | 管理员审核图片 |
| 图片 | `POST /api/picture/recycle/list` / `restore` / `delete` | 回收站列表、恢复、彻底删除 |
| 图片 | `GET /api/picture/tag_category` | 获取管理员配置的分类与标签列表 |
| 分类 | `GET /api/category/list`、`POST /api/category/add` / `update` / `delete` | 管理员维护分类 |
| 标签 | `GET /api/tag/list`、`POST /api/tag/add` / `update` / `delete` | 管理员维护标签 |
| 用户 | `POST /api/user/register` / `login` / `logout`、`GET /api/user/get/login` | 注册、登录、退出、获取当前用户 |
| 空间 | `POST /api/space/add` / `delete` / `update` / `edit`、`GET /api/space/get` | 空间管理 |
| 空间成员 | `/api/spaceUser/*` | 团队空间成员管理 |
| 空间分析 | `/api/space/analyze/*` | 按分类/标签/大小/用户等维度分析 |
| 文件 | `/api/file/*` | 图片下载、上传代理等 |

完整接口以 Knife4j 文档或前端 `src/api/` 生成文件为准。

## 配置说明

- 后端公共配置:`hua-picture-backend/src/main/resources/application.yaml`
- 本地/生产敏感配置:`application-local.yaml`、`application-prod.yaml`(不入库)
- 前端开发代理:`hua-picture-frontend/vite.config.ts`
- Nginx 站点与安全响应头参考:`deploy/nginx/hua-picture-site.conf`、`deploy/nginx/security_headers.conf`
- 前端 OpenAPI 生成配置:`hua-picture-frontend/openapi2ts.config.ts`

## 贡献与开发约定

- 提交信息请使用中文描述「做了什么 + 为什么」,可参考 `git log` 中的历史提交格式
- 前端代码提交前建议执行 `npm run format` 与 `npm run type-check`
- 后端代码提交前建议执行 `mvn -q compile`(单元测试依赖本地 MySQL/Redis/COS 配置)
- 不要提交 `application-local.yaml`、`application-prod.yaml` 等包含密钥的文件

## 文档

- `docs/` 目录(首页内容策划等)
- `hua-picture-frontend/docs/home-content.md`
