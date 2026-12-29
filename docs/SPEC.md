# 拾叶 / Shiika — Android 诗词阅读与研究应用规范 (v0.2)

## 1. 产品定位与演进目标
- **应用名称**：拾叶 / Shiika
- **正式包名（Application ID）**：`me.yuuhi39.shiika`（`debug` 构建自动追加 `.debug` 后缀）
- **核心理念**：Local-First（离线优先内核）+ 云端可插拔架构。零社交噪音、零广告，兼顾雅致阅读/分享体验与词谱、校勘、格律工具属性。
- **长期发布目标**：
  - **v1.0**：纯离线精品版（内置精选库 + 扩展包/辞典/字体按需下载 + 本地 JSON/WebDAV 备份）。
  - **v2.0**：轻云端同步版（账号系统、增量云同步、双线 CDN 分发）。
  - **v3.0**：国内主流应用商店（`cn`）+ Google Play（`global`）双渠道正式上架。
- **收录范围**：先秦至近代（1949 年及以前）的诗、词、曲（散曲小令/套数 + 杂剧唱词）、赋及公有领域现代诗（v1.0 近代诗精选约 50 首）。
- **版权红线**：近代作者 `death_year` 为必填项，ETL 通过 CLI 参数 `--max-death-year`（2026 年底默认 `1975`）严格过滤未满 50 年保护期作品；仓库维护 `THIRD_PARTY_LICENSES.md` 并在应用内展示全部语料、辞典与字体授权。

---

## 2. 技术栈、模块化与架构红线
- **技术栈**：Kotlin、Jetpack Compose、Material 3、Room、Paging 3、Hilt、Coroutines/Flow、WebView（正文渲染）、Glance Widget。MinSDK 26。
- **模块划分**：
  - `:app` — Compose 导航与原生外框/弹窗、WebView 阅读器容器、Hoshi Reader 风格排版设置、分页分享卡片导出、桌面小组件。
  - `:core:data` — Repository 接口与实现、单活静态库切换、Room 数据库、Unigram FTS5 检索、在线百科缓存、JSON 备份导出、`PrivacyConsentManager` 冷启动隐私闸门。
  - `:core:prosody` — 纯 Kotlin JVM 格律引擎（《平水韵》《词林正韵》《中华新韵》字表，不依赖 Android API）。
  - `tools/etl/` — Python 3 四层防污染数据管线。
- **关键架构红线**：
  1. **Repository 解耦**：UI 与 ViewModel 严禁直接访问 Room DAO，统一通过 Repository 接口读写，确保未来接入云同步时 UI 零改动。
  2. **单活静态库原子替换**：默认加载内置只读 `poetry_core.db`；用户下载全量包 `poetry_full.db` 后，数据库工厂原子切换指向全量库（全量库是核心库的超集，共享同一套稳定 ID，彻底消除跨库 JOIN/去重问题）。
  3. **双渠道隔离（`cn` / `global`）**：认证（`AuthProvider`）与百科源（`EncyclopediaProvider`）抽象为接口；核心模块严禁硬依赖 Google Play Services（GMS）；冷启动未同意《隐私政策》前禁止任何网络请求与设备标识读取。

---

## 3. 数据库设计

### 3.1 静态只读库（`poetry_core.db` / `poetry_full.db`）
> **主键与偏移量铁律**：所有静态实体禁止使用自增整数主键，统一采用确定性稳定字符串 ID（如 `author:tang:li_bai`、`poem:tang:du_mu:qiu_xi`）；所有字符偏移量统一按 **UTF-16 code units** 计算，确保 Python ETL、WebView JS 与 Kotlin `String` 零换算误差。

- **`dynasties`**：`id`（如 `pre_qin`、`han`、`tang`、`song_north`、`song_south`、`yuan`、`modern_pre_1949`）, `name_simp`, `name_trad`, `parent_id?`, `sort_order`, `start_year?`, `end_year?`
- **`authors`**：`id`, `name_simp`, `name_trad`, `primary_dynasty_id`, `dynasty_span?`（如 `"南唐·北宋"`、`"清末·民国"`）, `courtesy_name?`, `birth_year?`, `death_year?`, `local_bio?`, `wiki_title?`（精确维基百科条目标题，防同名串台）
  - 佚名按朝代设独立占位 ID（如 `author:han:anonymous`）。
