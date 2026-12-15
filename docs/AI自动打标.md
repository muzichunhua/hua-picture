# AI 自动打标（阶段 0 + 需求 1）

上传图片后，AI 会读一遍画面，给出题名、归类、题跋和标签。
它是**旁批**，不是自动填写——永远由你决定收不收。

---

## 一、怎么跑起来

### 1. 数据库

执行一次（只需一次）：

```
mysql -u root -p hua_picture < sql/ai_upgrade.sql
```

做了两件事：

- `picture` 表加 5 个 `ai*` 列，存放 AI 建议，和用户填写的正式字段完全隔离
- 新建 `picture_ai_task` 表，记录每次调用的状态、耗时、错误

### 2. 配置密钥

去[阿里云百炼](https://bailian.console.aliyun.com/)开通 `qwen-vl-plus`，拿到 API Key，然后设置环境变量：

```powershell
$env:AI_ENABLED = 'true'
$env:AI_API_KEY = 'sk-xxxxxxxxxxxx'
```

| 变量 | 默认值 | 说明 |
|---|---|---|
| `AI_ENABLED` | `false` | 总开关，关掉时上传流程完全不受影响 |
| `AI_API_KEY` | 空 | DashScope 密钥 |
| `AI_BASE_URL` | `https://dashscope.aliyuncs.com/compatible-mode/v1` | OpenAI 兼容端点 |
| `AI_VISION_MODEL` | `qwen-vl-plus` | 也可换 `qwen-vl-max`（更准、更贵） |

> 密钥只从环境变量读，`application.yaml` 里是空占位符，不会被提交到仓库。

### 3. 启动

```powershell
java -jar target\hua-picture-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

上传一张图，页面不会跳走，而是原地等一会儿，然后出现「旁批」。

---

## 二、为什么这样设计

### 建议与事实分离

这是整个功能最重要的一条约束。

```
picture.aiName / aiCategory / aiTags / aiCaption   ← AI 说的，仅供参考
picture.name   / category   / tags   / introduction ← 用户确认的，唯一事实
```

采纳时**只填补你留空的字段**。你已经写了「春日西湖」，AI 说「春天湖景」也不会覆盖——你的字优先。

代码在 `PictureAiServiceImpl.acceptSuggestion`：

```java
if ((all || fields.contains("name"))
        && StrUtil.isBlank(picture.getName())     // 你留空了
        && StrUtil.isNotBlank(picture.getAiName())) {  // AI 有说法
    update.setName(picture.getAiName());
}
```

> 学习点：AI 产品的信任建立在「可控」上。让用户随时能撤回、能只收一部分，比让 AI 更准更重要。

### 异步 + 幂等

上传接口不能等模型返回（Qwen-VL 通常 2–8 秒）。所以：

```
uploadPicture → 存文件 → 返回 id → 事后触发 AI（不等结果）
                                  ↓
                          aiExecutor 线程池
                                  ↓
                          PictureAiTaskRunner
```

三层拆开是为了解决 Spring Boot 3 的循环依赖：

- `PictureAiServiceImpl` 只做编排（查、采纳、驳回）
- `PictureAiTaskExecutor` 是 `@Async` 代理的边界——**必须经过它，异步才生效**
- `PictureAiTaskRunner` 是纯执行器，只碰 Mapper，不回调 Service

> 学习点：`@Async` 是靠代理实现的。类内部直接 `this.method()` 调用会绕过代理，异步失效。所以另建一个 Bean 专门承载它。

幂等靠 `picture_ai_task` 的唯一键 `(pictureId, taskType)`。重复提交只更新状态，不会重复计费。

### 四道防线应对模型不可靠

LLM 返回的 JSON 经常会「坏」：包在 ```json 代码块里、前后带寒暄、少个引号。`AiManager.parseTagResult` 逐个兜底：

1. 去 markdown 代码围栏
2. 掐头去尾找第一个 `{` 和最后一个 `}`
3. 正则修正未加引号的键
4. 全失败才抛异常，交由任务层记 `FAILED` 并可重试

还有两个基础设施级保护：

- `Semaphore` 限制并发（默认 4），防止批量上传打爆配额
- 指数退避重试（默认 2 次），应对偶发 429/超时

> 学习点：调用 LLM 的代码里，**解析失败路径要比成功路径写得更认真**。真实世界里失败是常态。

### 不打扰

- AI 关着：上传流程一行代码都不受影响（`submitTagTask` 直接 return）
- AI 失败：图片正常保存，只是旁批显示「没能读出来」加一个「再读一次」
- 已驳回：不再出现，不反复推荐

---

## 三、接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/picture/ai/suggestion?pictureId=` | 查建议，前端轮询用 |
| POST | `/picture/ai/accept` | 采纳，body 可指定 `fields` 和 `tags` |
| POST | `/picture/ai/reject` | 驳回 |
| POST | `/picture/ai/retag` | 重新生成 |
| POST | `/picture/ai/retryPending` | 补跑所有待处理（仅管理员）|

### 状态机

```
PENDING(0) ──成功──> SUCCESS(1) ──采纳──> ACCEPTED(3)
    │                    └──────驳回──> REJECTED(4)
    └──失败──> FAILED(2) ──重试──> PENDING(0)
```

---

## 四、前端在哪里

组件：`src/components/PictureAiSuggestion.vue`

视觉上刻意**不做成悬浮卡片**：

| 决定 | 原因 |
|---|---|
| 只用一根 `--line` 细线与正文隔开，无阴影无圆角 | 它是批注，不是弹窗。批注属于画面 |
| 建议内容用 `--font-display`（宋体）| 画卷在说话；按钮用 UI 字体，因为那是你在操作 |
| 唯一强调色是石青 | 全站克制 |
| 生成中两条呼吸的线，不用转圈 | 转圈是焦虑，呼吸是等待 |
| 标签可逐个点选，再点取消 | 收一半也是收 |

接入点：`src/views/UploadPicturePage.vue`。上传成功后不再立即跳转，而是把 `uploadedPictureId` 设上，旁批在那时出现。

---

## 五、可以接着做什么

按学习价值排序：

1. **向量检索（推荐）**：把 `aiCaption` 拿去做 embedding，实现「用一句话找到相似的画」。这是把 AI 从「贴标签」升级到「理解语义」的关键一步。
2. **打分与热度**：用 `picture_ai_task.costMs` 和采纳率做看板，量化 AI 到底帮了多少人。数据是产品迭代的依据。
3. **批量导入**：给管理员一个拖拽区域，一次传 20 张，旁批按队列一个个出结果。
4. **提示词可调**：把 prompt 挪到数据库或配置文件，不改代码就能调效果。这是 A/B 测试的前提。

---

## 六、成本与限额

`qwen-vl-plus` 单张约 ¥0.0015–0.004（取决于分辨率）。
一张图只打一次标，采纳/驳回后不再调用，重复上传同一张不会重复计费。

想省就换 `qwen-vl-plus`（默认），想要效果换 `qwen-vl-max`。

---

## 七、排查

**旁批一直显示「端详中」**
AI 没开启，或 Key 无效。看后端日志有没有 `AI 打标未启用` / `AI 调用失败`。

**接口返回 `Name for argument of type [long] not specified`**
Spring Boot 3 需要 `-parameters` 编译标志。`pom.xml` 里已配置，遇到就 `mvn clean package`（增量编译不会重建 class）。

**接口返回 50000 系统错误**
看 `GlobalExceptionHandler` 打的错误日志，现在它会打印堆栈。
