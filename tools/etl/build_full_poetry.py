"""Build the optional poetry_full.db and SHA-256. Run build_core_db.py first.

Use --verify to recheck the local dist pair without accessing upstream hosts.
"""
import argparse
import json
import re
import sqlite3
import zipfile
from collections import Counter
from contextlib import closing
from tempfile import TemporaryDirectory

from build_core_db import ASSET, SCHEMA, build, load, stable
from compliance import digest, fetch
from extract_commentaries import SOURCES, verify_selections
from import_curated_corpus import GENRES, curated_rows
from poetry_sources import poetry_pack
from text_rules import HERE, SIMP, tokens

OUTPUT = HERE / "dist/poetry_full.db"
PACK = "chinese-poetry-full"
# Only selected ancient-text files. Ignore alternative editions, biographies,
# tags, unstructured notes and all other files in the repository.
BOOKS = {
    "全唐诗": (r"全唐诗/poet\.tang\.\d+\.json", 57607),
    "全宋诗": (r"全唐诗/poet\.song\.\d+\.json", 254248),
    "全宋词": (r"宋词/ci\.song\.\d+\.json", 21050),
    "元曲": (r"元曲/yuanqu\.json", 11057),
    "诗经": (r"诗经/shijing\.json", 305),
    "楚辞": (r"楚辞/chuci\.json", 65),
    "花间集": (r"五代诗词/huajianji/huajianji-[1-9x]-juan\.json", 497),
    "南唐二主词": (r"五代诗词/nantang/poetrys\.json", 45),
    "曹操诗集": (r"曹操诗集/caocao\.json", 26),
    "纳兰性德诗集": (r"纳兰性德/纳兰性德诗集\.json", 258),
}
UNSAFE = re.compile(r"[a-zA-Z0-9□○�<>【】〔〕［］\[\]（）(){}?＃]|编者按|編者按|校注|赏析|賞析|译文|譯文|按[：:]|注[：:]")


MODES = set("正宫 中吕 南吕 仙吕 黄钟 双调 越调 商调 大石调 小石调 般涉调 商角调".split())


def qu_metadata(title):
    # Some upstream headings contain a truncated first line in place of a tune.
    if re.search(r"[，。！？；：、]|^・|・$|同前|同上", title):
        return None
    work, _, label = title.rpartition("・")
    mode, _, tune = label.rpartition("/")
    if mode and mode not in MODES:
        return None
    if work in MODES:
        mode = work
    # Avoid inventing a play, song form or tune when a heading conflates
    # the tune and subtitle. Keep the original heading for these records.
    play = work != "不知宫调" and len(work) >= 4
    if not re.fullmatch(r"[\u3400-\u9fff]{1,12}", tune):
        return None
    return dict(dynasty="元", form_category="QU", subgenre="ZAJU" if play else "QU",
                gongdiao=mode or None, qupai_name=tune if play or "/" in label else None)


def additional_text(item, book):
    # Preserve traditional-source priority and use only ancient text fields.
    title = item["title"].strip()
    author = (item.get("author") or "").strip()
    fields = {"source_script": "SIMP", "title": title}
    if book in ("诗经", "楚辞"):
        lines = [p.replace("?", "？").replace("<激楚>", "《激楚》") for p in item["content"]]
        if book == "诗经":
            fields.update(author="佚名", dynasty="先秦", genre="四言诗")
        else:
            fields.update(author=author, dynasty="先秦" if author in ("屈原", "宋玉", "景差") else "汉",
                          genre="古体诗", subgenre="SAOTI")
    elif book == "曹操诗集":
        # The only parentheticals in this edition are short variant readings.
        lines = [re.sub(r"\(\w+ 一作：\w+\)", "", p) for p in item["paragraphs"]]
        fields.update(author="曹操", dynasty="汉", genre="乐府")
    elif book == "纳兰性德诗集":
        lines = [p.strip() for p in item["para"] if p.strip()]
        fields.update(author=author, dynasty="清", genre="古体诗", death_year=1685)
        tune = title.split("·")[0]
        if (("·" in title and tune not in ("拟古", "南海子", "汤泉应制", "拟冬日景忠山应制"))
                or title == "玉连环影"):
            fields.update(genre="词", cipai=tune)
    else:
        lines = item["paragraphs"]
        author = SIMP(author.split()[0])
        epoch = "唐" if book == "花间集" and author in ("温庭筠", "皇甫松", "薛昭蕴", "牛峤", "韦庄") else "五代十国"
        fields.update(author=author, dynasty=epoch, genre="词", cipai=SIMP(item["rhythmic"].split("・")[0]))
    return dict(fields, paragraphs=lines)


