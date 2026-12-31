# 拾叶 / Shiika — 项目进度、待办与风险看板

- **当前状态**　**v1.2.0 Phase 6 已验收，发布由主分支 CI 和标签工作流把关**
- **正式包名**：`me.yuuhi39.shiika`（`debug` 自动追加 `.debug`）
- **权威规范**：`docs/SPEC.md` (v0.2)
- **最后更新**　2026-12-31（Phase 6A、6B、6C 已验收）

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
- [x] **Phase 2B（Antigravity，`448230d` 已验收通过）**
  - [x] 选词悬浮条接通「查辞典 / 摘抄 / 批注 / 分享」。
  - [x] 双层离线辞典底板展示《萌典》释义、拼音、注音与《康熙字典》部首、笔画、古注，支持未安装提示。
  - [x] 「收藏」页支持收藏夹管理、摘抄及笔记与批注列表。阅读页和作者页支持收藏，阅读页可添加整首笔记与段落批注。
  - [x] WebView 高亮摘抄与批注，点击批注通过 `onAnnotationClick(noteId)` 查看或编辑。
  - [x] 作者页接入维基百科缓存卡片、首次联网同意开关与失败静默降级。
- [x] **Phase 2C（视觉适配，`c9301ba` + `5ccf09c` 已验收通过）**
  - [x] 按 [DESIGN.md §2.1](DESIGN.md) 联动素白宣、浅竹青、静夜墨三套主题，原生栏、弹窗、底板与 WebView 正文同步切换。
  - [x] Compose 与 WebView 共用霞鹜文楷 Regular `v1.530`，字体来源与 SIL OFL 1.1 许可已登记至 `THIRD_PARTY_LICENSES.md`。
  - [x] 界面文案、空态及读屏描述适配简繁中文，移除中文机械斜体、小序粗红边及作者、词牌的实线下划线。
  - [x] 按 §5.3 精简阅读顶栏，将「作品集 · 体裁」移至文末落款，底栏依次为「收藏 / 已藏」「校记」「批注」「诗笺」。
  - [x] 文库与检索采用竖排书脊和下划线文字标签，底部导航用 `12dp × 1.5dp` 朱红短线标识选中态。
  - [x] 按 §6.1 恢复顶级标签交叉淡入淡出和详情页过渡。阅读页采用纯位移与上层素纸遮罩淡出，WebView 容器保持不透明。
  - [x] 完成阅读页增量复审与两组 AVD 报告核验，R1、R2 回归用例通过。
- [x] **Phase 3（3A `6d2298b` + 3B `3b7a5e3` + 3C `116ed85` + `9e5f32a` + 4dp 间距修正，已验收通过）**：
  - [x] **Phase 3A（Codex，`6d2298b`）**：R7 四层数据合规清洗门禁落地（默认剥离现代注/译/赏析并实测剥离 510 条、`source_packs.json` 强绑定 `THIRD_PARTY_LICENSES.md`、全球 70 年公版硬上限 `MAX_DEATH_YEAR = 1955`、自动生成 `compliance_audit_summary.md`）；精选库扩充至 **1,414 首**（含 50 首逐首核验近代公版诗，体积 4.84 MB）；新增 `PoetryRepository.featuredLine(seed)` 双语 JOIN 接口清零 R5 `featured_lines` 短板。
  - [x] **Phase 3B（Codex，`3b7a5e3`）**：构建纯 Kotlin JVM `:core:prosody` 格律引擎（《平水韵》106 韵 / 《词林正韵》19 部 / 《中华新韵》14 部 + `variants.tsv` 3,026 条 + `CipaiPatternParser`），扩充 `catalog.json` 高频词牌《钦定词谱》多变体并重建 `poetry_core.db`。
  - [x] **Phase 3C（Antigravity，`116ed85` + `9e5f32a` + 4dp 间距修正）**：交付首页「今日一句」`4dp` 细双线版框（右起竖排 + 左下朱印 + 换一句）、防 OOM 分页分享「诗笺」（竖排 3:4 / 横排 3:4 & 9:16、预览 `ImageBitmap` 交 GC、离屏导出逐页 `recycle()`、`FileProvider` 分享）、阅读器纯 CSS 伪元素平仄角标点（零文本节点注入，R1 无回归）、词牌页《钦定词谱》多变体可视化（`○ / ● / ◐` + 朱红 `韵 / 换 / 叠 / 叶` + `LONGPU` 原文降级），并收口底栏「批注」仅计 `notes.size`。
