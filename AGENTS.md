# 拾叶 / Shiika 协作规则

本文件适用于仓库内所有协作 Agent，包括 Codex 和 Antigravity。开始工作前，先核对当前阶段、任务范围和对应的权威文档。

## 权威文档分工

- [docs/SPEC.md](docs/SPEC.md)（v0.2）规定功能边界、数据库 Schema、路线 B 架构和 ETL 规范。
- [docs/DESIGN.md](docs/DESIGN.md) 规定视觉与交互。**所有 `:app` UI 开发与修改必须严格遵循 `docs/DESIGN.md`**，包括 Compose 原生壳、WebView 正文、弹窗、底板和过渡动效。
- [docs/PROJECT_BOARD.md](docs/PROJECT_BOARD.md) 记录阶段里程碑、验收结果和 R1–R7 高优先级风险。按当前阶段交付，保留已通过的验收条件。

## 界面规则

- 按 DESIGN §2.1 使用素白宣、浅竹青、静夜墨三套色板。切换阅读主题时，Compose 顶栏、底栏、弹窗和底板必须与 WebView 正文同步切换。禁用动态壁纸取色和重阴影。
- 读者界面纯中文、零英文，随简繁设置切换。检查按钮、提示、空态、读屏描述和枚举映射，禁止露出 `Aa`、`SHI` 等英文或程序标识。中文禁止机械斜体，包括 `.poem-attribution`。
- 单屏醒目的朱印焦点 ≤ 2 处。列表作者与计数不用朱红。文库和检索去掉默认 Material 3 `FilterChip` 堆叠，底部导航以中文标签和 `12dp × 1.5dp` 朱红短线指示选中态，禁用默认椭圆胶囊。
- 阅读页按 DESIGN §5.3 保持极简。顶栏只留返回、横竖排、简繁、字号，不重复诗题。作品集与体裁置于文末落款，小序无粗红边，作者和词牌无网页式实线下划线。底栏用轻量中文操作「收藏 / 已藏」「校记」「批注」「诗笺」，按阶段接通。

## 架构、隐私与回归红线

- **数据访问（R6）**　`:app` 严禁直接访问 Room DAO。所有读写统一走 `:core:data` 的 Repository 接口。`PoemDao`、`LibraryDao` 和数据库工厂访问方法保持 `internal`。
- **隐私与外联**　严禁引入 GMS 依赖。冷启动后，在 `PrivacyConsentManager` 确认用户同意前，禁止发起任何网络请求。即使已同意，WebView 仍须通过 `WebViewAssetLoader` 加载本地资源，以 HTTP 403 拦截外部请求并保留 CSP，始终零外联。
- **选区与偏移（R1）**　`ShiikaWebView` 的两个 `startActionMode` 签名均须保留选区手柄并清空系统菜单。`TreeWalker` 排除非正文节点，按 UTF-16 计算偏移，含代理对的结果也须与 `TextAnchor.from()` 100% 吻合。`vertical-rl` 跨列选区用 `getClientRects()` 的 `firstRect` 定位悬浮条。
- **收藏夹与书签（R2）**　软删除收藏夹时，必须在同一 `@Transaction` 内联动软删除同一用户的活跃书签。全部书签读查询必须 `JOIN folders`，同时过滤两表的所有者和软删除状态，确保历史孤儿书签不可见。

## API 30 WebView 动效守则

所有纯 Compose 路由按 DESIGN §6.1 启用平滑过渡。顶级标签切换采用交叉淡入淡出，详情页采用轻幅上浮与淡入，返回时对称过渡。尊重系统「移除动画」设置。

含 `ShiikaWebView` 的阅读页（`Routes.POEM`）必须单独处理进出场。**严禁对 WebView 容器直接施加 `graphicsLayer { alpha }`**，以免触发 API 30 / WebView 83 的 DrawGL 合成白屏。使用纯位移，或让上层素纸遮罩淡出，保持 WebView 容器不透明。不得为规避白屏而全局关闭动效。

## UI 交付门禁

任何 UI 适配或新增页面，均须在模拟器或真机上实际运行并截图，逐项对照 [docs/DESIGN.md §7](docs/DESIGN.md) 的 10 条标准记录验收结果。检查路由过渡、阅读页白屏、选区手柄与跨列定位，确保 R1、R2 零回归。以下三项必须全部通过。

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :core:data:connectedDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest
```
