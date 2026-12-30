"""Build the offline Shiika dictionary from a fixed selection of poetry senses."""

import hashlib
from collections import Counter
import json
import sqlite3
from contextlib import closing
from pathlib import Path
from tempfile import TemporaryDirectory

from compliance import registered_packs

OUTPUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/databases/dict_seed.db"

# One unmodified sense per headword from https://www.moedict.tw/{headword}.json
# (HTML formatting removed). 天階 is a separate Shiika gloss for 杜牧《秋夕》.
ENTRIES = [
    ("明月", "明月", "míng yuè", "ㄇㄧㄥˊ ㄩㄝˋ", "明朗的月亮。"),
    ("宮闕", "宫阙", "gōng què", "ㄍㄨㄥ ㄑㄩㄝˋ", "闕，宮門外的望樓。宮闕指天子所居的宮殿。因門外有兩闕，故稱為「宮闕」。"),
    ("天階", "天阶", "tiān jiē", "ㄊㄧㄢ ㄐㄧㄝ", "宮殿前的臺階。"),
    ("銀燭", "银烛", "yín zhú", "ㄧㄣˊ ㄓㄨˊ", "明燭。"),
    ("流螢", "流萤", "liú yíng", "ㄌㄧㄡˊ ㄧㄥˊ", "飛行的螢火蟲。"),
    ("清輝", "清辉", "qīng huī", "ㄑㄧㄥ ㄏㄨㄟ", "明亮澄淨的光輝。多指日月等星體的光。"),
    ("嬋娟", "婵娟", "chán juān", "ㄔㄢˊ ㄐㄩㄢ", "形容月色明媚或指明月。唐．劉長卿〈湘妃〉詩：「嬋娟湘江月，千載空蛾眉。」宋．蘇軾〈水調歌頭．明月幾時有〉詞：「但願人長久，千里共嬋娟」。"),
    ("海棠", "海棠", "hǎi táng", "ㄏㄞˇ ㄊㄤˊ", "植物名。薔薇科蘋果屬，落葉喬木。葉長卵形至橢圓形，細鋸齒緣。春日開花，近繖形排列。花白色、淡紅至紅色，種類很多，有單瓣或重瓣，梨果球形，略帶酸味。原產中國大陸。"),
    ("天涯", "天涯", "tiān yá", "ㄊㄧㄢ ㄧㄚˊ", "天的邊際，指遙遠的地方。"),
    ("青青", "青青", "qīng qīng", "ㄑㄧㄥ ㄑㄧㄥ", "形容草木翠綠的顏色。"),
    ("夭夭", "夭夭", "yāo yāo", "ㄧㄠ ㄧㄠ", "少壯美盛的樣子。"),
    ("朝露", "朝露", "zhāo lù", "ㄓㄠ ㄌㄨˋ", "早上的露水。"),
    ("秋", "秋", "qiū", "ㄑㄧㄡ", "一年四季中的第三季。農曆為七、八、九月，陽曆為九、十、十一月。"),
    ("月", "月", "yuè", "ㄩㄝˋ", "月亮、月球。"),
    ("寒", "寒", "hán", "ㄏㄢˊ", "冷。"),
    ("玉", "玉", "yù", "ㄩˋ", "潔白、晶瑩如玉般的美好。"),
    ("風", "风", "fēng", "ㄈㄥ", "流動的空氣。"),
    ("花", "花", "huā", "ㄏㄨㄚ", "被子植物的生殖器官，由許多變形的葉集生而成。包括花托、花萼、花冠、雄蕊群與雌蕊或心皮群。可供人觀賞。"),
    ("酒", "酒", "jiǔ", "ㄐㄧㄡˇ", "用米、麥或水果等發酵釀製而成，內含酒精的刺激性飲料。"),
    ("山", "山", "shān", "ㄕㄢ", "陸地上高起的部分。"),
    ("水", "水", "shuǐ", "ㄕㄨㄟˇ", "海、河、江、湖的總稱。"),
    ("樓", "楼", "lóu", "ㄌㄡˊ", "兩層以上的房屋。"),
    ("霜", "霜", "shuāng", "ㄕㄨㄤ", "接近地面的水蒸氣，遇冷而凝結成白色的結晶顆粒。"),
    ("夜", "夜", "yè", "ㄧㄝˋ", "從天黑到天亮之間的一段時間。"),
    ("夢", "梦", "mèng", "ㄇㄥˋ", "睡眠時因腦部的意識活動，而引起的幻覺、幻象。引申為想像、渴望。"),
    ("蓮", "莲", "lián", "ㄌㄧㄢˊ", "植物名。「荷花」之別稱。參見「荷花」條。"),
    ("臥", "卧", "wò", "ㄨㄛˋ", "躺下、倒下。"),
    ("看", "看", "kàn", "ㄎㄢˋ", "視、瞧。"),
    ("明", "明", "míng", "ㄇㄧㄥˊ", "光亮的。"),
    ("銀", "银", "yín", "ㄧㄣˊ", "白亮的、色白如銀的。"),
    ("天", "天", "tiān", "ㄊㄧㄢ", "日月星辰所羅列的空間，即天空。"),
    ("心", "心", "xīn", "ㄒㄧㄣ", "思想、意念、感情。"),
    ("葉", "叶", "yè", "ㄧㄝˋ", "植物的主要營養器官之一，能行光合作用。常略平展，生於枝幹上，也營呼吸、蒸發等作用，某些植物的葉部則因變態而具有貯藏、保護或捕食的功能。"),
    ("人", "人", "rén", "ㄖㄣˊ", "別人、他人。"),
    ("日", "日", "rì", "ㄖˋ", "太陽。"),
]