- [x] **Phase 4（已验收通过）**
  - [x] **Phase 4A（`ef6b1b5`）**　单活静态库安全热切换，清零 R4。离线扩展包、字体私有托管、本地 JSON 与 WebDAV 备份恢复均已交付。
  - [x] **Phase 4B（`23aa55f`）**　设置与管理、扩展包、字体导入、备份恢复、离线许可和宣纸启动页已接入。凭据降级与文件失效问题在 4C 复审中修复。
  - [x] **Phase 4C**　独立复审与修复（`beeea25`）、签名与未签名构建验证、CI / Release 工作流、随包许可和文档收口完成。
- [x] **Phase 5（v1.1.0，已验收）**
  - [x] **5A**　`1e87a71` 完成随笔、用户库迁移、备份兼容、韵典与离线查检、手动检查更新及辞典构建。
  - [x] **5B**　`097cf0c` 接入四栏导航、首页、创作、我的、阅读格律开关和多维查检。
  - [x] **5C**　独立复审、API 30 回归、版本与文档收口完成。应用版本为 `1.1.0`，版本号为 `2`。

- [x] **Phase 6（v1.2.0，已验收）**
  - [x] **6A**　`dab4c02`、`d857bfc` 完成默认收藏夹、诗词静态库 v3、公版文献与全量诗词包异本归并。
  - [x] **6B**　`a32a91a`、`d27a673` 完成一键收藏、评注分区、笔记入口及简繁显示。
  - [x] **6C**　`a47f9c1` 统一繁化字表，独立复审、全量回归与版本收口完成。应用版本为 `1.2.0`，版本号为 `3`。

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

### Phase 2B（`448230d`）
1. **功能与边界**　✅ 选词、双层辞典、收藏、摘抄、批注及作者百科缓存通过验收。两阶段合并变更仅涉及 `app/` 与 `THIRD_PARTY_LICENSES.md`，未改动 `:core:data`、Room schema v2 或两份种子库。`:app` 未直接访问 DAO（R6），未引入 GMS 或第三方网络库。
2. **选区与书签**　✅ 高亮后的 UTF-16 代理对偏移、竖排跨列 `firstRect` 定位及系统菜单拦截用例通过（R1）。收藏夹与书签联动软删除、事务回滚和孤儿书签过滤用例通过（R2）。

### Phase 2C（`c9301ba` + `5ccf09c`）
1. **阅读页复审**　✅ `5ccf09c` 仅修改 `PoemReaderScreen.kt`，底栏四项顺序符合 [DESIGN.md §5.3](DESIGN.md)。新增校记底板继承 `effective.cssTheme`，使用主题色与简繁中文文案。「诗笺」现阶段分享纯文本，图片导出安排在 Phase 3。
2. **WebView 边界**　✅ 仅放行同源 `/assets/reader/` 与 `/assets/fonts/`，外部请求返回 403，保留 CSP `connect-src 'none'`。文末落款及子元素均标记 `data-non-content="true"`，不计入正文偏移。`Routes.POEM` 未对 WebView 容器直接施加透明度。
3. **合并回归**　✅ 2026-12-30，阅读页源码于 07:28:58 修改完成，AVD `YomiM1Test` 报告显示 `:core:data` **27/27**（07:29:25）、`:app` **9/9**（07:29:46）通过，均无失败、错误或跳过。07:30:51 提交 `5ccf09c`，项目总监确认本轮测试覆盖该修复。

