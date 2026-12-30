# 拾叶诗词库构建

在仓库根目录运行。逐字节复核内置库使用 Windows Python 3.13.14（SQLite 3.50.4），安装 `tools/etl/requirements.txt` 中的依赖。首次获取全量压缩包需要 JDK 17 或更高版本。已缓存的文件仍要校验摘要。

```powershell
python -X utf8 tools/etl/test_compliance_gate.py
python -X utf8 tools/etl/build_core_db.py
python -X utf8 tools/etl/verify_core_db.py
python -X utf8 tools/etl/extract_commentaries.py
python -X utf8 tools/etl/build_full_poetry.py
python -X utf8 tools/etl/build_full_poetry.py --verify
```

内置库使用 Room 导出的 [v3 结构](../../core/data/schemas/me.yuuhi39.shiika.data.PoetryCoreDatabase/3.json)。全量构建先按相同顺序载入精选作品，再依次处理全唐诗、全宋诗、全宋词、元曲、诗经、楚辞、花间集、南唐二主词、曹操诗集和纳兰性德诗集。每部核对源记录数，只读取指定分片的题名、作者、词牌和正文。沿用精选作品的 ID 和元数据，扩展作品以简繁归一后的正文去重并生成稳定 ID。无南北宋依据时保留“宋”，无法判定细类的曲作仅标为曲。新收作品至多提取一条简繁正文均能定位的名句。若单字转换改变 UTF-16 宽度，保留该字的底本字形。

[来源锁](source_packs.json) 与[许可登记](../../THIRD_PARTY_LICENSES.md)共同约束原始压缩包。运行 `python -X utf8 tools/etl/poetry_sources.py` 可从锁定的《毛诗》重新生成已审核摘录。构建时校验摘录摘要，按《诗经》稳定 ID 写入题注和评注。诗歌输入中的自由注译字段不能进入评注表。

`extract_commentaries.py` 从锁定版本复核[精选摘录](raw/classical_notes.json)。唐宋诗题注、诗后纪事按作者、篇名和正文开头连续十二字匹配。词集核对作者、词牌和开头，原书以“又”代词牌时要求作者和开头唯一。诗话节选核对卷次、原文起讫、作者、篇名及至少八个连续引文字。仅保留能唯一定位的条目，同卷同篇冲突时全部排除。精选摘录还须在全库中成立。全量构建重新匹配各书，逐书核对摘录摘要，并检查内置库每一行均原样保留。`--verify` 可离线复核全量包及摘要。

## 全量库异本归并

全文哈希去重后，以简体作者、题名、去标点和空白后的字数筛选候选。词另按作者、规范词牌、正文前六字和字数检索。正文至少十字、等长、逐字相差一至三字且一致率不低于 88% 时，优先保留精选正本，其次保留先入库的正本。已归并的副本不参与下一轮比对，避免通过中间版本合并不同作品。

校记以正本简体原段落中的 UTF-16 区间定位，已有校记覆盖的读法不重复写入。副本旧 ID 通过 `entity_redirects` 指向正本。全量库 `poetry_meta` 的 `merged_editions` 按副本保存旧 ID、正本 ID、书目、题名和差异列表。差异位置从零开始，按去标点和空白后的字符计数，仅供复核底本。评注匹配逐一还原有出处的异本，按正本 ID 计数，多个独立正本命中时仍放弃匹配。

`output/full_compliance_audit_summary.md` 分列收录、归并和拒收数量，`output/full_anomalies_report.csv` 的 `merged_variant` 行记录异本来源和正本 ID。`--verify` 重扫全库，核对剩余近似副本、旧 ID 跳转、校记位置、读法和书目。

全量库与摘要输出到 `dist/poetry_full.db` 和 `dist/poetry_full.db.sha256`。两者均为本地分发产物，受 `.gitignore` 保护。构建后运行 `.\gradlew.bat :core:data:connectedDebugAndroidTest` 会用该包实测导入、查询和卸载回退。