# Traditional radical and Kangxi stroke count (including the full radical).
KANGXI = {
    "秋": ("禾", 9, "【釋名】秋，就也，言萬物就成也。"),
    "月": ("月", 4, "【釋名】月，缺也，滿則缺也。"),
    "寒": ("宀", 12, "【玉篇】冬時也。【易·繫辭】日月運行，一寒一暑。"),
    "玉": ("玉", 5, "【說文】石之美者。"),
    "風": ("風", 9, "【莊子·齊物論】大塊噫氣，其名爲風。"),
    "花": ("艸", 10, "【正字通】草木之葩也。"),
    "酒": ("酉", 10, "【釋名】酒，酉也，釀之米麴，酉澤久而味美也。"),
    "山": ("山", 3, "【說文】山宣也。宣氣散生萬物，有石而高也。"),
    "水": ("水", 4, "【釋名】水，準也，準平物也。"),
    "樓": ("木", 15, "【說文】重屋也。"),
    "霜": ("雨", 17, "【玉篇】露凝也。"),
    "夜": ("夕", 8, "日入爲夜，與晝對。"),
    "夢": ("夕", 14, "覺之對，寐中所見事形也。"),
    "蓮": ("艸", 17, "【爾雅疏】北人以蓮爲荷。又【說文】芙蕖之實也。"),
    "臥": ("臣", 8, "【廣韻】寢也。"),
    "看": ("目", 9, "【博雅】視也。"),
    "明": ("日", 8, "【說文】照也。"),
    "銀": ("金", 14, "【說文】白金也。"),
    "天": ("大", 4, "【說文】顚也。至高在上，从一大也。"),
    "心": ("心", 4, "【禮·大學疏】總包萬慮謂之心。"),
    "葉": ("艸", 15, "【說文】草木之葉。"),
    "人": ("人", 2, "【說文】天地之性最貴者也。"),
    "日": ("日", 4, "【釋名】日，實也，光明盛實也。"),
}

SCHEMA = """
CREATE TABLE moedict_entries(
    id TEXT PRIMARY KEY, headword_trad TEXT NOT NULL, headword_simp TEXT NOT NULL,
    pinyin TEXT, bopomofo TEXT, definitions_json TEXT NOT NULL
);
CREATE INDEX moedict_trad ON moedict_entries(headword_trad);
CREATE INDEX moedict_simp ON moedict_entries(headword_simp);
CREATE TABLE kangxi_entries(
    char_trad TEXT PRIMARY KEY, char_simp TEXT NOT NULL, radical TEXT,
    strokes INTEGER, explanation TEXT NOT NULL
);
CREATE INDEX kangxi_simp ON kangxi_entries(char_simp);
CREATE TABLE dict_meta(key TEXT PRIMARY KEY, value TEXT NOT NULL);
"""


