# 拾叶 / Shiika 第三方内容与授权登记

精选诗词登记与 `tools/etl/overrides/source_packs.json` 对应，辞典、古籍评注和全量诗词登记与 [来源锁](tools/etl/source_packs.json) 对应。本记录覆盖 v1.0 内置资源、发布依赖、v1.1 离线辞典与 v1.2 诗词扩展包。作者逝年筛选只用于初筛。

## 已使用的组件

| 项目 | 版本或来源 | 用途与分发 | 许可记录 |
| --- | --- | --- | --- |
| [OpenCC Python](https://github.com/yichen0831/opencc-python) | opencc-python-reimplemented 0.1.7 | ETL 简繁转换，APK 内含该包的 TSCharacters.txt 和派生的 [s2t_chars.tsv](app/src/main/resources/s2t_chars.tsv) | [随包 Apache 2.0 文本](core/data/src/main/resources/shiika/OPENCC-LICENSE.txt) |
| [OpenCC](https://github.com/BYVoid/OpenCC) | BYVoid 和贡献者，字表随上列版本取得 | 离线检索使用原始 TSCharacters.txt。评注繁化字表由 STCharacters.txt 经 s2t 单字转换生成，按码点排序，仅保留字形有变化的首选映射 | [上游许可及说明](https://github.com/BYVoid/OpenCC/blob/master/LICENSE) |
| [霞鹜文楷 (LXGW WenKai)](https://github.com/lxgw/LxgwWenKai) | `v1.530` | 内置唯一字体文件 `app/src/main/assets/fonts/LXGWWenKai-Regular.ttf`，由 Compose 与 WebView（`WebViewAssetLoader`）共享使用，未修改字形 | [随包 OFL 1.1](app/src/main/assets/licenses/LXGW-WENKAI-OFL.txt)，含 LXGW、Klee 作者署名、保留字体名和[上游附加许可](https://github.com/lxgw/LxgwWenKai/blob/v1.530/OFL.txt) |
| 种子辞典 | [构建脚本](tools/etl/build_seed_dict.py) | 320 个词头、130 条《康熙字典》节选 | 详见下方辞典来源及库内 `dict_meta` |

## v1.0 随包许可核对（2026-12-30）

按 [LicensesRepository](app/src/main/kotlin/me/yuuhi39/shiika/ui/settings/LicensesRepository.kt) 的读取路径，逐字节核对 Debug APK、Release APK 与 Release AAB 的五份离线文本。下表为 APK 路径。AAB 的资源文件在 `base/assets/`，类路径文件在 `base/root/`。

| 许可页条目 | 署名与许可 | APK 内路径 |
| --- | --- | --- |
| 中华古诗词数据库精选 | JackeyGao，MIT | [shiika/CHINESE-POETRY-LICENSE.txt](core/data/src/main/resources/shiika/CHINESE-POETRY-LICENSE.txt) |
| OpenCC 简繁字表 | OpenCC 及贡献者，Apache 2.0 | [shiika/OPENCC-LICENSE.txt](core/data/src/main/resources/shiika/OPENCC-LICENSE.txt) |
| 霞鹜文楷 | LXGW 与 The Klee Project Authors，SIL OFL 1.1 | [assets/licenses/LXGW-WENKAI-OFL.txt](app/src/main/assets/licenses/LXGW-WENKAI-OFL.txt) |
| 词谱结构参考 | Charles 闵，MIT | [prosody/CHINESE-WORD-RHYME-LICENSE.txt](core/prosody/src/main/resources/prosody/CHINESE-WORD-RHYME-LICENSE.txt) |
| Unicode Unihan 读音数据 | Unicode, Inc.，Unicode License V3 | [prosody/UNICODE-LICENSE.txt](core/prosody/src/main/resources/prosody/UNICODE-LICENSE.txt) |

字体许可按 [v1.530 固定提交](https://github.com/lxgw/LxgwWenKai/blob/4becfb4d5cf0c92cfdb60a6e9b504bda43315325/OFL.txt) 核对，保留完整五项条件，仅清理行尾空格。字体文件保持原样。

### 离线辞典

`assets/databases/dict_seed.db` 原有 35 个词头中，34 个选录自教育部《重編國語辭典修訂本》的单条义项，经[萌典](https://www.moedict.tw/about.html)取得，移除网页格式，依[署名－禁止改作 3.0 台湾](https://creativecommons.org/licenses/by-nd/3.0/tw/)登记。“天階”为拾叶自撰补释。单字层取自[《康熙字典》公版原文整理本](https://github.com/7468696e6b/kangxiDictText/blob/master/kangxizidian-v3f.txt)。来源及许可链接随库保存。

扩充的种子词条及可选的 `dict_static.db` 使用下列电子底本。仅全量包含成语和说文。两部教育部辞典由中華民國教育部（Ministry of Education, R.O.C.）发行，原著者为教育部國語推行委員會，國家教育研究院维护。[《重編國語辭典修訂本》](https://dict.revised.moe.edu.tw/) 与 [《成語典》](https://dict.idioms.moe.edu.tw/) 采用 [CC BY-ND 3.0 TW（姓名標示－禁止改作）](https://creativecommons.org/licenses/by-nd/3.0/tw/)，转载须署名，禁止改作。使用 Kisaragi Hiu（如月飛羽）转换的 20260929 数据（格式转换与编辑 CC0），只作选录、格式转换和查询索引，简体检索键独立存放，释义、典源、例句不改写。

《康熙字典》原文为公版，采用 [Simon Wiles](https://simonwiles.net/projects/kangxi-zidian/) 底本经 7468696e6b 转为 v3f 的文本，私用区换行符转为换行。[MIT 许可](https://github.com/7468696e6b/kangxiDictText/blob/master/LICENSE)及版权声明随库保存。《說文解字》原文为公版，取自 shuowenjiezi/shuowen，提取字头、部首、原文及重文，不含现代注释和字形。全量包内附该整理本的 [Apache-2.0 许可](https://github.com/shuowenjiezi/shuowen/blob/master/LICENSE)。

| 名称及版本 | 类别 | 作者或权利人 | 原始链接及获取日期 | 授权或公版依据 | 改动与分发范围 | 署名、许可及 NOTICE 路径 | 核验状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| <a id="moe-revised"></a>`moe-revised` 重編國語辭典修訂本 eb82bd5c8666d30966eb62ef23fba3b39c3e03c5 | 辞典 | 中華民國教育部（Ministry of Education, R.O.C.） | [电子底本](https://github.com/kemdict/kemdict-data-ministry-of-education) 2026-12-30 | CC BY-ND 3.0 TW | 全量与种子选录，保留释义 | 本页与库内 `dict_meta` | 固定提交与 SHA-256 |
| <a id="moe-idioms"></a>`moe-idioms` 成語典 eb82bd5c8666d30966eb62ef23fba3b39c3e03c5 | 辞典 | 中華民國教育部（Ministry of Education, R.O.C.） | [电子底本](https://github.com/kemdict/kemdict-data-ministry-of-education) 2026-12-30 | CC BY-ND 3.0 TW | 全量，保留释义、典源与例句 | 本页与库内 `dict_meta` | 固定提交与 SHA-256 |
| <a id="kangxi"></a>`kangxi` 康熙字典 b6d94ad625a8a332a44a3b4d5133d08e18c95ff4 | 辞典 | 清·张玉书、陈廷敬等 | [电子底本](https://github.com/7468696e6b/kangxiDictText) 2026-12-30 | Public Domain | 全量与种子选录，电子整理本 MIT | 本页与库内 `dict_meta` | 固定提交与 SHA-256 |
| <a id="shuowen"></a>`shuowen` 說文解字 6553a350763ce4feca2c5d1cc2cad7e594dc2975 | 辞典 | 东汉·许慎 | [电子底本](https://github.com/shuowenjiezi/shuowen) 2026-12-30 | Public Domain | 全量字头、部首、原文及重文，电子整理本 Apache-2.0 | 本页与库内 `dict_meta` | 固定提交与 SHA-256 |

### Gradle 发布依赖

以 `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` 的解析结果、对应 Maven POM 和 APK 内的许可与 NOTICE 为准。各组件保留上游署名。构建插件、注解处理器和测试工具单独核对，不计入运行时组件版本。

| 组件 | 发布解析版本 | 许可 |
| --- | --- | --- |
| Kotlin 标准库、Kotlin 协程 Android | 2.1.10、1.9.0（Kotlin 构建插件为 2.0.21） | Apache 2.0 |
| AndroidX Compose UI、Material 3 | 1.7.6、1.3.1（BOM 2024.12.01） | Apache 2.0 |
| Activity Compose、Navigation Compose、WebKit | 1.10.0、2.8.5、1.12.1 | Apache 2.0 |
| Room Runtime / Paging、Paging、DataStore Preferences | 2.7.2、3.3.6、1.1.2 | Apache 2.0 |
| Dagger / Hilt Android、AndroidX Hilt Navigation Compose | 2.55、1.2.0 | Apache 2.0 |
| AndroidX SQLite Bundled | 2.5.2 | 封装层为 Apache 2.0，[SQLite 引擎为公有领域](https://www.sqlite.org/copyright.html) |
| DataStore Preferences External Protobuf | 1.1.2 | BSD-3-Clause，附 [Google 版权声明及许可](app/src/main/resources/META-INF/shiika/PROTOBUF-LICENSE.txt) |

保留 APK 内 `META-INF/NOTICE.md`（Jakarta Dependency Injection）、`META-INF/androidx/room/room-common/LICENSE.txt`（[Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0)）及 `META-INF/shiika/PROTOBUF-LICENSE.txt`（[Protobuf 上游许可](https://github.com/protocolbuffers/protobuf/blob/v25.3/LICENSE)）。上述依赖声明独立于许可页的五份内容文本。

## 样本核对记录

- [样本 JSON](tools/etl/sample/poems.json) 收录先秦、汉、唐、宋、元和近代作品。以下链接用于核对篇目、异文、作者信息和曲调，未打包网页或现代赏析。
- 《秋夕》“银／红”等读法参见[维基文库校记](https://zh.wikisource.org/zh-hans/%E7%A7%8B%E5%A4%95_%28%E6%9D%9C%E7%89%A7%29)。关汉卿《四块玉·闲适》参见[维基文库原文](https://zh.wikisource.org/zh-hans/%E5%9B%9B%E5%A1%8A%E7%8E%89%C2%B7%E9%96%92%E9%81%A9)与[衬字标注示例](https://www.zhengjian.org/node/40861)。
- 苏轼《水调歌头》小序和词牌别名参见[新华网](https://app.xinhuanet.com/news/article.html?articleId=ccfe333d-e3f7-4495-b77e-3124e434e899)。李清照别号参见[《易安居士事辑》](https://www.shidianguji.com/book/CADAL02110437/chapter/1lcpfyb64z1vj)。《如梦令》字数与韵式参见[搜韵词牌资料](https://www.sou-yun.cn/QueryCiTune.aspx?id=57&page=1)，仅登记结构摘要。
- 近代篇目参照[中国古诗文精读《对酒》](https://www.classicalchineseliterature.org/article.php?article=%E5%B0%8D%E9%85%92%C2%A0&class=0&lang=cs&p=0)及[济南大学学报关于《自题小像》的考证](https://journal.ujn.edu.cn/zh/article/35972281/)。

## 内置语料与版本

每行的锚点、包名、来源和许可供构建程序核对。获取日期按本地工作区日期记录。只分发所选原文、题名与必要书目信息，以及生成的简繁文本、索引和摘句。网页、第三方现代注译和赏析不打包。

| 名称及版本 | 类别 | 作者或权利人 | 原始链接及获取日期 | 授权或公版依据 | 改动与分发范围 | 署名、许可及 NOTICE 路径 | 核验状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| <a id="shiika-sample"></a>`shiika-sample` 拾叶精校样本 986e9e6 | 诗词曲 | 原作者见样本 | [原文](tools/etl/sample/poems.json) 2026-12-30 复核 | Public Domain，原作及作者年代见上文和下表说明 | 13 首及既有校记、衬字 | 本页样本核对记录 | 沿用原 ID |
| <a id="chinese-poetry"></a>`chinese-poetry` 中华古诗词数据库精选 [b8594f81a89752241442f2ce267d6f66f96704ee](https://github.com/chinese-poetry/chinese-poetry/tree/b8594f81a89752241442f2ce267d6f66f96704ee) | 诗词 | JackeyGao 及贡献者 | [仓库](https://github.com/chinese-poetry/chinese-poetry) 2026-12-30 | [MIT](https://github.com/chinese-poetry/chinese-poetry/blob/b8594f81a89752241442f2ce267d6f66f96704ee/LICENSE)，古典原作 | 诗经、楚辞、唐诗三百首、花间集、南唐二主词、宋词三百首选篇，去重、分句、过滤缺字 | [随 APK 分发的完整许可](core/data/src/main/resources/shiika/CHINESE-POETRY-LICENSE.txt) | 固定提交，校验文件摘要 |
| <a id="wikisource-modern"></a>`wikisource-modern` 维基文库近代诗选 12797431 / 12797433 / 2544907 | 诗 | 谭嗣同、黄遵宪 | [中文维基文库](https://zh.wikisource.org/wiki/) 2026-12-30 | Public Domain，仅录两位已逝逾百年作者的原诗 | 分联、题名规范化，舍弃序注和页面内容 | 下列版本链接和[逐首清单](tools/etl/overrides/modern_review.json) | 逐篇核对 |

近代作者与底本

- [秋瑾（1907 年卒）](https://zh.wikisource.org/wiki/Author:秋瑾)[《对酒》](https://zh.wikisource.org/wiki/對酒_(秋瑾))与[鲁迅（1936 年卒）](https://zh.wikisource.org/wiki/Author:魯迅)[《自题小像》](https://zh.wikisource.org/wiki/自題小像_(魯迅))保留样本原文与出处，详见上文。
- [谭嗣同（1898 年卒）](https://zh.wikisource.org/wiki/Author:譚嗣同)《莽蒼蒼齋詩》[卷一](https://zh.wikisource.org/w/index.php?oldid=12797431)及[补遗](https://zh.wikisource.org/w/index.php?oldid=12797433)，按小标题定位。
- [黄遵宪（1905 年卒）](https://zh.wikisource.org/wiki/Author:黃遵憲)《日本雜事詩》[卷一](https://zh.wikisource.org/w/index.php?oldid=2544907)，按本版卷内正文序号定位，卷首自序署光绪十六年（1890）。
- 未确知写作年的作品以作者卒年限定最晚写作时间，不把上界写为创作年。1955 年为本项目筛选上限，未逐一判断所有司法辖区及后世版本的权利。

## v1.2 古籍评注与全量诗词

| 来源包与提交 | 内容 | 作者或整理者 | 来源 | 许可 | 收录范围 | 随附说明 | 校验 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| <a id="mao-shi"></a>`mao-shi` 毛詩 9d36bf3a055b7aba01597f0c0581838ef56dc497 | 毛诗序 | 古籍，撰者未定 | [漢籍リポジトリ KR1c0001](https://github.com/kanripo/KR1c0001) | Public Domain | 依毛诗篇次核对 305 篇，首句作题注，余文作评注，保留原字，另生成简体 | [摘录](tools/etl/raw/mao_prefaces.json)，仅取古籍原文，排除页码与电子标记 | 压缩包和规范化摘录分别校验 SHA-256 |
| <a id="chinese-poetry-full"></a>`chinese-poetry-full` 中华古诗词数据库 b8594f81a89752241442f2ce267d6f66f96704ee | 诗经、楚辞、曹操诗集、唐诗、花间集、南唐二主词、宋诗、宋词、元曲、纳兰性德诗集 | JackeyGao 及贡献者 | [仓库](https://github.com/chinese-poetry/chinese-poetry) | MIT | 古典作品题名、作者、词曲牌和原文，排除现代注译、赏析、作者小传及其他附加字段 | 下列 MIT 全文随应用分发，扩展库内另存一份 | 压缩包 SHA-256 见来源锁 |
| <a id="kr4h0140"></a>`kr4h0140` 御定全唐诗 e67bcf49442d25db4e25b2087ce1e37a74545308 | 古籍原文 | 清·彭定求等编 | [Kanripo KR4h0140](https://github.com/kanripo/KR4h0140) | Public Domain | 文渊阁四库全书本，诗题夹注 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4j0005"></a>`kr4j0005` 东坡词 f08a2c9e20ca90ea7f84330a912249823eaaac54 | 古籍原文 | 宋·苏轼 | [Kanripo KR4j0005](https://github.com/kanripo/KR4j0005) | Public Domain | 文渊阁四库全书本，词题及小序 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4j0027"></a>`kr4j0027` 漱玉词 c43052034c1f0c0a1b757b8bea5775d7333f654d | 古籍原文 | 宋·李清照 | [Kanripo KR4j0027](https://github.com/kanripo/KR4j0027) | Public Domain | 文渊阁四库全书本，词题 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4j0040"></a>`kr4j0040` 稼轩词 0acd2865543ad0d224eda9c546026608152bea9f | 古籍原文 | 宋·辛弃疾 | [Kanripo KR4j0040](https://github.com/kanripo/KR4j0040) | Public Domain | 文渊阁四库全书本，词题及小序 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4j0047"></a>`kr4j0047` 白石道人歌曲 ebbf6f3815846880e24fd3052ffc3e5c0640eab3 | 古籍原文 | 宋·姜夔 | [Kanripo KR4j0047](https://github.com/kanripo/KR4j0047) | Public Domain | 文渊阁四库全书本，题记及小序 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4i0062"></a>`kr4i0062` 宋诗纪事 d9a2f955899f0125bf6d79a7b72625f8ad5db05c | 古籍原文 | 清·厉鹗编 | [Kanripo KR4i0062](https://github.com/kanripo/KR4i0062) | Public Domain | 文渊阁四库全书本，诗后纪事 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr3j0128"></a>`kr3j0128` 贵耳集 647f6ecb7458c0f46177aa3731a4368e7e8326f3 | 古籍原文 | 宋·张端义 | [Kanripo KR3j0128](https://github.com/kanripo/KR3j0128) | Public Domain | 卷一论诗、词节选 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4i0005"></a>`kr4i0005` 本事诗 967ff3cb5fa935a2f3c460d23e719514fec14139 | 古籍原文 | 唐·孟棨 | [Kanripo KR4i0005](https://github.com/kanripo/KR4i0005) | Public Domain | 卷一节选 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4i0006"></a>`kr4i0006` 六一诗话 284dd660f00dcb16fbaad4622fe22764ef304e88 | 古籍原文 | 宋·欧阳修 | [Kanripo KR4i0006](https://github.com/kanripo/KR4i0006) | Public Domain | 卷一节选 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4i0025"></a>`kr4i0025` 唐诗纪事 59c9a8c0bee4ee0f73f35e2452995421c2093ff9 | 古籍原文 | 宋·计有功 | [Kanripo KR4i0025](https://github.com/kanripo/KR4i0025) | Public Domain | 四部丛刊本，卷十六、十八、二十节选 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4i0035"></a>`kr4i0035` 沧浪诗话 0b034d1a6084c656430862d848849f08903cb8ea | 古籍原文 | 宋·严羽 | [Kanripo KR4i0035](https://github.com/kanripo/KR4i0035) | Public Domain | 卷一节选 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |
| <a id="kr4j0085"></a>`kr4j0085` 词苑丛谈 a9e11207e13ba3d667a942e25decdaea7c20f049 | 古籍原文 | 清·徐釚 | [Kanripo KR4j0085](https://github.com/kanripo/KR4j0085) | Public Domain | 卷三、四、七节选 | 仅录原文，繁转简，排除电子标记 | 见来源锁 |

古籍署名表示所据文献的撰者或编者。题下夹注可能出自编校者，诗话中的引文可能有异文。摘录保留底本字形和原有断句，不采用现代标点整理本、译注或鉴赏辞典。

## 中华古诗词数据库许可

```text
The MIT License (MIT)

Copyright (c) 2016 JackeyGao

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.
```

## 格律字表与词谱（Phase 3B）

以下资料于 2026-12-30 获取。格律引擎从 [prosody 资源目录](core/prosody/src/main/resources/prosody) 离线读取字表。每行依次记录韵部、声类及去重字集，字段以制表符分隔。字数按归一后的不同字统计，同字异读可分列多行。

| 资料与版本 | 底本及权利依据 | 整理和分发范围 |
| --- | --- | --- |
| 平水韵，106 韵 | [维基文库原文，修订 8264804](https://zh.wikisource.org/w/index.php?oldid=8264804)，古代韵书，公有领域 | pingshui.tsv。提取韵目及韵字，去除编者说明，以本页附列字及《词林正韵》标明的同韵目补缺。入声单列。 |
| 戈载《词林正韵》，19 部 | [维基文库原文，修订 12977287](https://zh.wikisource.org/w/index.php?oldid=12977287)，清代韵书，公有领域 | cilin.tsv。前十四部各列平仄，末五部列入声。去除读义注，未分半的韵目按平水对应关系补缺。分半的韵目保留原归部。 |
| 中华新韵，十四韵分法 | [Unicode 17.0.0 Unihan](https://www.unicode.org/Public/17.0.0/ucd/Unihan.zip) 中的 Unihan_Readings.txt，Unicode, Inc.，附 [Unicode License V3](core/prosody/src/main/resources/prosody/UNICODE-LICENSE.txt) | zhonghua.tsv。按 kMandarin 与 kXHC1983 的普通话注音独立分韵，取基本多文种平面汉字，保留阴平、阳平、上声、去声。轻声不计，“一”“不”按本调。仅采用十四韵的分类与韵目名称，未转录现代韵书正文。 |
| 简繁与异体字 | [OpenCC 字表](core/data/src/main/resources/shiika/TSCharacters.txt)，版本同上，附 [Apache 2.0](core/data/src/main/resources/shiika/OPENCC-LICENSE.txt) | variants.tsv。每行以左列为查表键，右列为可归一到该键的字形。筛取三个字表所需映射，并合并馀／余、揹／背、縆／緪、薰／熏、讬／托、仿／彷、伕／夫、锺／钟、麹／曲、暱／昵。 |
| 《钦定词谱》及词牌别名 | 清王奕清等奉敕编[《御定词谱》四库全书本](https://zh.wikisource.org/wiki/御定詞譜_(四庫全書本))，公有领域。结构数据及新韵韵目参考 [charlesix59/chinese_word_rhyme，ff0e9c13fb037c43e0eaa5dc929c0fe4fa2ffb18](https://github.com/charlesix59/chinese_word_rhyme/tree/ff0e9c13fb037c43e0eaa5dc929c0fe4fa2ffb18)，Copyright (c) 2023 Charles 闵，附 [MIT 许可全文](core/prosody/src/main/resources/prosody/CHINESE-WORD-RHYME-LICENSE.txt) | 由 Ci_Tunes.json 取有单调或双调字数、句数说明的相符谱式，剔除异谱系条目与重复谱面。整理分阕、句中读、韵脚及例词作者，保存于 [catalog.json](tools/etl/raw/catalog.json) 与静态库。未收录现代解说及例词正文。原有《如梦令》龙谱摘要保留。 |

古韵补字采用常见异体及诗中读音，涉及浣、嫦、忼、樽、沉、珮、藁、稿、袴、裤、鄜、晼。韵目及读音可对照[搜韵平水韵总目](https://sou-yun.cn/QR.aspx)。异读并存，程序不按语义裁定唯一读音。

谱式每个“平、仄、中”各占一字。“韵、换、叠、叶”是前字的押韵、换韵、叠韵、通叶标记，不计字数。顿号表示句中读，双竖线分阕。正体和又一体按所选谱例编排，单体词牌不另造变体。库中已有独立词牌 ID 的异名保留各自关联，避免别名覆盖原作所用词牌。

JUnit 4.13.2 与 Gson 2.11.0 仅用于 JVM 单元测试，不随 APK 分发。

## 新增资源登记模板

| 名称及版本 | 类别 | 作者或权利人 | 原始链接及获取日期 | 授权或公版依据 | 改动与分发范围 | 署名、许可及 NOTICE 路径 | 核验状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 待填 | 语料 / 词谱 / 辞典 / 字体 / 代码 | 待填 | 待填 | 待填 | 待填 | 待填 | 待核验 |
