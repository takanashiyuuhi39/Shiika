# 拾叶 / Shiika — 项目进度、待办与风险看板

- **当前状态**：**Phase 2A 正式验收通过**（基线提交 `15b2e32`）→ 准备进入 **Phase 2B（Antigravity 仅改 `:app`：选词正式悬浮操作条 + 双层离线辞典底板 + 收藏/摘抄/笔记批注 UI + WebView 高亮 + 作者页维基百科缓存卡片）**
- **正式包名**：`me.yuuhi39.shiika`（`debug` 自动追加 `.debug`）
- **权威规范**：`docs/SPEC.md` (v0.2)
- **最后更新**：2026-12-30（总设计师 / 项目总监完成 Phase 2A `15b2e32` 逐行复核与测试报告核验后更新）

---

## 1. 阶段里程碑进度

- [x] **Phase 0**：多模块骨架（`:app`、`:core:data`、`:core:prosody`）、基础双库与 Android 30 模拟器冷启动验证（`cf415d3`）
- [x] **Phase 0.5**：Git 初始化、包名迁移 `me.yuuhi39.shiika`、Room v2 确定性字符串 ID、UUIDv7 + 软删除、Unigram FTS5（1 字/2 字/跨繁简/别名/4 档 Scope）、ETL 四层防污染管线与异常报告、单活静态库切换、Repository 解耦、隐私闸门、`THIRD_PARTY_LICENSES.md` 模板（`7f791b8`，6/6 闸门全通过，AVD 5/5 仪器测试通过）
- [x] **Phase 1A（Codex，仅改 `:core:data` 与测试，`6079b2f` 已验收放行）**：
  - [x] 扩展 `PoetryRepository` 10 个只读查询契约与聚合模型（`PoetryModels.kt`）
  - [x] 清零 **R3**（`AUTHOR` 重定向）与 **R6**（DAO 收紧为 `internal`）
- [x] **Phase 1B（Antigravity，仅改 `:app`，`f666f3e` + `930a8cf` 已验收放行）**：
  - [x] 宣纸素雅风主题、顶层 2 Tab（「文库」+「检索」）、Hoshi 风格 DataStore 全局与本篇稀疏外观覆盖
  - [x] 路线 B WebView 阅读器（横排/真竖排、简繁切换、小序/衬字/异文弹窗、`WebViewAssetLoader` 零外联）
  - [x] **R1 硬性验收点通过**（双签名 `startActionMode` 保留手柄清菜单、`TreeWalker` + `𠮷` 代理对与 `TextAnchor.from()` 100% 吻合、`vertical-rl` 跨列 `firstRect` 定位）
- [x] **Phase 2A（Codex，仅改 `:core:data` 与种子辞典脚本，`15b2e32` 已验收放行）**：
  - [x] `UserLibraryRepository` 完整响应式 `Flow` 查询与增删改（收藏夹增/改名/计数、书签防重切换与类型校验、按诗与全量摘抄/笔记/批注查询与编辑）+ `PoetryRepository.summariesByIds` 批量防 N+1
  - [x] 清零 **R2**（写侧 `@Transaction` 联动软删除名下书签 + 读侧 `JOIN folders` 过滤孤儿记录）
  - [x] 双层离线辞典只读层 `DictionaryRepository`（《萌典》+《康熙字典》双层回退、简繁归一、`filesDir/dict_static.db` 优先、`NOT_INSTALLED` 降级）+ `tools/etl/build_seed_dict.py`（35 词条 / 23 康熙单字 `dict_seed.db`）
  - [x] `RemoteEncyclopediaProvider`（纯 JDK `HttpURLConnection`、隐私闸门离线优先、消歧义页/关键词防串台、`wiki_cache` 落盘与失败静默降级）
- [/] **Phase 2B（Antigravity，仅改 `:app`）**：
  - [ ] 将 R1 选区悬浮条升级为正式操作条（`查辞典 / 摘抄 / 批注 / 分享`）
  - [ ] 双层离线辞典底板（展示《萌典》释义/拼音/注音 +《康熙字典》部首/笔画/古注 + 未安装提示）
  - [ ] 顶层新增「收藏」Tab（收藏夹管理 + 摘抄列表 + 笔记/批注列表）+ 阅读页/作者页收藏按钮与整首笔记/段落批注弹窗
  - [ ] WebView 正文内已有摘抄/批注底色高亮 + 点击批注触发 `onAnnotationClick(noteId)` 打开查看/编辑弹窗
  - [ ] 作者页维基百科缓存卡片（带首次联网隐私同意开关 + 静默降级）+ 真机/API 33+ 触摸拖拽手柄实机复核