### Phase 3（3A `6d2298b` + 3B `3b7a5e3` + 3C `116ed85` + `9e5f32a` + 4dp 间距修正）
1. **Phase 3A 合规与精选库（`6d2298b`）**　✅ R7 四层合规门禁（`tools/etl/compliance.py` + `test_compliance_gate.py`）落地：默认剥离 510 条现代注、`source_packs.json` 强绑定 `THIRD_PARTY_LICENSES.md`、`MAX_DEATH_YEAR = 1955` 硬上限、自动生成 `compliance_audit_summary.md`；精选库扩充至 **1,414 首**（含 50 首逐首核验近代公版诗）；`PoetryRepository.featuredLine(seed)` 双语 JOIN 接口清零 R5 `featured_lines` 短板。
2. **Phase 3B 格律引擎与词谱（`3b7a5e3`）**　✅ 纯 Kotlin JVM `:core:prosody`（《平水韵》106 / 《词林正韵》19 / 《中华新韵》14 + `variants.tsv` 3,026 条 + `CipaiPatternParser`）零 Android 依赖；`catalog.json` 扩充高频《钦定词谱》多变体，`poetry_core.db` 重建为 **4.84 MB**。
3. **Phase 3C 视觉与交互（`116ed85` + `9e5f32a` + 4dp 间距修正）**　✅ 首页「今日一句」`4dp` 细双线版框（已修正内边距为 `4dp` 严格对齐 `DESIGN.md §4.3 / §7`）、防 OOM 分页诗笺（预览 `ImageBitmap?` 交 GC、离屏写盘逐页 `recycle()`、`FileProvider` 分享）、阅读器纯 CSS 伪元素平仄角标点（零文本节点注入、R1 零回归）、词牌页多变体可视化（`○ / ● / ◐` + 朱红 `韵 / 换 / 叠 / 叶`、繁体「叶」正确、`LONGPU` 降级）、底栏「批注」收口为仅计 `notes.size`。
4. **全量测试结果**　✅ `:core:prosody` **13/13**、`:core:data` **29/29**、`:app` **13/13**（含 `ReaderPhase3CTest` 4 条新用例，0 失败 / 0 错误 / 0 跳过）。

### Phase 4（2026-12-30）

1. **4A 数据层**　`ef6b1b5` 通过并发读、同名全量包更新和卸载回退测试。每代静态库独立存放，发布时原子切换，最后一个在途读取结束后关闭旧库。已验证旧分页失效、Pager 自动重建、用户库隔离、备份事务回滚、墓碑合并与 R2 孤儿防护。
2. **4B 独立复审**　`23aa55f` 的 30 个变更文件均在 `app/`。未修改两个核心模块或 Room v2，未直接访问 DAO，发布依赖中未发现 GMS、第三方网络或图片库。核对原始报告，格律 13/13、数据 41/41（15:07:08）、应用 16/16（15:07:41），均早于 15:08:23 提交。阅读器保留 CSP、同源资源加载和外联 403，自定义字体限制在私有目录的单文件路径。诗笺预览不手动回收位图。
3. **4C 安全与稳定性**　`beeea25` 删除密码明文读写路径，加载和保存时移除历史键。密钥库失败时清除旧密文，仅使用本次会话的密码并给出简繁中文提示。未发现输出密码的日志。字体文件失效或权限撤销时显示读取失败提示。新增 3 项仪器测试覆盖磁盘残留、会话与提示、文件异常。
4. **本地验收**　Android 11 / API 30（YomiM1Test）。`:core:prosody:test` **13/13**、`:core:data:connectedDebugAndroidTest` **41/41**、`:app:connectedDebugAndroidTest` **19/19**，共 **73/73**，失败、错误、跳过均为 0。`:app:assembleDebug`、`:app:assembleRelease`、`:app:bundleRelease` 和 `:app:lintDebug` 均通过。lint 为 0 错误、11 警告（10 条依赖更新建议、1 条应用图标提示）。日夜样式对 API 27 导航栏属性标记目标版本。阅读页格律计算的两个分支均赋值，仅在该声明处排除 Compose 的误报。
5. **ETL 与分发**　`test_compliance_gate.py` **6/6**，`verify_core_db.py` 通过 1,414 首作品、50 首近代诗、FTS5 完整性及逐字节重建校验。核对 Debug / Release APK 和 Release AAB 中的五份离线许可，补齐霞鹜文楷 v1.530 的原版 OFL 条款和 Protobuf 声明，详见[授权登记](../THIRD_PARTY_LICENSES.md)。

