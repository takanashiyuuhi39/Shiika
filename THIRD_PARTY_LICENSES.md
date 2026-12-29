# 拾叶 / Shiika 第三方内容与授权登记

本文件是 Phase 0.5 登记模板。样本用于开发验证。发行前应逐项核对底本、注释、译文、数据整理成果和依赖的授权，并补全所需署名与许可文本。作者逝年筛选只用于初筛。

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

## 新增资源登记模板

| 名称及版本 | 类别 | 作者或权利人 | 原始链接及获取日期 | 授权或公版依据 | 改动与分发范围 | 署名、许可及 NOTICE 路径 | 核验状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 待填 | 语料 / 词谱 / 辞典 / 字体 / 代码 | 待填 | 待填 | 待填 | 待填 | 待填 | 待核验 |
