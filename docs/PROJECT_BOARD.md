# 拾叶 / Shiika — 项目进度、待办与风险看板

- **当前状态**：Phase 0.5 **正式验收通过**（基线提交 `7f791b8`）→ 进入 **Phase 1A（Codex 补齐 `:core:data` 只读数据契约与 DAO 封口）**
- **正式包名**：`me.yuuhi39.shiika`（`debug` 自动追加 `.debug`）
- **权威规范**：`docs/SPEC.md` (v0.2)
- **最后更新**：2026-12-30（总设计师 / 项目总监核验更新）

---

## 1. 阶段里程碑进度

- [x] **Phase 0**：多模块骨架（`:app`、`:core:data`、`:core:prosody`）、基础双库与 Android 30 模拟器冷启动验证（`cf415d3`）
- [x] **Phase 0.5**：Git 初始化、包名迁移 `me.yuuhi39.shiika`、Room v2 确定性字符串 ID、UUIDv7 + 软删除、Unigram FTS5（1 字/2 字/跨繁简/别名/4 档 Scope）、ETL 四层防污染管线与异常报告、单活静态库切换、Repository 解耦、隐私闸门、`THIRD_PARTY_LICENSES.md` 模板（`7f791b8`，6/6 闸门全通过，AVD 5/5 仪器测试通过）
- [/] **Phase 1A（Codex，仅改 `:core:data` 与测试）**：
  - [ ] 扩展 `PoetryRepository` 只读查询接口与聚合模型（朝代/体裁/词牌/作品集/作者列表与分页筛选、作者详情含 `AUTHOR` 重定向与别名、词牌详情含别名与多变体、诗词详情聚合异文/作品集/作者/朝代/词牌、检索结果轻量列表项）
  - [ ] 清零 **R3**（`AUTHOR` 重定向）与 **R6**（`PoemDao`/`LibraryDao` 改为 `internal`，底层数据库测试稳固隔离）
- [ ] **Phase 1B（Antigravity，仅改 `:app`）**：
  - [ ] 路线 B WebView 阅读器（横排 `horizontal-tb` + 真竖排 `vertical-rl`、简繁切换、小序/元曲衬字/异文下划线渲染、`WebViewAssetLoader` 零外联隔离、Hoshi 风格全局与本篇稀疏外观设置）
  - [ ] **R1 硬性验收点**：`ShiikaWebView` 拦截系统 `ActionMode` + 竖排 `vertical-rl` 选区 `getClientRects()` 定位 + DOM 混合节点 UTF-16 偏移回传 PoC（含 Unicode 扩展区 `𠮷` 代理对测试，与 `TextAnchor.from()` 100% 吻合）
  - [ ] 检索页（4 档 Scope：全部 / 仅标题 / 仅正文 / 作品集）
  - [ ] 分类浏览（朝代 / 体裁 / 词牌 / 作品集 / 作者）+ 作者页 + 词牌页
- [ ] **Phase 2**：WebView 长按选词桥接原生 Compose 悬浮条 → 双层离线辞典（《萌典》+《康熙字典》）+ 自定义收藏夹 + 划词摘抄 + 整首笔记/段落批注 + 异文弹窗 + 维基百科缓存（防消歧义串台 + 静默降级）
- [ ] **Phase 3**：首页「一句」+ 整首分页/段落分享卡片（防 OOM）+ `:core:prosody` 格律引擎 + 《钦定词谱》多变体可视化 + 精选库扩充（含 ~50 首公有领域近代诗）
- [ ] **Phase 4**：全量扩展包下载与单活库安全热切换 + 字体按需下载/SAF 导入 + `user_data.db` JSON/WebDAV 备份恢复 + 完整 `THIRD_PARTY_LICENSES.md` 核验 + GitHub Actions CI/Release

---

## 2. Phase 0.5 验收记录（`7f791b8`）

