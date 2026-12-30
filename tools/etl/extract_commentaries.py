"""Match locked classical editions. Run against the curated asset to audit the offline extract."""
import json
import re
import sqlite3
import zipfile
from collections import Counter, defaultdict
from contextlib import closing
from itertools import chain

from compliance import fetch
from import_curated_corpus import digest
from poetry_sources import canonical, poetry_pack
from text_rules import HERE, ROOT, letters, pair, tokens

CORE_EXTRACT = HERE / "raw/classical_notes.json"
CI = {"kr4j0005": "苏轼", "kr4j0027": "李清照", "kr4j0040": "辛弃疾", "kr4j0047": "姜夔"}
# Reviewed start/end delimiters in the original text, not reconstructed prose.
# Author, precise library title and an uninterrupted quote must all match.
PASSAGES = {
    "kr3j0128": [
        (1, "金昌绪", "春怨", "打起黄莺儿莫教枝上啼", "作詩有句法", "便有神聖工巧"),
        (1, "李清照", "声声慢·寻寻觅觅", "冷冷清清凄凄惨惨戚戚", "且秋詞聲聲慢", "殆間氣也"),
        (1, "李清照", "永遇乐·落日熔金", "吹梅笛怨春意知几许", "易安居士李氏趙明誠之妻", "平淡入調者難"),
    ],
    "kr4i0005": [
        (1, "韩翃", "寒食", "春城无处不飞花寒食东风", "徳宗批曰與韓翃", "又批曰與此韓翃"),
    ],
    "kr4i0006": [
        (1, "温庭筠", "商山早行", "鸡声茅店月人迹板桥霜", "又若温庭筠", "豈不見于言外乎"),
    ],
    "kr4i0025": [
        (16, "王维", "终南山", "白云回望合青霭入看无", "或説維詠終南山詩", "畏禍深也"),
        (16, "王维", "九月九日忆山东兄弟", "逢佳节倍思亲遥知兄弟", "維年十七時", "茱茰少一人"),
        (18, "李白", "清平调·云想衣裳花想容", "云想衣裳花想容春风拂槛", "明皇坐沉香亭", "瑶臺月下逢"),
        (20, "祖咏", "终南望余雪", "岭秀积雪浮云端林表明", "有司試終南山望餘雪詩", "詠曰意盡"),
    ],
    "kr4i0035": [
        (1, "常建", "题破山寺后禅院", "径通幽处禅房花木深", "有十字句常建", "花木深等是也"),
        (1, "崔颢", "登黄鹤楼", "黄鹤一去不复返白云千载空悠悠", "有十四字句崔顥", "芳洲之樹何青青是也"),
        (1, "杜甫", "梦李白·其二", "三夜频梦君情亲见君意", "少陵與太白獨厚", "予故不得不辨"),
    ],
    "kr4j0085": [
        (3, "李清照", "如梦令·昨夜雨疏风骤", "风骤浓睡不消残酒", "李又有春晩如夢令", "極為人所膾炙"),
        (3, "李清照", "醉花阴·薄雾浓云愁永昼", "黄昏后有暗香盈袖莫道不消魂", "李易安作重陽醉花陰詞", "政易安作也"),
        (3, "李煜", "相见欢·无言独上西楼", "无言独上西楼月如", "南唐李後主重光名煜", "所謂亡國之音哀以思也"),
        (4, "苏轼", "水调歌头·明月几时有", "明月几时有把酒问青天", "明月幾時有把酒問青天", "快語也"),
        (4, "苏轼", "念奴娇·大江东去", "大江东去浪淘尽千古风流人物", "大江東去浪淘盡", "壯語也"),
        (7, "晏殊", "浣溪沙·一曲新词酒一杯", "一曲新词酒一杯去年天气旧亭台", "一曲新詞酒一杯", "浣溪沙春恨詞也"),
    ],
}
SOURCES = ("kr4h0140", *CI, "kr4i0062", *PASSAGES)


def source_kind(key):
    return "TITLE_NOTE" if key in CI or key == "kr4h0140" else "COMMENTARY"


def normalized_preface(text):
    return fold(text).replace("逹", "达").replace("懐", "怀")


def fold(text):
    return tokens(text).replace(" ", "")