- [ ] **Phase 2C（视觉适配专项，Phase 2B 功能验收通过后启动）**
  - **已满足 [docs/DESIGN.md](DESIGN.md) 的部分，适配时保留**
    - 现有路线 B 架构（Compose 原生壳 + WebView 正文）、三套阅读主题骨架、竖排标点与 `vert` / `vrt2` 字形特性。`BilingualText` 已覆盖大部分中文文案，界面无重阴影，已禁用动态壁纸取色。
    - Phase 2B 新增的阅读页底栏、收藏页下划线分栏和左界栏摘抄流，待 2B 功能验收通过后沿用并复核。
  - **Phase 2C 集中适配与验收**
    - [ ] 按 §2.1 逐项对齐素白宣、浅竹青、静夜墨的 Hex 色值与透明度。阅读主题切换时，原生顶栏、底栏、弹窗、底板与 WebView 正文同频联动。
    - [ ] 在 `app/src/main/assets/fonts/` 内置一份霞鹜文楷（`LXGW WenKai` Regular TTF），由 Compose 与 `WebViewAssetLoader` 共享。在 `THIRD_PARTY_LICENSES.md` 登记字体来源与 SIL OFL 1.1 许可。
    - [ ] 清除 `.poem-attribution` 及其他中文文本的机械斜体。全量排查简繁界面、空态、底板、操作提示及读屏描述中的残留英文和枚举名。
    - [ ] 按 §5.3 移除阅读页顶栏重复诗题，将顶部作品集 `AssistChip` 改为文末「作品集 · 体裁」落款。去掉小序红竖条及作者、词牌的网页式实线下划线。
    - [ ] 文库和检索移除默认 `FilterChip` 堆叠，改用竖排书脊或下划线文字标签。底部导航取消椭圆胶囊，改用 `12dp × 1.5dp` 朱红选中短线。
    - [ ] 按 §6.1 分路由恢复平滑过渡。纯 Compose 路由启用动效，`Routes.POEM` 用纯位移或上层素纸遮罩淡出，严禁直接对 WebView 容器施加 `graphicsLayer { alpha }`，复核 API 30 / WebView 83 无 DrawGL 合成白屏。
    - [ ] 使用模拟器或真机截图逐项核验 §7 的 10 条标准。按 [AGENTS.md](../AGENTS.md) 通过调试构建及两组设备测试，由 Codex 审查截图和回归结果，确认 R1、R2 零回归。
- [ ] **Phase 3**：
  - [ ] **前置硬性闸门 — 四层数据合规清洗管线（真实大语料入库前必须通过）**：① 默认剥离第三方现代 `notes`/`translation`/`appreciation`；② 强制 `source_pack` 白名单绑定 `THIRD_PARTY_LICENSES.md`；③ 全球 70 年公版红线 `death_year <= 1955`（同时满足 `cn` 50 年与 `global` 70 年）；④ 自动生成 `compliance_audit_summary.md` + 人工核验约 50 首公有领域近代诗名单
  - [ ] 首页「一句」+ 整首分页/段落分享卡片（防 OOM）+ `:core:prosody` 格律引擎 + 《钦定词谱》多变体可视化 + 精选库扩充
- [ ] **Phase 4**：全量扩展包下载与单活库安全热切换 + 字体按需下载/SAF 导入 + `user_data.db` JSON/WebDAV 备份恢复 + 完整 `THIRD_PARTY_LICENSES.md` 核验 + GitHub Actions CI/Release

---

## 2. 阶段验收记录

### Phase 0.5（`7f791b8`）
1. **Git 与 `.gitignore`**：✅ 基线清晰，无旧包名残留，构建产物与 `tools/etl/output/` 已忽略。
2. **主键与用户同步模型**：✅ 12 张静态表全为确定性 `TEXT` 主键；`user_data.db` 全为 UUIDv7 + `SyncMetadata` + 软删除。
3. **Unigram FTS5**：✅ 实测通过 1 字、2 字、繁搜简、简搜繁、作者别名、作品集与防跨项误拼（`\ue000`）。
4. **防污染隔离、解耦与四件套**：✅ 6/6 闸门全通过，AVD 5/5 仪器测试通过。

### Phase 1A（`6079b2f`）
1. **10 个只读契约与父朝代聚合**：✅ 双语模型齐全、零 N+1、父朝代聚合经双分支拆分用例实测验证。
2. **R3 与 R6 清零**：✅ `AUTHOR_ID` 重定向已接入，`PoemDao`/`LibraryDao` 收紧为 `internal`，单活库切换对全部新接口生效。

### Phase 1B（`f666f3e` + `930a8cf`）
1. **边界与 UI**：✅ 仅改 `:app`，宣纸素雅风 + 2 Tab + 五维浏览 + 4 档检索 + Hoshi 稀疏外观覆盖（含重定向规范 ID 对齐）。
2. **路线 B WebView 与 R1 闸门**：✅ `WebViewAssetLoader` + CSP 零外联、双签名 `startActionMode` 保留手柄清菜单、`TreeWalker` + `𠮷` 代理对与 `TextAnchor.from()` 100% 吻合、`vertical-rl` 跨列 `firstRect` 定位；`:core:data` 11/11 + `:app` 7/7 绿灯。