def normalize(item, book, song):
    if book not in ("全唐诗", "全宋诗", "全宋词", "元曲"):
        row = additional_text(item, book)
        body = "".join(row["paragraphs"])
        if not (row["author"] and row["title"] and body):
            return "missing_metadata"
        if UNSAFE.search(body + row["author"] + row["title"] + row.get("cipai", "")):
            return "editorial_or_damaged"
        identity = stable("body", tokens(body))
        return identity, dict(row, source_pack=PACK, source_id="full:" + identity, collections=[book])
    author = (item.get("author") or "").strip()
    lines = [line.strip() for line in item["paragraphs"] if line.strip()]
    body = "".join(lines)
    ci = book == "全宋词"
    title = (item.get("rhythmic" if ci else "title") or "").strip()
    if not (author and title and body):
        return "missing_metadata"
    if UNSAFE.search(body + author + title):
        return "editorial_or_damaged"
    text = tokens(body)
    if not text:
        return "missing_text"
    identity = stable("body", text)
    row = dict(source_pack=PACK, source_id="full:" + identity, author=author, title=title,
               paragraphs=lines, collections=[book], source_script="SIMP" if ci or book == "元曲" else "TRAD")
    if book == "元曲":
        metadata = qu_metadata(title)
        if not metadata:
            return "unclear_qu_heading"
        # Eight plays encode the work in the author field. Keep the work
        # searchable without creating a different author for every play.
        play = re.fullmatch(r"([^《》]+)《([^《》]+)》", author)
        if play:
            row.update(author=play[1], title=f"《{play[2]}》{title}")
        row.update(metadata)
    else:
        row["dynasty"] = "唐" if book == "全唐诗" else song.get(SIMP(author), "宋")
        if ci:
            tune = title.split("・")[0].strip()
            first = re.split("[，。？！、；]", lines[0])[0]
            if not tune or not first:
                return "missing_cipai_or_opening"
            row.update(genre="词", cipai=tune, title=tune + "·" + first)
        else:
            clauses = re.split("[，。！？；]", body.rstrip("，。！？；"))
            sizes = {len(c) for c in clauses if c.isalpha()}
            row["genre"] = (GENRES.get((len(clauses[0]), len(clauses)), "古体诗")
                            if len(sizes) == 1 and all(c.isalpha() for c in clauses) else "古体诗")
    return identity, row


def source_manifest():
    return [poetry_pack(key) for key in (PACK, "mao-shi", *SOURCES)]


def extend(corpus):
    pack = poetry_pack(PACK)
    corpus.audit.packs[PACK] = pack
    db = corpus.db
    seen = {stable("body", tokens(body)) for body, in db.execute("SELECT content_simp FROM poems")}
    song = dict(db.execute("SELECT name_simp,primary_dynasty_id FROM authors WHERE primary_dynasty_id LIKE 'song%'"))
    with zipfile.ZipFile(fetch(pack, HERE / "output/cache")) as archive:
        if archive.comment.decode() != pack["commit"]:
            raise ValueError("Archive commit mismatch")
        root = "chinese-poetry-" + pack["commit"] + "/"
        db.execute("CREATE TABLE poetry_meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.executemany("INSERT INTO poetry_meta VALUES(?,?)", [
            ("license", archive.read(root + "LICENSE").decode()),
            ("sources", json.dumps(source_manifest(), ensure_ascii=False, sort_keys=True)),
        ])
        for book, (pattern, expected) in BOOKS.items():
            reasons = Counter()
            count = 0
            for path in sorted(archive.namelist()):
                if not re.fullmatch(pattern, path.removeprefix(root)):
                    continue
                for index, item in enumerate(json.loads(archive.read(path))):
                    count += 1
                    result = normalize(item, book, song)
                    if isinstance(result, str):
                        reason = result
                    else:
                        identity, row = result
                        if identity not in seen:
                            before = len(corpus.poems)
                            corpus.add(row)
                            if len(corpus.poems) > before:
                                seen.add(identity)
                                reasons["accepted"] += 1
                            continue
                        reason = "duplicate_body"
                    reasons[reason] += 1
                    corpus.audit.totals[PACK]["input"] += 1
                    corpus.audit.reasons[reason] += 1
                    corpus.report.writerow([f"{path.removeprefix(root)}#{index}", item.get("title"),
                                            item.get("author"), reason, book, PACK])
            print(book, count, dict(reasons), flush=True)
            # Whole collections such as the Shi Jing are already in the core.
            if count != expected or not (reasons["accepted"] or reasons["duplicate_body"]):
                raise ValueError(f"Incomplete input: {book}")


