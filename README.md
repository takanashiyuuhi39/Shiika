# 拾叶 / Shiika

当前进度为 [SPEC](docs/SPEC.md) 的 Phase 0。应用只有一个显示「拾叶」的 Compose 占位页。检索由数据层提供，格律模块保留为空的 Kotlin/JVM 工程。

## 构建与测试

使用 JDK 17 或 21、Android SDK 35 和仓库内的 Gradle Wrapper。通过 `ANDROID_HOME` 或本机 `local.properties` 的 `sdk.dir` 指定 SDK。项目已包含样本库，构建 APK 无需安装 Python。

```powershell
.\gradlew.bat assembleDebug
# 连接 API 26+ 的测试设备或模拟器后运行
.\gradlew.bat :app:connectedDebugAndroidTest
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。设备测试使用 APK 中的样本库，覆盖 Paging 检索、核心库拒写和用户库持久化。

## 重建样本库

在项目根目录用启用 SQLite FTS5 的 Python 3 执行以下命令。

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r tools/etl/requirements.txt
.\.venv\Scripts\python.exe -X utf8 tools/etl/build_core_db.py --max-death-year 1975
.\.venv\Scripts\python.exe -X utf8 tools/etl/verify_core_db.py
```

- `--input` 接受单个 JSON 文件或递归读取目录，默认使用 [sample](tools/etl/sample/poems.json)。每份文件可为单条记录或数组。外部数据需先整理成示例格式，必填字段为 `dynasty`、`genre`、`title`、`author`、`paragraphs`。同作者同名作品需指定不同的稳定整数 `id`。
- `dynasty_id` 按先秦、汉、唐、宋、元、近代依次为 1–6。已知 `year` 晚于 1949 年的作品跳过。近代作品必须提供作者 `death_year`，上限包含参数指定年份，默认 1975。作者卒于 1949 年之后时还须给出作品年份。年份筛选依赖输入元数据。
- 异文支持紧跟原字词的等长写法「天阶（一作天街）」和显式写法「（天阶 一作：天街）」。段号从 0 开始，偏移基于清洗后的简体段落，使用 Kotlin 字符串的 UTF-16 单位和左闭右开区间。精选句按句末标点、分句数和长度筛选，使用连续整数主键。
- `--output` 默认为 `app/src/main/assets/databases/poetry_core.db`。测试其他数据集时建议指定其他输出文件。校验脚本针对内置样本，可传入另一份相同样本库的路径。
- 样本年代与篇目参照[新华网《水调歌头》](https://app.xinhuanet.com/news/article.html?articleId=ccfe333d-e3f7-4495-b77e-3124e434e899)、[中国古诗文精读《对酒》](https://www.classicalchineseliterature.org/article.php?article=%E5%B0%8D%E9%85%92%C2%A0&class=0&lang=cs&p=0)和[济南大学学报关于《自题小像》的考证](https://journal.ujn.edu.cn/zh/article/35972281/)。

## 数据层约定

Room 的普通表、索引与身份哈希来自 `core/data/schemas`。修改核心实体后先运行 `.\gradlew.bat :core:data:kspDebugKotlin`，同步 ETL 使用的 schema 版本，再重建资产。ETL 用原生 SQL 单独创建 FTS5 虚表，以 `poem_fts.rowid = poems.id` 关联正文。

调用 `db.poems().search("天阶", Scope.CONTENT_ONLY)` 获取 `PagingSource<Int, Poem>`。索引按 Unicode 码点分隔，DAO 对输入做相同处理并绑定为字面短语。显示文本保留原有段落和标点。核心库首次使用时复制到应用私有目录，通过随包 SQLite 驱动以只读标志打开。用户数据单独写入 `user_data.db`，两库只通过稳定 ID 引用。