#### 4B 界面复核（对应 DESIGN §7）

本次在 API 30 上截图核对文库、设置和许可页，结合三主题渲染、R1 及诗笺仪器测试复核。未改动的阅读排版沿用已验收基线。

| 项 | 结果与依据 |
| --- | --- |
| 1 界面语言 | 操作、返回和失败提示使用简繁中文。许可页保留上游专名、许可证标识和原文，远程文件名为可编辑数据。 |
| 2 壳芯色板 | 设置与许可页沿用全局主题，三主题渲染用例通过。阅读器沿用本地样式与同主题背景。 |
| 3 朱印 | 文库印记与选中项共两处，计数使用弱色。设置页选中字库使用单个朱红标记。 |
| 4 阅读顶栏 | 保留返回、横竖排、简繁、字号四项。管理入口设在顶级页。 |
| 5 正文排版 | 字体切换只更新字体样式，原有小序、题署、下划线和选区约定保留。 |
| 6 首页 | 双线版框和五列书脊保留。 |
| 7 字体 | 默认文楷保留，导入、切换、损坏回退、删除与 WebView 选区用例通过。 |
| 8 导航 | 底栏保留文库、检索、收藏三项和 12dp × 1.5dp 短线，设置和许可为下级路由。 |
| 9 动效 | 顶级淡入淡出、设置与许可详情上浮和返回过渡保留。阅读页保持不透明，R1 横竖排与手柄用例通过。 |
| 10 可访问性 | 顶栏操作保留至少 48dp 热区。按三套背景色计算，正文最低 13.72:1，二级辅文最低 5.38:1。 |

### Phase 5（2026-12-30）

**数据与兼容性**　`UserDataDatabase` 通过 2 → 3 迁移新增 `creations` 与索引，保留原收藏及书签。诗词与随笔按用户隔离并支持软删除。备份 v3 确定性导出随笔与删除标记，兼容无随笔数组的 v2 备份。事务内按更新时间合并，同刻删除优先，保留收藏夹与书签联动保护。诗词静态库仍为 v2。

**独立复审**　5B 的 35 个变更文件均位于 `app/`，未发现直接访问 DAO 或引入第三方网络、图片加载库及 GMS。检查更新只从「我的」与「关于拾叶」点击入口调用，须先通过隐私授权。WebDAV 加密失败时仅保留会话凭据，清除历史明文键和旧密文。

**回归记录**　Android 11 / API 30，格律 15/15、数据 50/50、应用 24/24，失败、错误、跳过均为 0。Debug 构建通过。lint 为 0 错误、11 条既有警告（10 条依赖更新建议、1 条应用图标提示）。合规门禁 9/9，核心库校验 15 项通过，含 1,414 首作品、三套韵书及逐字节重建。

| DESIGN §7 | 验收依据 |
| --- | --- |
| 1 界面语言 | 简体界面仍显示竖排「拾葉」，四栏、空态与阅读操作使用中文。 |
| 2 主题 | 三主题渲染测试通过，阅读页沿用原生壳和正文联动。 |
| 3 朱印 | 首页作者印和选中短线分明，检索列表计数为弱色。 |
| 4 阅读顶栏 | 模拟器截图核对返回、横竖排、简繁、字号，诗题只在正文出现。 |
| 5 正文 | 横竖排均验证平仄与韵脚四种组合，CSS 空伪元素不改变选区文本。代理对、跨列定位与手柄用例通过。 |
| 6 首页 | 核对固定繁体题签、4dp 双线版框和右起名句，五维书脊位于检索页。 |
| 7 字体 | 首页和阅读截图核对文楷，字体切换与失效回退测试通过。 |
| 8 导航 | 首页、检索、创作、我的顺序正确，选中项以短线标识。创作集中摘抄、批注与随笔，收藏夹归入我的。 |
| 9 动效 | 顶级页交叉淡入淡出，阅读页仅位移。进入原诗与返回均正常，未见白屏。 |
| 10 无障碍 | 52dp 底栏等宽点击区，读屏测试识别四栏和首页题签，沿用三主题对比度基线。 |