- **`author_aliases`**：`id`, `author_id`, `alias_simp`, `alias_trad`, `alias_type`（字/号/笔名/谥号）
- **`cipai_info`**：`id`, `canonical_name_simp`, `canonical_name_trad`, `origin?`, `notes?`
- **`cipai_aliases`**：`id`, `cipai_id`, `alias_simp`, `alias_trad`（如 `酹江月 -> 念奴娇`）
- **`cipai_patterns`**：`id`, `cipai_id`, `source`（`QINDING` | `LONGPU`）, `variant_name`（正体/又一体）, `char_count`, `pattern_text`, `example_author?`
- **`poems`**：
  - `id`, `title_simp`, `title_trad`, `author_id`, `dynasty_id`
  - `form_category`（`SHI` | `CI` | `QU` | `FU` | `MODERN`）, `subgenre`（如 `WUJUE`、`QIJUE`、`WULV`、`QILV`、`YUEFU`、`GUTI`、`SAOTI`、`XIAOLING`、`TAOSHU`、`ZAJU`）
  - `cipai_id?`, `gongdiao?`（元曲宫调）, `qupai_name?`（元曲曲牌）, `year_hint?`
  - `preface_simp?`, `preface_trad?`（诗序/词序独立剥离）, `attribution_note?`（如 `"旧题李白作"`）
  - `content_simp`, `content_trad`, `source_script`（`TRAD` | `SIMP`）, `chenzi_spans_json?`（元曲衬字 UTF-16 区间，与异文严格隔离）
  - `notes?`, `translation?`, `appreciation?`, `is_featured`
- **`collections`**：`id`, `name_simp`, `name_trad`, `description?`, `dynasty_hint?`
- **`poem_collections`**：`(poem_id, collection_id, note?)` — 多对多关联，支持跨集收录说明
- **`poem_variants`**：`id`, `poem_id`, `granularity`（`INLINE` | `NOTE_ONLY`）, `paragraph_index?`, `start_offset?`, `end_offset?`, `base_text`, `variant_text`, `source_note?`
- **`featured_lines`**：`id`, `poem_id`, `text_simp`, `text_trad`, `author_name`, `title`（跳过 `preface`、过滤括号/缺字/过短过长句，按联或完整名句抽样，支持 $O(1)$ 随机取句）
- **`entity_redirects`**：`(old_id, new_id, entity_type)` — 未来合并重复作者/诗目时自动迁移用户数据
- **`poem_fts`**（Python 原生 SQL 创建的 FTS5 虚表，Android 端经 Room `@RawQuery` + `PagingSource` 查询）：
  - 字段：`poem_id`, `title_tokens`, `content_tokens`, `author_tokens`（含别名）, `collection_tokens`
  - **分词策略**：采用简体归一后的 **Unigram 单字空格切分 + `unicode61`**，搜索前对用户输入做轻量简繁归一再拆单字短语查询，确保 **1 字、2 字、多字、跨繁简、作者别号** 均毫秒级命中。

### 3.2 离线辞典库（`dict_static.db`，按需下载挂载）
- 双层结构：词组与单字优先查《萌典》（CC 协议，含注音与古今用例），单字补充《康熙字典》/《说文》释义。

### 3.3 用户可写库（`user_data.db`，严格隔离 + 原生支持未来云同步）
> 所有核心用户表均内置同步元字段：`id: String`（客户端生成 UUIDv7）、`owner_user_id: String`（未登录固定 `"local_guest"`）、`created_at`、`updated_at`、`deleted_at: Long?`（软删除）、`sync_status`（`LOCAL_ONLY` | `DIRTY` | `SYNCED`）。

- **`folders`**：同步元字段 + `name`, `target_type`（`POEM` | `AUTHOR` | `MIXED`）, `sort_order`
- **`bookmarks`**：同步元字段 + `folder_id`, `target_type`（`POEM` | `AUTHOR`）, `target_id`
- **`excerpts`**：同步元字段 + `poem_id`, `paragraph_index`, `start_offset`, `end_offset`, `prefix_context`（前 8 字）, `quoted_text`, `suffix_context`（后 8 字）, `is_trad`
- **`notes`**：同步元字段 + `poem_id`, `note_type`（`WHOLE` | `ANNOTATION`）, `paragraph_index?`, `start_offset?`, `end_offset?`, `prefix_context?`, `quoted_text?`, `suffix_context?`, `body`
- **`wiki_cache`**：`cache_key`, `source`（`WIKIPEDIA` | `WIKISOURCE`）, `title`, `summary`, `url`, `fetched_at`（本地缓存，拉取时校验非消歧义页且命中朝代/文学关键词，失败静默降级）

