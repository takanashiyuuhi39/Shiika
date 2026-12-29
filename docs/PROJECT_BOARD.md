# 拾叶 / Shiika — 项目进度、待办与风险看板

- **当前状态**：**Phase 2B（`448230d`）与 Phase 2C（`c9301ba` + `5ccf09c`）正式验收通过 → 准备进入 Phase 3（前置四层数据合规清洗管线 + 首页「今日一句」细双线版框 + `:core:prosody` 格律引擎 + 分享诗笺）**
- **正式包名**：`me.yuuhi39.shiika`（`debug` 自动追加 `.debug`）
- **权威规范**：`docs/SPEC.md` (v0.2)
- **最后更新**：2026-12-30（项目总监确认 Phase 2B 与 Phase 2C 复审通过）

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
- [ ] **Phase 3**：
  - [ ] **前置硬性闸门 — 四层数据合规清洗管线（真实大语料入库前必须通过）**：① 默认剥离第三方现代 `notes`/`translation`/`appreciation`；② 强制 `source_pack` 白名单绑定 `THIRD_PARTY_LICENSES.md`；③ 全球 70 年公版红线 `death_year <= 1955`（同时满足 `cn` 50 年与 `global` 70 年）；④ 自动生成 `compliance_audit_summary.md` + 人工核验约 50 首公有领域近代诗名单
  - [ ] 首页「今日一句」细双线版框 + 整首分页/段落分享诗笺（防 OOM）+ `:core:prosody` 格律引擎 + 《钦定词谱》多变体可视化 + 精选库扩充
  - [ ] **非阻断体验微调**　底栏「批注」统一打开本诗笔记、批注与摘抄抽屉（`PoemNotesExcerptsSheet`），暂按 `notes.size + excerpts.size` 显示总数。后续评估仅计 `notes.size` 或仅显示「批注」文案。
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

### Phase 2B（`448230d`）
1. **功能与边界**　✅ 选词、双层辞典、收藏、摘抄、批注及作者百科缓存通过验收。两阶段合并变更仅涉及 `app/` 与 `THIRD_PARTY_LICENSES.md`，未改动 `:core:data`、Room schema v2 或两份种子库。`:app` 未直接访问 DAO（R6），未引入 GMS 或第三方网络库。
2. **选区与书签**　✅ 高亮后的 UTF-16 代理对偏移、竖排跨列 `firstRect` 定位及系统菜单拦截用例通过（R1）。收藏夹与书签联动软删除、事务回滚和孤儿书签过滤用例通过（R2）。

### Phase 2C（`c9301ba` + `5ccf09c`）
1. **阅读页复审**　✅ `5ccf09c` 仅修改 `PoemReaderScreen.kt`，底栏四项顺序符合 [DESIGN.md §5.3](DESIGN.md)。新增校记底板继承 `effective.cssTheme`，使用主题色与简繁中文文案。「诗笺」现阶段分享纯文本，图片导出安排在 Phase 3。
2. **WebView 边界**　✅ 仅放行同源 `/assets/reader/` 与 `/assets/fonts/`，外部请求返回 403，保留 CSP `connect-src 'none'`。文末落款及子元素均标记 `data-non-content="true"`，不计入正文偏移。`Routes.POEM` 未对 WebView 容器直接施加透明度。
3. **合并回归**　✅ 2026-12-30，阅读页源码于 07:28:58 修改完成，AVD `YomiM1Test` 报告显示 `:core:data` **27/27**（07:29:25）、`:app` **9/9**（07:29:46）通过，均无失败、错误或跳过。07:30:51 提交 `5ccf09c`，项目总监确认本轮测试覆盖该修复。

---

## 3. 高优先级风险与技术债登记册（持续盯防）

| 编号 | 风险 / 隐患 | 影响阶段 | 状态与应对方案 / 闸门要求 |
| :--- | :--- | :--- | :--- |
| **R1** | **WebView 竖排 `vertical-rl` 长按选词、系统 `ActionMode` 与 UTF-16 偏移冲突** | **Phase 1B（已过闸门）** | **✅ 自动化与 API 30 闸门通过（`930a8cf`）**：双签名 `startActionMode` 保留手柄清菜单、`TreeWalker` + `𠮷` 代理对 + `vertical-rl` 跨列 `firstRect` 与零外联均已通过仪器测试。*非阻断跟进*：随 Phase 3 真机联调，在 API 33+ 较新 WebView 上复核长按选词与拖拽手柄的手感。 |
| **R2** | **软删除 `Folder` 后名下 `Bookmark` 成为孤儿记录** | Phase 2A | **✅ 已清零（`15b2e32`）**：`deleteFolder` 事务内联动软删除名下书签 + 全部书签读查询强制 `JOIN folders` 过滤 `deleted_at IS NULL`，经 `UserLibraryRepositoryTest`（含回滚触发器与原始孤儿注入测试）验证通过。 |
| **R3** | **`AUTHOR` 实体重定向尚未接入 DAO/Repository** | Phase 1A | **✅ 已清零（`6079b2f`）**：`PoemDao.authorDetail()` 与 `browse()` 均已接入 `AUTHOR` 重定向并经 `PoetryRepositoryTest` 验证。 |
| **R4** | **单活库热切换并发关闭风险** | Phase 4 | **待处理**：`DatabaseFactory.poetry()` 当前检测到 `poetry_full.db` 后会立即 `db.close()`；Phase 4 做在线包热切换时需引入显式切换事件失效旧 `PagingSource` 并安全关闭旧连接。 |
| **R5** | **繁体模式下的部分辅助字段混排** | Phase 2–3 | **待处理**：`poem_variants` 当前仅存简体 `base_text`/`variant_text`，`featured_lines` 的 `title`/`author_name` 仅存简体；后续 UI 繁体展示需通过 `JOIN` 取繁体或按需补齐字段。 |
| **R6** | **编译期彻底锁死 `:app` 访问 DAO** | Phase 1A | **✅ 已清零（`6079b2f` + `15b2e32`）**：`PoemDao`/`LibraryDao` 及 `DatabaseFactory.poetry()`/`user` 已全部改为 `internal`。 |
| **R7** | **语料版权与双渠道上架合规** | **Phase 3–4（硬性前置闸门）** | **待处理（Phase 3 真实入库前必须通过四层清洗闸门）**：① 默认剥离第三方现代注/译/赏析；② `source_pack` 白名单强制绑定 `THIRD_PARTY_LICENSES.md`；③ 全球 70 年公版线 `death_year <= 1955`（同时满足 `cn` 50 年与 `global` 70 年）；④ 自动生成 `compliance_audit_summary.md` + 人工核验近代诗名单；所有真实语料强制带稳定 `source_id`；冷启动隐私未同意前零联网；Phase 2–3 启动软著申请。 |