def volumes(pack):
    key = pack["pack_id"]
    with zipfile.ZipFile(fetch(pack, HERE / "output/cache")) as archive:
        if archive.comment.decode() != pack["commit"]:
            raise ValueError(f"Wrong revision for {key}")
        for name in sorted(archive.namelist()):
            m = re.search(f"/{key}_" + r"(\d{3})\.txt$", name, re.I)
            if m:
                text = archive.read(name).decode()
                # Mandoku page breaks and half-line separators are structural.
                text = re.sub(r"<pb:[^>]*>|¶|^#.*$", "", text, flags=re.M)
                yield int(m[1]), [line.rstrip() for line in text.splitlines() if line.strip()]


def plain(text):
    return re.sub(r"[\s/()]", "", text)


def indent(line):
    return len(line) - len(line.lstrip("　"))


def grouped(lines, index, predicate):
    parts = []
    while index < len(lines) and predicate(lines[index]):
        parts.append(lines[index].strip())
        index += 1
    return "".join(parts), index


def headings(key, lines):
    # Author headings have two ideographic spaces. Poem headings have three
    # or four in the Tang edition. In the Song edition a biography follows
    # the author's name, and an indented gloss follows the quoted poem.
    author = ""
    for i, line in enumerate(lines[:-1]):
        depth = indent(line)
        title = line.strip()
        if key == "kr4i0062":
            if depth != 2:
                continue
            if indent(lines[i+1]) == 3 and not lines[i+1].lstrip().startswith("("):
                author = plain(title)
                continue
            body, j = grouped(lines, i+1, lambda s: indent(s) == 0)
            note, _ = grouped(lines, j, lambda s: indent(s) == 3 and s.lstrip().startswith("("))
            if not body or len(note) < 18 or not note.endswith(")"):
                continue
            title = title.split("(")[0]
        elif key == "kr4j0047":
            if depth != 3 or indent(lines[i+1]) != 4:
                continue
            author = CI[key]
            title = title.split("(")[0]
            note, j = grouped(lines, i+1, lambda s: indent(s) == 4)
            body = "".join(s for s in lines[j:j+5] if "□" not in s and indent(s) == 0)
        else:
            if key in CI:
                author = CI[key]
                if depth != 2:
                    continue
            elif depth == 2:
                author = plain(title)
                continue
            elif depth not in (3, 4):
                continue
            m = re.fullmatch(r"([^()]+)(\([^()]+\))", title)
            if not m:
                continue
            title, note = m.groups()
            extra, j = grouped(lines, i+1, lambda s: s.strip().startswith("(") and indent(s) >= 2)
            note += extra
            body, _ = grouped(lines, j, lambda s: indent(s) <= 1)
        opening = fold(re.sub(r"\([^()]*\)", "", body))[:12]
        note = plain(note)
        if (author and title not in ("句", "同前") and len(opening) == 12 and len(note) >= 2
                and note not in ("同前", "同上", "前題", "前韻", "用前韻")
                and not re.search(r"[○□�&;A-Za-z0-9<>【】\[\]]", note)):
            yield fold(author), fold(title), opening, note


def merged_witnesses(db):
    # Replay each attested edition separately. Never combine readings from
    # different copies to manufacture a matching opening or quotation.
    if not db.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='poetry_meta'").fetchone():
        return
    row = db.execute("SELECT value FROM poetry_meta WHERE key='merged_editions'").fetchone()
    if not row:
        return
    for _, pid, _, title, changes in json.loads(row[0]):
        author, body, form, dynasty = db.execute("""
            SELECT a.name_simp,p.content_simp,p.form_category,p.dynasty_id
            FROM poems p JOIN authors a ON a.id=p.author_id WHERE p.id=?""", (pid,)).fetchone()
        if dynasty in ("tang", "song", "song_north", "song_south"):
            copy = list(letters(body))
            for index, char in changes:
                copy[index] = char
            yield pid, author, title, "".join(copy), form


def unique_quote(db, author, title, quote, witnesses=()):
    if len(quote) < 8:
        return None
    originals = db.execute("""
        SELECT p.id,p.content_simp FROM authors a JOIN poems p ON a.id=p.author_id
        WHERE a.name_simp=? AND p.title_simp=?""", (author, title))
    copies = ((pid, body) for pid, name, work, body, _ in witnesses if (name, work) == (author, title))
    matches = {key for key, body in chain(originals, copies) if quote in fold(body)}
    return matches.pop() if len(matches) == 1 else None