def expand(db, meta):
    """Select frequent, attested headwords from the shipped poetry corpus."""
    full = Path(__file__).with_name("dist") / "dict_static.db"
    if not full.is_file():
        raise FileNotFoundError("Run build_full_dict.py first")
    expected = full.with_suffix(".db.sha256").read_text("ascii").split()[0]
    with full.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != expected:
            raise ValueError("Full dictionary checksum mismatch")
    with closing(sqlite3.connect(OUTPUT.with_name("poetry_core.db").as_uri() + "?mode=ro", uri=True)) as poems:
        counts = Counter()
        for body, in poems.execute("SELECT content_trad FROM poems"):
            for width in (1, 2):
                counts.update(body[i:i+width] for i in range(len(body) - width + 1))
    seen = {row[1] for row in ENTRIES}
    singles = len(KANGXI)
    with closing(sqlite3.connect(full.as_uri() + "?mode=ro", uri=True)) as source:
        source_meta = dict(source.execute("SELECT key,value FROM dict_meta"))
        packs = registered_packs(Path(__file__).with_name("source_packs.json"))
        if not packs or json.loads(source_meta["sources"]) != packs:
            raise ValueError("Full dictionary sources differ from R7 registry")
        meta["sources"] = json.dumps({k: packs[k] for k in ("moe-revised", "kangxi")},
                                     ensure_ascii=False, sort_keys=True)
        meta["kangxi_license"] = source_meta["kangxi_license"]
        for width, target in [(1, 130), (2, 320)]:
            for title in sorted(counts, key=lambda t: (-counts[t], t)):
                if (singles if width == 1 else len(seen)) == target:
                    break
                if len(title) != width or counts[title] < 2:
                    continue
                row = source.execute("""
                    SELECT * FROM moedict_entries WHERE headword_trad=? AND pinyin != ''
                    ORDER BY id LIMIT 1
                """, (title,)).fetchone()
                if not row or row[2] in seen:
                    continue
                if width == 1:
                    character = source.execute("SELECT * FROM kangxi_entries WHERE char_trad=?",
                                               (title,)).fetchone()
                    if not character:
                        continue
                    db.execute("INSERT INTO kangxi_entries VALUES (?, ?, ?, ?, ?)", character)
                    singles += 1
                db.execute("INSERT INTO moedict_entries VALUES (?, ?, ?, ?, ?, ?)", row)
                seen.add(row[2])
    if (len(seen), singles) != (320, 130):
        raise ValueError("Insufficient verified seed entries")
    meta.update(entry_count=str(len(seen)), kangxi_count=str(singles))


def build():
    singles = {trad: simp for trad, simp, *_ in ENTRIES if len(trad) == 1}
    if singles.keys() != KANGXI.keys():
        raise ValueError("Every single character must have both layers")
    meta = {
        "schema_version": "1",
        "pack_type": "seed",
        "license": (
            "中華民國教育部（Ministry of Education, R.O.C.）《重編國語辭典修訂本》https://dict.revised.moe.edu.tw/ 經萌典及 Kisaragi Hiu 轉檔，CC BY-ND 3.0 TW "
            "https://creativecommons.org/licenses/by-nd/3.0/tw/ ，"
            "《康熙字典》原文節選（公版），shiika: 天階為拾葉補釋。"
        ),
        "moedict_source": "https://www.moedict.tw/about.html",
        "kangxi_source": "https://github.com/7468696e6b/kangxiDictText/blob/master/kangxizidian-v3f.txt",
    }
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=OUTPUT.parent) as directory:
        temp = Path(directory) / OUTPUT.name
        with closing(sqlite3.connect(temp)) as db, db:
            db.executescript(SCHEMA)
            for trad, simp, pinyin, bopomofo, definition in ENTRIES:
                source = "shiika" if trad == "天階" else "moedict"
                db.execute(
                    "INSERT INTO moedict_entries VALUES (?, ?, ?, ?, ?, ?)",
                    (f"{source}:{trad}", trad, simp, pinyin, bopomofo,
                     json.dumps([definition], ensure_ascii=False)),
                )
            db.executemany("INSERT INTO kangxi_entries VALUES (?, ?, ?, ?, ?)",
                           [(char, singles[char], *row) for char, row in KANGXI.items()])
            expand(db, meta)
            db.executemany("INSERT INTO dict_meta VALUES (?, ?)", meta.items())
        if temp.stat().st_size >= 40960 + 500_000:
            raise ValueError("Seed exceeds size budget")
        temp.replace(OUTPUT)
    print(f"{meta['entry_count']} headwords, {meta['kangxi_count']} Kangxi entries, {OUTPUT.stat().st_size} bytes")


if __name__ == "__main__":
    build()
