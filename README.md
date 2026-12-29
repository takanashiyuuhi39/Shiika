# 拾叶 / Shiika

当前进度为 [SPEC v0.2](docs/SPEC.md) 的 Phase 0.5。正式包名为 `me.yuuhi39.shiika`，调试包名为 `me.yuuhi39.shiika.debug`。界面仅有 Compose 占位页。未启用 WebView、百科联网、下载或同步。

## 构建与验证

使用 JDK 17 或 21、Android SDK 35、仓库内的 Gradle Wrapper。最低 Android API 26。通过 `ANDROID_HOME` 或本机 `local.properties` 指定 SDK。构建 APK 可直接使用已提交的样本库。

```powershell
.\gradlew.bat clean assembleDebug
# 使用全新安装的测试设备或模拟器
.\gradlew.bat :app:connectedDebugAndroidTest
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。设备测试用核心库副本模拟完整库，验证切换与只读限制，不会下载内容。请使用专门的测试设备或模拟器，避免影响现有安装。

## 离线数据管线

使用启用 FTS5 的 Python 3 环境，在根目录执行以下命令。

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r tools/etl/requirements.txt
.\.venv\Scripts\python.exe -X utf8 tools/etl/build_core_db.py --max-death-year 1975
.\.venv\Scripts\python.exe -X utf8 tools/etl/verify_core_db.py
```

1. 输入为[样本](tools/etl/sample/poems.json)与[朝代、词牌目录](tools/etl/raw/catalog.json)。`--input` 可指定本地 JSON 文件或诗作目录。每份文件可为单个对象或数组。外部语料需整理成样本格式，提供稳定的 `source_id`、`dynasty`、`genre`、`author`、`title`、`paragraphs` 与 `source_script`。繁体底本保留原文并用 OpenCC 生成简体，简体底本用诗词词典优先匹配后再转繁。
2. [overrides](tools/etl/overrides/) 只读。注册表按来源键固定诗作 ID，按朝代及姓名固定作者 ID，未知键使用确定性摘要。新增来源时追加注册项，合并时保留旧键并登记跳转。人工补丁以稳定 ID 为键。词典使用制表符分列，长词优先。
3. 近代作者必须有逝年，截止年份包含在内。晚于 1949 年的作品跳过，卒于 1949 年之后的近代作者还须提供作品年份。元曲短括号按衬字处理，也支持显式标记「（衬字：时）」。异文须有「一作」「又作」「亦作」「本作」「或作」等触发词。无法识别的注释保留在 notes 并报告。段号从 0 开始，偏移为 UTF-16 左闭右开区间。小序单独存储，精选句仅取正文。
4. 默认写入 `tools/etl/output/` 下的 `poetry_core.db` 和 `anomalies_report.csv`，成功后原子替换 APK 资产。测试外部数据时用 `--output 路径/测试.db`，只在指定目录生成数据库和报告。校验脚本面向内置样本，另用临时目录验证异常拦截、乱序重建和字节一致性。同一套 Python、SQLite、OpenCC 版本下复现二进制结果。

## 架构约定

- 业务层经 Hilt 注入 `PoetryRepository`、`UserLibraryRepository`、`EncyclopediaRepository` 和 `AuthProvider`。本地身份为 `local_guest`。百科只读取本地缓存。隐私闸门按进程默认关闭，当前 APK 无网络权限。
- 仓库访问时，单例工厂优先选择 `filesDir/poetry_full.db`，缺失时使用内置 `assets/databases/poetry_core.db` 的私有副本。两个库都由随包 SQLite 以只读方式打开。全量包须在写完后原子发布到最终路径。切换时关闭旧库，调用方需要重新获取分页源。
- 普通表、索引与身份哈希来自 [Room v2 schema](core/data/schemas/)。变更实体后先运行 `.\gradlew.bat :core:data:kspDebugKotlin`，同步 ETL 的版本并重建资产。新包使用独立沙箱，不迁移 Phase 0 旧应用的数据。
- ETL 单独创建 FTS5 虚表，以 `poem_fts.poem_id = poems.id` 关联。两端共用 [OpenCC 单字映射](core/data/src/main/resources/shiika/TSCharacters.txt)。例如 `repository.search("天階", Scope.CONTENT_ONLY)` 返回 `PagingSource<Int, Poem>`。精选句主键为字符串，静态库内的连续 SQLite rowid 只用于随机抽样。
- 用户库独立存放，四张业务表使用 UUIDv7、软删除和同步字段。用 `TextAnchor.from` 从 UTF-16 选区生成前后各最多 8 个 Unicode 码点的上下文。

语料核对来源、依赖与授权登记见 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)。