**辞典分发**　种子库含 320 个词头、130 条康熙单字。全量库含重编国语辞典 163,909 条、成语典 5,489 条、康熙 46,814 条、说文 9,833 条，另有重文 1,253 条。查检聚合作者、词牌、韵书与辞典，兼容旧双表包。全量库经实际安装、摘要核对、错误包拒绝和卸载回退测试。来源与许可见[登记表](../THIRD_PARTY_LICENSES.md)。

### Phase 6（2026-12-31，验收完成）

**收藏与阅读**　启动时幂等创建诗词和作者默认收藏夹，恢复软删除的默认夹，阻止删除。诗词与作者页均支持一键收藏、提示条「修改」以及再次点击「已藏」进入管理。个人笔记和公版评注分开。用户库仍为 v3，备份重复导入不增生默认夹。

**诗库**　只读库升级为 v3，新增 `poem_commentaries`。精选库 1,414 首、题注 325 条、历代评注 243 条。全量库 323,139 首、题注 2,240 条、历代评注 388 条、校记 541 条。归并 336 个副本，新增 483 条校记和 336 个旧 ID 跳转，恢复 9 条《御定全唐诗》题注。保留所有精选记录，验证 FTS5、真实全量包导入与热切换、卸载回退及旧版静态库回退。古籍底本与摘录摘要见[来源锁](../tools/etl/source_packs.json)。

**复审**　两笔 6B 提交仅涉及应用模块。数据经 Repository 访问，未新增第三方网络、图片加载库或 GMS。检查更新须手动触发并通过隐私授权。WebDAV 加密失败不保存明文。评注繁化保留古籍词组优先规则，API 26 起统一使用 3,883 条 OpenCC 单字映射。对编译后的 Kotlin 函数逐项比对两库 7,119 个非空字段及 593 个繁体底本切片，与 s2t 结果一致。

**回归**　Android 11 / API 30。格律 15/15、数据 56/56、应用 30/30，失败、错误、跳过均为 0。Debug 构建通过。lint 0 错误、11 条既有警告。合规门禁 19/19，精选库逐字节重建和全量包离线校验均通过。

| DESIGN §7 | Phase 6 验收依据 |
| --- | --- |
| 1 界面语言 | 核对「题注」「历代评注」「异文校记」与繁体对应标题、署名、异文和空态。 |
| 2 主题 | 三主题评注分区渲染测试通过，浮层沿用主题色板。 |
| 3 朱印 | 书名使用主题朱砂色，作者与计数用辅文或弱提示色。 |
| 4 阅读顶栏 | 截图确认只保留返回、排版、简繁与字号。 |
| 5 正文排版 | 阅读截图及选区、代理对、竖排跨列与手柄测试通过，文献在独立底板展示。 |
| 6 首页 | 核对固定竖排「拾葉」、双线版框 4dp 间距及检索五列书脊。 |
| 7 字体 | 核对首页与阅读正文文楷字形及自定义字体回退测试。 |
| 8 导航 | 四栏导航保持短线标识，创作页为「摘抄 / 笔记 / 随笔」。 |
| 9 动效 | 顶级页淡入淡出，阅读页不透明位移进退。模拟器进入与返回正常。 |
| 10 无障碍 | 沿用三主题正文和辅文对比度，底栏操作区及读屏节点通过设备检查。 |

**扩展包**　由 [ETL](../tools/etl/README.md) 在本地生成，随 `v1.2.0` 发布时分别上传数据库和同名 `.sha256`。均不进 Git 或应用安装包。

| 附件 | 字节数 | SHA-256 |
| --- | ---: | --- |
| `poetry_full.db` | 596,144,128 | `15fff852edf9f408e7e7a91c939eee058562c740421142d2ebdcb94cba935a91` |
| `dict_static.db` | 95,797,248 | `8f894945f59622cc70af963004460acd3931728e484c311e40718ec87ad3166f` |

### 发布操作