---

## 4. 正文阅读器规范（路线 B：WebView 正文 + Compose 原生壳）
- **WebView 正文区**：
  - 负责渲染标题、小序、正文、元曲衬字、横排（`horizontal-tb`）与真竖排（`vertical-rl` + 竖排标点居中）、宣纸/护眼/深色主题 CSS 变量、异文细下划线、已有摘抄/批注底色、平仄/韵脚三色标注（平 / 仄 / 古多音两读，先秦/古体/现代诗默认关闭）。
  - 通过 `WebViewAssetLoader` 从本地虚拟域名安全加载静态资源与用户下载/SAF 导入的 CJK 字体，禁止 WebView 直接访问外网。
- **Compose 原生壳与弹窗**：
  - 承载导航栏、作品集标签、外观设置面板（参照 Hoshi Reader：全局默认 + 本篇稀疏覆盖与一键重置）、长按选词悬浮条（`查辞典 / 摘抄 / 批注 / 分享`）、辞典底板、异文弹窗、批注输入框。
- **JS Bridge（4 个固定回调）**：
  1. `onSelectionChanged(paragraphIdx, utf16Start, utf16End, quoted, prefix, suffix, rectJson)`
  2. `onVariantClick(variantId)`
  3. `onAnnotationClick(noteId)`
  4. `onEntityClick(type, id)`（点击作者或词牌名跳转）
- **分享卡片防 OOM 机制**：短诗/常规词单张高清图导出；超过高度阈值（如《离骚》《长恨歌》）自动分页切分为 `1/N` 多张卡片导出或引导段落分享。

---

## 5. ETL 四层防污染数据管线（`tools/etl/`）
1. **`raw/`**（只读源数据）：开源古诗词语料 + 维基文库公有领域近代诗精选（约 50 首）。
2. **`overrides/`**（纳入 Git 版本控制，永不被重跑覆盖）：
   - `id_registry.json`：稳定字符串 ID 注册表（只增不改）。
   - `manual_patch.json`：人工补丁（无括号异文、作者别名、跨朝代标签、错字修正、精确 `wiki_title`）。
   - `s2t_poetry_dict.txt`：古诗词专属简转繁防翻车词典（处理 `发/干/云/后/松/余/钟/里` 等高频一对多字；有繁体底本时一律以繁体为权威源用 `t2s` 生成简体）。
3. **`build_core_db.py`**：执行版权闸门（`--max-death-year`）、体裁规则推断、元曲衬字与异文分离（异文仅匹配明确触发词，未提取注释原样保留在 `notes`）、UTF-16 偏移计算、Unigram FTS5 构建与确定性打包。
4. **`output/anomalies_report.csv`**：每次构建自动输出待复核清单（缺作者、同作者高相似度疑似重复/异文、缺词牌、近代缺逝年、正文残留未知括号）。

---

## 6. 分阶段里程碑与工具分工
- **Phase 0.5（Codex，底盘收口）**：本地 `git init` 锁定当前基线 → 同步 `v0.2` Schema（稳定字符串 ID、UUIDv7 + 软删除、古籍防干扰表、Unigram FTS5 1字/跨繁简/别名检索、单活库工厂、Repository 抽象、ETL 四层管线与异常报告、正式包名 `me.yuuhi39.shiika`）。
- **Phase 1（Antigravity 主力 + Codex 审查）**：检索（4 档 Scope）+ 年代/体裁/词牌/作品集/作者分类 + 作者页 + 词牌页 + **WebView 阅读器**（横竖排、简繁切换、Hoshi 风格外观与本篇覆盖）。
- **Phase 2（Antigravity + Codex）**：WebView 长按选词桥接原生悬浮条 → 双层离线辞典（《萌典》+《康熙字典》）+ 自定义收藏夹 + 划词摘抄 + 整首笔记/段落批注 + 异文弹窗 + 维基百科缓存（带防串台校验与静默降级）。
- **Phase 3（Codex 引擎 + Antigravity UI）**：首页「一句」+ 整首分页/段落分享卡片 + `:core:prosody` 格律引擎 + 《钦定词谱》多变体可视化 + 精选库扩充（含 ~50 首公有领域近代诗）。
- **Phase 4（收尾与发布准备）**：全量扩展包下载与单活库切换 + 字体按需下载/SAF 导入 + `user_data.db` JSON/WebDAV 备份恢复 + `THIRD_PARTY_LICENSES.md` + GitHub Actions CI/Release 自动构建。