def extract(db):
    # Index candidate passages, not all 300k+ poem bodies.
    result = {key: [] for key in SOURCES}
    witnesses = list(merged_witnesses(db))
    lookup = defaultdict(list)
    for key in SOURCES:
        for volume, lines in volumes(poetry_pack(key)):
            if key in PASSAGES:
                raw = plain("".join(lines))
                for vol, author, title, quote, start, end in PASSAGES[key]:
                    if volume != vol:
                        continue
                    if raw.count(start) != 1:
                        raise ValueError((key, vol, start))
                    i = raw.index(start)
                    text = raw[i:raw.index(end, i) + len(end)]
                    if len(text) > 400 or quote not in fold(text):
                        raise ValueError((key, vol, quote))
                    target = unique_quote(db, author, title, quote, witnesses)
                    if target:
                        result[key].append([target, volume, text])
            else:
                for author, title, opening, note in headings(key, lines):
                    lookup[author, opening].append((key, volume, title, note))

    hits = defaultdict(set)
    originals = db.execute("""
            SELECT p.id,a.name_simp,p.title_simp,substr(p.content_simp,1,40),p.form_category
            FROM poems p JOIN authors a ON a.id=p.author_id
            WHERE p.dynasty_id IN ('tang','song','song_north','song_south')""")
    for pid, name, title, intro, form in chain(originals, witnesses):
        for key, vol, heading, note in lookup.get((fold(name), fold(intro)[:12]), ()):
            if key in CI:
                if form != "CI" or heading not in ("又", fold(title.split("·")[0])):
                    continue
            elif form != "SHI" or fold(title) != heading:
                continue
            hits[key, vol, heading, note, fold(name), fold(intro)[:12]].add(pid)
    for (key, vol, _, note, *_), ids in hits.items():
        if len(ids) == 1:
            result[key].append([ids.pop(), vol, note])
    # Conflicting attributions for the same work in one volume need manual review.
    for key, rows in result.items():
        counts = Counter((pid, volume) for pid, volume, _ in rows)
        result[key] = sorted(row for row in rows if counts[tuple(row[:2])] == 1)
    return result


def checked_selections(data, field):
    if set(data) != set(SOURCES):
        raise ValueError("Missing or unknown commentary source")
    for key in SOURCES:
        if digest(canonical(data[key])) != poetry_pack(key)[field]:
            raise ValueError(f"Unreviewed commentary extract: {key}")
    return data


def reviewed_core():
    return checked_selections(json.loads(CORE_EXTRACT.read_bytes()), "extract_sha256")


def reviewed_full(db):
    return checked_selections(extract(db), "full_extract_sha256")


def verify_selections(db, full):
    # Reconstruct the source lists from SQLite without downloading the archives.
    sources = {}
    for i, key in enumerate(SOURCES, 1):
        pack = poetry_pack(key)
        sources[pack["name"]] = (i, key, pack["source_author"])
    original = {(key, pid, vol): text for key, rows in reviewed_core().items()
                for pid, vol, text in rows}
    rows = {key: [] for key in SOURCES}
    for work, author, kind, order, pid, simp, trad, intro, alt in db.execute("""
            SELECT source_work,source_author,kind,sort_order,poem_id,c.content_simp,c.content_trad,
                   p.preface_simp,p.preface_trad
            FROM poem_commentaries c JOIN poems p ON p.id=c.poem_id WHERE source_work!='毛诗序'"""):
        rank, key, expected_author = sources[work]
        index, vol = divmod(order, 1000)
        if (index, author, kind) != (rank, expected_author, source_kind(key)):
            raise ValueError(f"Invalid attribution: {work} {pid}")
        text = original.get((key, pid, vol), trad)
        if pair(text, "TRAD") != (simp, trad):
            normalized = normalized_preface(text)
            if not (kind == "TITLE_NOTE" and (simp, trad) == (intro, alt)
                    and fold(simp) == fold(trad) == normalized):
                raise ValueError(f"Invalid text: {work} {pid}")
        rows[key].append([pid, vol, text])
    for records in rows.values():
        records.sort()
    checked_selections(rows, "full_extract_sha256" if full else "extract_sha256")


if __name__ == "__main__":
    asset = ROOT / "app/src/main/assets/databases/poetry_core.db"
    with closing(sqlite3.connect(asset.as_uri() + "?mode=ro", uri=True)) as db:
        candidates = extract(db)
        if any(row not in candidates[key] for key, rows in reviewed_core().items() for row in rows):
            raise ValueError("Review required: commentary selections changed")
    print("PASS locked originals reproduce all curated selections")