- [CI](../.github/workflows/ci.yml) 在推送到 `main` 或创建、更新拉取请求时执行。ETL 使用 Windows Python 3.13.14（SQLite 3.50.4）以匹配随库版本，Android 使用 JDK 17 和 Gradle 缓存。
- [Release](../.github/workflows/release.yml) 由 `v*` 标签推送或手动触发，先复用完整 CI。配置 `KEYSTORE_BASE64`（密钥库文件的 Base64）、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` 后，工作流签名并验签 APK 和 AAB。仅部分配置时停止打包。全部留空时生成未签名包供本地签名，本地签名后须重新计算摘要。
- 成功打包后从 `shiika-release` 工作流产物取得 APK、AAB 和 `SHA256SUMS.txt`。只有已签名的标签推送才自动创建 GitHub Release。手动构建和未签名包仅上传工作流产物。
- 本地已通过 actionlint、临时测试密钥签名验签、无密钥与部分配置分支、两包 SHA-256 验证。版本号由应用构建配置提供。主分支对应提交的 CI 全部通过后，才推送同一提交的附注标签。
- v1.1.0 发布后，将 `tools/etl/dist/dict_static.db` 及同名 `.sha256` 文件作为独立附件上传，核对远端摘要。数据库大小为 95,797,248 字节，SHA-256 为 `8f894945f59622cc70af963004460acd3931728e484c311e40718ec87ad3166f`。全量库不入 Git 或应用安装包。

---

## 3. 高优先级风险与技术债登记册（持续盯防）

| 编号 | 风险 / 隐患 | 影响阶段 | 状态与应对方案 / 闸门要求 |
| :--- | :--- | :--- | :--- |
| **R1** | **WebView 竖排 `vertical-rl` 长按选词、系统 `ActionMode` 与 UTF-16 偏移冲突** | **Phase 1B（已过闸门）** | **✅ 自动化与 API 30 闸门通过（`930a8cf` + `116ed85`）**：双签名 `startActionMode` 保留手柄清菜单、`TreeWalker` + `𠮷` 代理对 + `vertical-rl` 跨列 `firstRect`、开启格律角标零偏移与零外联均已通过仪器测试。*非阻断跟进*：随 Phase 4 真机联调，在 API 33+ 较新 WebView 上复核长按选词与拖拽手柄的手感。 |
| **R2** | **软删除 `Folder` 后名下 `Bookmark` 成为孤儿记录** | Phase 2A | **✅ 已清零（`15b2e32`）**：`deleteFolder` 事务内联动软删除名下书签 + 全部书签读查询强制 `JOIN folders` 过滤 `deleted_at IS NULL`，经 `UserLibraryRepositoryTest`（含回滚触发器与原始孤儿注入测试）验证通过。 |
| **R3** | **`AUTHOR` 实体重定向尚未接入 DAO/Repository** | Phase 1A | **✅ 已清零（`6079b2f`）**：`PoemDao.authorDetail()` 与 `browse()` 均已接入 `AUTHOR` 重定向并经 `PoetryRepositoryTest` 验证。 |
| **R4** | **单活库热切换并发关闭风险** | Phase 4A | **✅ 已清零（`ef6b1b5`）**。独立代次文件与原子切换保护在途读取，旧库按租约退场。并发查询、分页失效及自动重建、全量包原地更新和回退均通过。 |
| **R5** | **繁体模式下的部分辅助字段混排** | Phase 2–4 | **部分清零（`6d2298b`）**：`featured_lines` 已通过 SQL `JOIN` 取双语标题与作者清零；仅余 `poem_variants` 的 `base_text`/`variant_text` 仍为底本字形，后续按需补齐繁体展示。 |
| **R6** | **编译期彻底锁死 `:app` 访问 DAO** | Phase 1A | **✅ 已清零（`6079b2f` + `15b2e32`）**：`PoemDao`/`LibraryDao` 及 `DatabaseFactory.poetry()`/`user` 已全部改为 `internal`。 |
| **R7** | **语料版权与双渠道上架合规** | Phase 3–4 | **✅ v1.0 内置资源与 v1.1.0 辞典来源已登记**。保留 `6d2298b` 四层门禁、1955 年筛选上限及 50 首近代诗逐首核验。4C 核对随包许可与核心依赖。新扩展包另行核对来源、署名及授权，渠道材料按实际发行范围复核。 |