def verify(path):
    schema = load(SCHEMA)["database"]
    with closing(sqlite3.connect(path.as_uri() + "?mode=ro", uri=True)) as db:
        db.execute("ATTACH DATABASE ? AS core", (ASSET.as_uri() + "?mode=ro",))
        if (db.execute("PRAGMA user_version").fetchone() != (schema["version"],)
                or db.execute("SELECT identity_hash FROM room_master_table WHERE id=42").fetchone()
                != (schema["identityHash"],) or db.execute("PRAGMA integrity_check").fetchall() != [("ok",)]
                or db.execute("PRAGMA foreign_key_check").fetchone()):
            raise ValueError("Invalid Room database")
        for table in [e["tableName"] for e in schema["entities"]] + ["poem_fts"]:
            if db.execute(f"SELECT * FROM core.{table} EXCEPT SELECT * FROM main.{table} LIMIT 1").fetchone():
                raise ValueError(f"Missing or changed core row: {table}")
        if db.execute("""SELECT * FROM main.poem_commentaries WHERE source_work='毛诗序'
                         EXCEPT SELECT * FROM core.poem_commentaries LIMIT 1""").fetchone():
            raise ValueError("Unexpected Mao preface outside the curated Shi Jing")
        metadata = dict(db.execute("SELECT key,value FROM poetry_meta"))
        if json.loads(metadata["sources"]) != source_manifest():
            raise ValueError("Poetry sources differ from R7 registry")
        verify_selections(db, full=True)
        selected = dict(db.execute("""SELECT name_simp,count(*) FROM collections b
                                     JOIN poem_collections c ON c.collection_id=b.id GROUP BY b.id"""))
        if not all(selected.get(book) for book in BOOKS):
            raise ValueError(f"Missing collection: {selected}")
        # Paragraph breaks and every supplementary character must coincide, even
        # when a pair of conversions would cancel out in the total UTF-16 length.
        boundaries = re.compile(r"[\U00010000-\U0010ffff\n]")
        for key, simp, trad in db.execute("SELECT id,content_simp,content_trad FROM poems"):
            if (not simp or len(simp) != len(trad) or
                    [m.start() for m in boundaries.finditer(simp)] != [m.start() for m in boundaries.finditer(trad)]):
                raise ValueError(f"Non-parallel poem: {key}")
        count, = db.execute("SELECT count(*) FROM poems").fetchone()
        if (count < 300000 or db.execute("SELECT count(*) FROM poem_fts").fetchone() != (count,)
                or db.execute("SELECT id FROM poems EXCEPT SELECT poem_id FROM poem_fts LIMIT 1").fetchone()
                or db.execute("SELECT 1 FROM poem_fts GROUP BY content_tokens HAVING count(*)>1 LIMIT 1").fetchone()):
            raise ValueError("Incomplete corpus or FTS index")
        if db.execute("""SELECT 1 FROM poems p JOIN authors a ON a.id = p.author_id
                WHERE notes IS NOT NULL OR translation IS NOT NULL OR appreciation IS NOT NULL
                OR ((dynasty_id='modern_pre_1949' OR form_category='MODERN')
                    AND (a.death_year IS NULL OR a.death_year > 1955)) LIMIT 1""").fetchone():
            raise ValueError("R7 eligibility")
        print("PASS full Room identity, integrity, core superset, FTS coverage and R7", count, flush=True)


def main():
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    (HERE / "output").mkdir(exist_ok=True)
    with TemporaryDirectory(dir=HERE / "output") as directory:
        temp = Path(directory) / OUTPUT.name
        build(curated_rows(), temp, extend=extend)
        verify(temp)
        sha = digest(temp)
        sidecar = temp.with_suffix(".db.sha256")
        sidecar.write_text(f"{sha}  {OUTPUT.name}\n", "ascii", newline="\n")
        for name in ("anomalies_report.csv", "compliance_audit_summary.md"):
            (temp.parent / name).replace(HERE / "output" / ("full_" + name))
        temp.replace(OUTPUT)
        sidecar.replace(OUTPUT.with_suffix(".db.sha256"))
        print(OUTPUT, OUTPUT.stat().st_size, sha)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify", action="store_true")
    if parser.parse_args().verify:
        pair = OUTPUT.with_suffix(".db.sha256").read_text("ascii").split()
        if pair != [digest(OUTPUT), OUTPUT.name]:
            raise ValueError("Full poetry checksum mismatch")
        verify(OUTPUT)
    else:
        main()