### Phase 2A（`15b2e32`）
1. **边界与兼容性**：✅ 仅改 `:core:data`、新增 `tools/etl/build_seed_dict.py` 与 `dict_seed.db`（40 KB）；`:app/src/main/kotlin/` 与 Room schema v2 零改动；`DatabaseFactory.poetry()`/`user` 进一步收紧为 `internal`。
2. **UserLibraryRepository 与 R2 清零**：✅ `deleteFolder` 在 `@Transaction` 内联动软删除名下活跃书签（经 SQLite `BEFORE UPDATE` 触发器回滚测试验证事务原子性）；全部书签查询强制 `JOIN folders` 过滤孤儿记录；`toggleBookmark` 校验 `FolderType` 并防并发重复；`PoetryRepository.summariesByIds` 支持 >900 分块批量防 N+1。
3. **双层离线辞典**：✅ `dict_seed.db` 含 35 词条与 23 条康熙单字并附授权元数据；`LocalDictionaryRepository` 支持简繁归一、词组《萌典》优先、单字/首字《康熙》补充、`filesDir/dict_static.db` 优先覆盖与 `NOT_INSTALLED` 静默降级。
4. **维基百科缓存与隐私闸门**：✅ `RemoteEncyclopediaProvider` 严格离线缓存优先、未同意隐私零联网、消歧义页与关键词不命中拒收不缓存、异常静默降级；纯 JDK `HttpURLConnection` 零三方网络库。
5. **自动化测试核验**：✅ 核验 AVD `YomiM1Test` XML 测试报告，`:core:data` **27/27** 通过、`:app` **7/7** 通过（0 failures / 0 errors）。

---

## 3. 高优先级风险与技术债登记册（持续盯防）

| 编号 | 风险 / 隐患 | 影响阶段 | 状态与应对方案 / 闸门要求 |
| :--- | :--- | :--- | :--- |
| **R1** | **WebView 竖排 `vertical-rl` 长按选词、系统 `ActionMode` 与 UTF-16 偏移冲突** | **Phase 1B（已过闸门）** | **✅ 自动化与 API 30 闸门通过（`930a8cf`）**：双签名 `startActionMode` 保留手柄清菜单、`TreeWalker` + `𠮷` 代理对 + `vertical-rl` 跨列 `firstRect` 与零外联均已通过仪器测试。*残余低风险跟进*：Phase 2B 在真机 / API 33+ 较新 WebView 上做一次手指长按拖拽手柄的实机手感复核。 |
| **R2** | **软删除 `Folder` 后名下 `Bookmark` 成为孤儿记录** | Phase 2A | **✅ 已清零（`15b2e32`）**：`deleteFolder` 事务内联动软删除名下书签 + 全部书签读查询强制 `JOIN folders` 过滤 `deleted_at IS NULL`，经 `UserLibraryRepositoryTest`（含回滚触发器与原始孤儿注入测试）验证通过。 |
| **R3** | **`AUTHOR` 实体重定向尚未接入 DAO/Repository** | Phase 1A | **✅ 已清零（`6079b2f`）**：`PoemDao.authorDetail()` 与 `browse()` 均已接入 `AUTHOR` 重定向并经 `PoetryRepositoryTest` 验证。 |
| **R4** | **单活库热切换并发关闭风险** | Phase 4 | **待处理**：`DatabaseFactory.poetry()` 当前检测到 `poetry_full.db` 后会立即 `db.close()`；Phase 4 做在线包热切换时需引入显式切换事件失效旧 `PagingSource` 并安全关闭旧连接。 |
| **R5** | **繁体模式下的部分辅助字段混排** | Phase 2–3 | **待处理**：`poem_variants` 当前仅存简体 `base_text`/`variant_text`，`featured_lines` 的 `title`/`author_name` 仅存简体；后续 UI 繁体展示需通过 `JOIN` 取繁体或按需补齐字段。 |
| **R6** | **编译期彻底锁死 `:app` 访问 DAO** | Phase 1A | **✅ 已清零（`6079b2f` + `15b2e32`）**：`PoemDao`/`LibraryDao` 及 `DatabaseFactory.poetry()`/`user` 已全部改为 `internal`。 |
| **R7** | **语料版权与双渠道上架合规** | **Phase 3–4（硬性前置闸门）** | **待处理（Phase 3 真实入库前必须通过四层清洗闸门）**：① 默认剥离第三方现代注/译/赏析；② `source_pack` 白名单强制绑定 `THIRD_PARTY_LICENSES.md`；③ 全球 70 年公版线 `death_year <= 1955`（同时满足 `cn` 50 年与 `global` 70 年）；④ 自动生成 `compliance_audit_summary.md` + 人工核验近代诗名单；所有真实语料强制带稳定 `source_id`；冷启动隐私未同意前零联网；Phase 2–3 启动软著申请。 |
