# 拾叶 / Shiika — 项目进度、待办与风险看板

- **当前状态**：**Phase 3（3A `6d2298b` + 3B `3b7a5e3` + 3C `116ed85` + `9e5f32a` + 4dp 间距修正）正式验收通过 → 准备进入 Phase 4（全量扩展包热切换 + 字体按需下载/SAF 导入 + `user_data.db` JSON/WebDAV 备份恢复 + GitHub Actions CI/Release）**
- **正式包名**：`me.yuuhi39.shiika`（`debug` 自动追加 `.debug`）
- **权威规范**：`docs/SPEC.md` (v0.2)
- **最后更新**：2026-12-30（Phase 3 全部里程碑与复审收口通过）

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
- [ ] **Phase 4**：全量扩展包下载与单活库安全热切换（清零 R4）+ 字体按需下载/SAF 导入 + `user_data.db` JSON/WebDAV 备份恢复 + 完整 `THIRD_PARTY_LICENSES.md` 核验 + GitHub Actions CI/Release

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

---

## 3. 高优先级风险与技术债登记册（持续盯防）

| 编号 | 风险 / 隐患 | 影响阶段 | 状态与应对方案 / 闸门要求 |
| :--- | :--- | :--- | :--- |
| **R1** | **WebView 竖排 `vertical-rl` 长按选词、系统 `ActionMode` 与 UTF-16 偏移冲突** | **Phase 1B（已过闸门）** | **✅ 自动化与 API 30 闸门通过（`930a8cf` + `116ed85`）**：双签名 `startActionMode` 保留手柄清菜单、`TreeWalker` + `𠮷` 代理对 + `vertical-rl` 跨列 `firstRect`、开启格律角标零偏移与零外联均已通过仪器测试。*非阻断跟进*：随 Phase 4 真机联调，在 API 33+ 较新 WebView 上复核长按选词与拖拽手柄的手感。 |
| **R2** | **软删除 `Folder` 后名下 `Bookmark` 成为孤儿记录** | Phase 2A | **✅ 已清零（`15b2e32`）**：`deleteFolder` 事务内联动软删除名下书签 + 全部书签读查询强制 `JOIN folders` 过滤 `deleted_at IS NULL`，经 `UserLibraryRepositoryTest`（含回滚触发器与原始孤儿注入测试）验证通过。 |
| **R3** | **`AUTHOR` 实体重定向尚未接入 DAO/Repository** | Phase 1A | **✅ 已清零（`6079b2f`）**：`PoemDao.authorDetail()` 与 `browse()` 均已接入 `AUTHOR` 重定向并经 `PoetryRepositoryTest` 验证。 |
| **R4** | **单活库热切换并发关闭风险** | **Phase 4（重点清零）** | **待处理**：`DatabaseFactory.poetry()` 当前检测到 `poetry_full.db` 后会立即 `db.close()`；Phase 4 做在线包热切换时需引入显式切换事件失效旧 `PagingSource` 并安全关闭旧连接。 |
| **R5** | **繁体模式下的部分辅助字段混排** | Phase 2–4 | **部分清零（`6d2298b`）**：`featured_lines` 已通过 SQL `JOIN` 取双语标题与作者清零；仅余 `poem_variants` 的 `base_text`/`variant_text` 仍为底本字形，后续按需补齐繁体展示。 |
| **R6** | **编译期彻底锁死 `:app` 访问 DAO** | Phase 1A | **✅ 已清零（`6079b2f` + `15b2e32`）**：`PoemDao`/`LibraryDao` 及 `DatabaseFactory.poetry()`/`user` 已全部改为 `internal`。 |
| **R7** | **语料版权与双渠道上架合规** | **Phase 3–4** | **✅ Phase 3 前置四层清洗闸门已通过（`6d2298b`）**：① 默认剥离第三方现代注/译/赏析；② `source_packs.json` 白名单强绑定 `THIRD_PARTY_LICENSES.md`；③ 全球 70 年公版线 `MAX_DEATH_YEAR = 1955`；④ 自动生成 `compliance_audit_summary.md`（50 首近代诗逐首核验）。*Phase 4 延续*：全量包与扩展辞典入库沿用同一四层门禁，发布前完成全量 `THIRD_PARTY_LICENSES.md` 核验与软著材料准备。 |
