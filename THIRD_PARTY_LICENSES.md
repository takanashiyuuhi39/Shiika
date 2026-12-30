# 拾叶 / Shiika 第三方内容与授权登记

语料登记与 tools/etl/overrides/source_packs.json 对应。发行前应逐项核对底本、注释、译文、数据整理成果和依赖的授权，并补全所需署名与许可文本。作者逝年筛选只用于初筛。

## 已使用的组件

| 项目 | 版本或来源 | 用途与分发 | 许可记录 |
| --- | --- | --- | --- |
| [OpenCC Python](https://github.com/yichen0831/opencc-python) | opencc-python-reimplemented 0.1.7 | ETL 简繁转换，APK 内含该包的 TSCharacters.txt | [随包 Apache 2.0 文本](core/data/src/main/resources/shiika/OPENCC-LICENSE.txt) |
| [OpenCC](https://github.com/BYVoid/OpenCC) | BYVoid 和贡献者，字表随上列版本取得 | 离线检索按每字首选映射归一，字表内容未改动 | [上游许可及说明](https://github.com/BYVoid/OpenCC/blob/master/LICENSE) |
| [霞鹜文楷 (LXGW WenKai)](https://github.com/lxgw/LxgwWenKai) | `v1.530` | 内置唯一字体文件 `app/src/main/assets/fonts/LXGWWenKai-Regular.ttf`，由 Compose 与 WebView（`WebViewAssetLoader`）共享使用，未修改字形 | [SIL Open Font License 1.1](https://github.com/lxgw/LxgwWenKai/blob/main/OFL.txt) |
| AndroidX、Kotlin、Hilt、SQLite | 见 Gradle 配置与依赖树 | Android 运行时及构建工具 | 发布前按最终依赖树核对许可和 NOTICE |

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

## 新增资源登记模板

| 名称及版本 | 类别 | 作者或权利人 | 原始链接及获取日期 | 授权或公版依据 | 改动与分发范围 | 署名、许可及 NOTICE 路径 | 核验状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 待填 | 语料 / 词谱 / 辞典 / 字体 / 代码 | 待填 | 待填 | 待填 | 待填 | 待填 | 待核验 |