1. **Git 与 `.gitignore`**：✅ `main` 分支 2 条清晰提交（`cf415d3`、`7f791b8`），无旧包名 `app.shiika` 残留，构建产物与 `tools/etl/output/` 已忽略。
2. **主键与用户同步模型**：✅ 12 张静态表全为确定性 `TEXT` 主键；`user_data.db` 全为 RFC 4122 UUIDv7 + `SyncMetadata` + 软删除；`DatabaseFactory.close()` 已保护 `userDatabase.isInitialized()`。
3. **Unigram FTS5**：✅ Android 端复用 `TSCharacters.txt` 并与 ETL 保持 `isLetterOrDigit` 契约一致；实测通过 1 字、2 字、繁搜简、简搜繁、作者别名、作品集与防跨项误拼（`\ue000`）。
4. **防污染隔离**：✅ 元曲衬字落入 `chenzi_spans_json` 未污染 `poem_variants`；`featured_lines` 跳过 `preface`。
5. **解耦与单活库切换**：✅ `:app` 主代码 0 处 DAO 引用；`DatabaseTest` 实测覆盖 `core -> full -> core` 切换与只读拒写。
6. **四件套落地**：✅ `id_registry.json`、`manual_patch.json`、`s2t_poetry_dict.txt`、`output/anomalies_report.csv`（7 类负样本校验通过）均按规范落地。

---

## 3. 高优先级风险与技术债登记册（持续盯防）

| 编号 | 风险 / 隐患 | 影响阶段 | 应对方案与闸门要求 |
| :--- | :--- | :--- | :--- |
| **R1** | **WebView 竖排 `vertical-rl` 长按选词、系统 `ActionMode` 与 UTF-16 偏移冲突** | **Phase 1（最高优先）** | 自定义 `ShiikaWebView` 重写双签名 `startActionMode` 清空系统菜单并移出 `onGetContentRect`；跨列选区用 `getClientRects()` 替代 `getBoundingClientRect()`；纯 JS 构建段落 DOM，装饰节点标 `data-non-content="true"`，`TreeWalker` 计算纯正文 UTF-16 偏移；跨段选区禁用单段摘抄/批注；Phase 1 必须实测通过后再进 Phase 2。 |
| **R2** | **软删除 `Folder` 后名下 `Bookmark` 成为孤儿记录** | Phase 2 | Phase 2 实现收藏夹删除时在事务内联动软删除名下 `Bookmark`，或查询书签列表时强制 `JOIN folders` 过滤 `f.deleted_at IS NULL`。 |
| **R3** | **`AUTHOR` 实体重定向尚未接入 DAO/Repository** | Phase 1 | Phase 1 新增作者查询接口时，必须仿照 `PoemDao.find()` 走 `COALESCE((SELECT new_id FROM entity_redirects WHERE old_id = :id AND entity_type = 'AUTHOR'), :id)`。 |
| **R4** | **单活库热切换并发关闭风险** | Phase 4 | `DatabaseFactory.poetry()` 当前检测到 `poetry_full.db` 后会立即 `db.close()`；Phase 4 做在线包热切换时需引入显式切换事件失效旧 `PagingSource` 并安全关闭旧连接。 |
| **R5** | **繁体模式下的部分辅助字段混排** | Phase 2–3 | `poem_variants` 当前仅存简体 `base_text`/`variant_text`，`featured_lines` 的 `title`/`author_name` 仅存简体；后续 UI 繁体展示需通过 `JOIN` 取繁体或按需补齐字段。 |
| **R6** | **编译期彻底锁死 `:app` 访问 DAO** | Phase 1–2 | 建议将 `PoemDao`、`LibraryDao` 改为 `internal`，底层数据库测试下沉至 `:core:data` 的 `androidTest`，从编译期防止 UI 层绕过 Repository。 |
| **R7** | **语料版权与双渠道上架合规** | Phase 3–4 | 近代诗严格卡死 `death_year <= 1975`；所有真实语料强制带稳定 `source_id` 防止改错字导致 ID 漂移；冷启动隐私未同意前零联网；Phase 2–3 启动软著申请。 |
