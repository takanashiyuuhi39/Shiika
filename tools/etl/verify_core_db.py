"""Validate the packaged curated database, including all legacy fixtures and a pinned rebuild."""
import argparse
from collections import Counter
import csv
import io
import json
import sqlite3
import tempfile
from contextlib import closing, redirect_stdout
from pathlib import Path

from build_core_db import ASSET, SCHEMA, build, load
from extract_commentaries import verify_selections
from import_curated_corpus import curated_rows
from text_rules import HERE, OVERRIDES, pair, parse_paragraph, tokens

AUTUMN = "poem:tang:du_mu:qiu_xi"
MOON = "poem:song_north:su_shi:shui_diao_ge_tou_ming_yue"
TOWER = "poem:tang:wang_zhi_huan:deng_guan_que_lou"


def check(ok, message):
    if not ok:
        raise AssertionError(message)


def verify_schema(db):
    schema = load(SCHEMA)["database"]
    check(db.execute("PRAGMA integrity_check").fetchall() == [("ok",)], "integrity")
    check(not db.execute("PRAGMA foreign_key_check").fetchall(), "foreign keys")
    check(db.execute("PRAGMA user_version").fetchone()[0] == schema["version"] == 3, "version")
    check(db.execute("SELECT identity_hash FROM room_master_table WHERE id=42").fetchone()
          == (schema["identityHash"],), "Room identity")
    for entity in schema["entities"]:
        table = entity["tableName"]
        fields = db.execute(f"PRAGMA table_info({table})").fetchall()
        pks = [f[1] for f in fields if f[5]]
        check(pks and all(f[2] == "TEXT" for f in fields if f[5]), table)
        for pk in pks:
            values = db.execute(f"SELECT {pk} FROM {table}").fetchall()
            check(values and all(isinstance(v, str) and v and not v.isdecimal() for v, in values), table)
        for _, col, *_ in fields:
            if col.endswith("_simp"):
                rows = db.execute(f"SELECT {col},{col[:-5]}_trad FROM {table}").fetchall()
                check(all((s and t) or (col == "preface_simp" and s is None and t is None)
                          for s, t in rows), col)

    registry = load(OVERRIDES / "id_registry.json")
    poem_ids = {p[0] for p in db.execute("SELECT id FROM poems")}
    check(poem_ids >= set(registry["poems"].values()), "sample IDs")
    check(1000 <= len(poem_ids) <= 3000, "poem budget")
    check({a[0] for a in db.execute("SELECT id FROM authors")} >= set(registry["authors"].values()),
          "author IDs")
    check(db.execute("SELECT count(*) FROM poem_fts").fetchone() == (len(poem_ids),), "FTS cardinality")
    check({p[0] for p in db.execute("SELECT poem_id FROM poem_fts")} == poem_ids, "FTS IDs")
    check(set(db.execute("SELECT * FROM entity_redirects")) ==
          {(r["old_id"], r["new_id"], r["entity_type"]) for r in registry["redirects"]}, "redirects")
    check(db.execute("SELECT dynasty_span,wiki_title FROM authors WHERE name_simp='李清照'").fetchone()
          == ("北宋·南宋", "李清照"), "author patch")
    check(set(db.execute("SELECT primary_dynasty_id FROM authors WHERE name_simp='佚名'"))
          == {("pre_qin",), ("han",), ("tang",)}, "anonymous")
    check(db.execute("SELECT count(*) FROM poem_collections WHERE poem_id=?", (AUTUMN,)).fetchone()
          == (2,), "cross-collection")
    check(db.execute("""SELECT count(*) FROM cipai_aliases a JOIN cipai_patterns p USING(cipai_id)
                      WHERE a.alias_simp='忆仙姿' AND p.char_count=33 AND p.source='LONGPU'""").fetchone() == (1,), "cipai")
    print(f"PASS Room v3: {len(schema['entities'])} TEXT-key tables, {len(poem_ids)} poems, "
          "dual scripts, registry, redirects, aliases, collections, manual patches")


def verify_cipai(db):
    names = dict(db.execute("SELECT canonical_name_simp,id FROM cipai_info"))
    check(names["如梦令"] == "cipai:ru_meng_ling" and names["水调歌头"] == "cipai:shui_diao_ge_tou",
          "stable cipai IDs")
    works = db.execute("""SELECT title_simp, cipai_id FROM poems WHERE form_category='CI'""").fetchall()
    check(len(works) == 713 and all(key and names.get(title.split("·")[0]) == key for title, key in works),
          "incorrect or missing tune association")
    required = {key for key, in db.execute("""SELECT cipai_id FROM poems WHERE form_category='CI'
                                            GROUP BY cipai_id HAVING count(*) >= 5""")}
    for name in ("水调歌头 如梦令 念奴娇 浣溪沙 菩萨蛮 蝶恋花 清平乐 虞美人 鹧鸪天 临江仙 满江红 沁园春 "
                 "卜算子 点绛唇 西江月 江城子 定风波 渔家傲 水龙吟 永遇乐 声声慢 青玉案 苏幕遮 浪淘沙 "
                 "鹊桥仙 满庭芳 破阵子 醉花阴 相见欢").split():
        required.add(names[name])
    patterns = db.execute("""SELECT cipai_id,variant_name,char_count,pattern_text FROM cipai_patterns
                             WHERE source='QINDING'""").fetchall()
    check(required <= {key for key, *_ in patterns}, "missing high-frequency patterns")
    check(all(n == sum(c in "平仄中" for c in text) for _, _, n, text in patterns), "slot counts")
    check(db.execute("SELECT count(*) FROM cipai_patterns WHERE source='LONGPU'").fetchone() == (1,),
          "legacy pattern")
    print(f"PASS {len(works)} linked ci, {len(required)} required tunes, {len(patterns)} Qinding patterns")


def verify_prosody(db):
    directory = HERE.parents[1] / "core/prosody/src/main/resources/prosody"

    def table(name):
        with (directory / (name + ".tsv")).open(encoding="utf-8") as stream:
            yield from csv.reader(stream, delimiter="\t")

    fold = {v: key for key, variants in table("variants") for v in variants}
    frequency = Counter()
    pairs, regulated = set(), set()
    for genre, simp, trad in db.execute("SELECT subgenre,content_simp,content_trad FROM poems"):
        check(len(simp) == len(trad), "parallel body lengths")
        frequency.update(c for c in simp if "\u4e00" <= c <= "\u9fff")
        pairs.update((a, b) for a, b in zip(simp, trad) if a != b)
        if genre in ("WUJUE", "QIJUE", "WULV", "QILV"):
            regulated.update(fold.get(c, c) for c in simp if c.isalpha())
    common = sorted((c for c in frequency if frequency[c] >= 2), key=lambda c: (-frequency[c], c))
    check("".join(common) == (directory / "common.txt").read_text("utf-8").strip(), "rhyme frequency order")
    for name, expected in (("pingshui", 106), ("cilin", 19), ("zhonghua", 14)):
        check(len({group for group, _, _ in table(name)}) == expected, name)
        readings = {}
        for group, tone, chars in table(name):
            for char in chars:
                readings.setdefault(char, set()).add((group, tone))
        check(regulated <= readings.keys(), (name, "missing regulated characters", regulated - readings.keys()))
        for a, b in pairs:
            check(readings.get(fold.get(a, a)) == readings.get(fold.get(b, b)), (name, a, b))
    print(f"PASS script parity across all bodies, {len(regulated)} regulated characters in each book")


def verify_fts(db):
    def hits(text, scope):
        prefix = {"ALL": "", "TITLE_ONLY": "title_tokens:", "CONTENT_ONLY": "content_tokens:",
                  "COLLECTION": "collection_tokens:"}[scope]
        phrase = prefix + '"' + tokens(text) + '"'
        return {r[0] for r in db.execute("SELECT poem_id FROM poem_fts WHERE poem_fts MATCH ?", (phrase,))}

    cases = [
        ("TITLE_ONLY", "夕", {AUTUMN}), ("ALL", "天阶", {AUTUMN}),
        ("CONTENT_ONLY", "臥看", {AUTUMN}), ("TITLE_ONLY", "鹳雀", {TOWER}),
        ("TITLE_ONLY", "鸛雀", {TOWER}), ("ALL", "子瞻", {MOON}),
        ("ALL", "東坡居士", {MOON}), ("COLLECTION", "東坡樂府", {MOON}),
    ]
    for scope, text, expected in cases:
        result = hits(text, scope)
        check(expected <= result if text == "夕" else result == expected, (text, result))
        print(f"PASS {scope} {text} -> {next(iter(expected))}")
    for scope, keyword in [("TITLE_ONLY", "天阶"), ("CONTENT_ONLY", "秋夕"),
                           ("COLLECTION", "子瞻"), ("COLLECTION", "樂府全宋")]:
        check(not hits(keyword, scope), f"scope leak: {keyword}")
    check(len(hits("全宋词", "COLLECTION")) == 2, "collection count")
    check(MOON in hits("月", "ALL"), "single character")
    check(len(hits("詩經", "COLLECTION")) == 305, "Shi Jing")
    check(hits("床前明月光", "CONTENT_ONLY") == hits("靜夜思", "TITLE_ONLY") != set(), "curated Tang")
    check(db.execute("SELECT title_tokens FROM poem_fts WHERE poem_id=?", (TOWER,)).fetchone()
          == ("登 鹳 雀 楼",), "simplified unigram storage")


def substring(text, paragraph, start, end):
    return text.splitlines()[paragraph].encode("utf-16-le")[start * 2:end * 2].decode("utf-16-le")


def verify_text(db):
    variants = db.execute("""SELECT paragraph_index,start_offset,end_offset,base_text,variant_text,
                           content_simp FROM poem_variants JOIN poems ON poems.id=poem_id
                           WHERE poem_id=? AND granularity='INLINE'""", (AUTUMN,)).fetchall()
    check({v[3:5] for v in variants} == {("天阶", "天街"), ("卧", "坐")}, "inline")
    for index, start, end, base, _, text in variants:
        check("一作" not in text and substring(text, index, start, end) == base, "offset")
    check(db.execute("""SELECT base_text,variant_text,start_offset FROM poem_variants
                       WHERE granularity='NOTE_ONLY' AND poem_id=?""", (AUTUMN,)).fetchall()
          == [("银", "红", None)], "manual reading")
    for trigger in ["一作", "又作", "亦作", "本作", "或作"]:
        clean, _, items, _ = parse_paragraph(f"𠮷天阶(天阶 {trigger}：天街)", 0, False)
        check(items[0]["start_offset"] == 2 and items[0]["end_offset"] == 4 and clean == "𠮷天阶", trigger)
    text, spans = db.execute("""SELECT content_simp,chenzi_spans_json FROM poems
                              WHERE qupai_name='四块玉' AND gongdiao='南吕'""").fetchone()
    check([substring(text, s["paragraph_index"], s["start_offset"], s["end_offset"])
           for s in json.loads(spans)] == ["时", "时"], "chenzi")
    clean, fillers, readings, notes = parse_paragraph("𠮷（时）饮（又作酌）（注：校记）", 0, True)
    check(clean == "𠮷时饮" and fillers[0]["start_offset"] == 2 and readings[0]["start_offset"] == 3
          and notes == ["（注：校记）"], "mixed annotations")
    check(not db.execute("""SELECT 1 FROM poem_variants v JOIN poems p ON v.poem_id=p.id
                          WHERE p.form_category='QU'""").fetchone(), "chenzi leaked")
    check(db.execute("SELECT preface_simp FROM poems WHERE id=?", (MOON,)).fetchone()[0].startswith("丙辰中秋"),
          "preface")
    lines = db.execute("""SELECT f.rowid,f.text_simp,p.content_simp,f.author_name=a.name_simp,
                         f.title=p.title_simp FROM featured_lines f JOIN poems p ON p.id=f.poem_id
                         JOIN authors a ON a.id=p.author_id ORDER BY f.rowid""").fetchall()
    check(len(lines) >= 1000 and all(i == key and line in poem and "丙辰" not in line and author and title
                        for i, (key, line, poem, author, title) in enumerate(lines, 1)), "featured lines")
    check(pair("白发干戈诗云皇后松风余亦钟山千里", "SIMP")[1] == "白髮干戈詩云皇后松風余亦鍾山千里", "dictionary")
    check(pair("夢裡", "TRAD") == ("梦里", "夢裡"), "preserve traditional source")
    check(db.execute("SELECT title_trad,source_script FROM poems WHERE id=?", (TOWER,)).fetchone()
          == ("登鸛雀樓", "TRAD"), "source script")
    print(f"PASS UTF-16, INLINE / NOTE_ONLY, chenzi, OpenCC overrides, {len(lines)} body-only lines")


def verify_compliance(db):
    kinds = dict(db.execute("SELECT kind,count(*) FROM poem_commentaries GROUP BY kind"))
    check(kinds == {"TITLE_NOTE": 325, "COMMENTARY": 243}, "curated commentaries")
    verify_selections(db, full=False)
    check(not db.execute("""SELECT 1 FROM poem_commentaries c JOIN poems p ON p.id=c.poem_id
                           WHERE c.source_work='毛诗序' AND (c.source_author IS NOT NULL
                           OR p.dynasty_id!='pre_qin' OR c.sort_order != (c.kind='COMMENTARY')
                           OR NOT EXISTS (SELECT 1 FROM poem_collections pc JOIN collections b
                             ON b.id=pc.collection_id WHERE pc.poem_id=p.id AND b.name_simp='诗经'))""").fetchone(),
          "unreviewed commentary")
    check(db.execute("""SELECT count(DISTINCT poem_id) FROM poem_commentaries
                        WHERE source_work='毛诗序' AND kind='TITLE_NOTE'""").fetchone()
          == (305,), "ambiguous titles")
    print("PASS public domain prefaces and commentary", kinds)
    check(not db.execute("""SELECT 1 FROM poems WHERE notes IS NOT NULL OR translation IS NOT NULL
                          OR appreciation IS NOT NULL OR content_simp GLOB '*[()（）]*'""").fetchone(),
          "editorial material")
    modern = db.execute("""SELECT a.name_simp,a.death_year,count(*) FROM poems p JOIN authors a ON p.author_id=a.id
                           WHERE dynasty_id='modern_pre_1949' OR form_category='MODERN' GROUP BY 1,2""").fetchall()
    check(set(modern) == {("鲁迅", 1936, 1), ("秋瑾", 1907, 1), ("谭嗣同", 1898, 36), ("黄遵宪", 1905, 12)},
          "reviewed authors")
    check(not db.execute("""SELECT 1 FROM poems WHERE CAST(year_hint AS INTEGER)>1949""").fetchone(), "work year")
    check(not db.execute("""SELECT 1 FROM featured_lines f JOIN poems p ON f.poem_id=p.id
                          WHERE instr(p.content_trad,f.text_trad)=0 OR f.text_simp GLOB '*[()（）□�]*'""").fetchone(),
          "traditional excerpts")
    print("PASS R7: no unreviewed notes, translations or appreciations, 50 reviewed modern poems")


def verify_pipeline(tmp, asset):
    source, target = tmp / "fixtures.json", tmp / "test.db"
    rows = list(curated_rows())
    source.write_text(json.dumps(rows[::-1]), encoding="utf-8")
    with redirect_stdout(io.StringIO()):
        report = build(source, target)
    with report.open(encoding="utf-8-sig") as stream:
        check(all(row["reason"] == "unknown_brackets" for row in csv.DictReader(stream)), "unexpected anomaly")
    summary = (tmp / "compliance_audit_summary.md").read_text("utf-8")
    check(f"总输入 {len(rows)}，入库 {len(rows)}，拒收 0。近代诗 50 首" in summary, "audit totals")
    for row in rows:
        if row["dynasty"] == "近代":
            check(f'| {row["death_year"]} | {row["source_pack"]} | {row["source_id"]} |' in summary, "audit row")
    check(asset.stat().st_size <= 8_000_000, "APK asset budget")
    check(asset.read_bytes() == target.read_bytes(), "non-deterministic or stale asset")
    with closing(sqlite3.connect(target)) as db:
        db.execute("INSERT INTO poem_fts(poem_fts) VALUES('integrity-check')")
    print("PASS byte-identical reversed rebuild, FTS5 integrity-check and audit rows")

    base = dict(source_pack="shiika-sample", author="佚名", dynasty="汉", genre="乐府", title="样例", paragraphs=["一二三四五，六七八九十。"])
    modern = dict(base, dynasty="近代", year=1949)
    bad = [
        dict(base, author=""), dict(modern), dict(modern, death_year=1956),
        dict(modern, year=1950, death_year=1955), dict(base, genre="词", cipai="无此调"),
        dict(base, title="复本", paragraphs=["一二三四五，六七八九十。（待核版本）"]),
        dict(modern, title="边界", death_year=1955),
    ]
    for i, row in enumerate(bad):
        row["source_id"] = f"test:{i}"
    source.write_text(json.dumps(bad), encoding="utf-8")
    with redirect_stdout(io.StringIO()):
        report = build(source, target)
    with report.open(encoding="utf-8-sig") as stream:
        reasons = {row["reason"] for row in csv.DictReader(stream)}
    check(reasons == {"missing_author", "missing_death_year", "death_year_exceeded", "post_1949",
                      "unmatched_cipai", "unknown_brackets", "possible_duplicate"}, reasons)
    with closing(sqlite3.connect(target)) as db:
        check(db.execute("SELECT count(*) FROM poems").fetchone() == (3,), "eligibility")
        check(db.execute("SELECT notes FROM poems WHERE title_simp='复本'").fetchone()
              == (None,), "bracket residue leaked into notes")
    with redirect_stdout(io.StringIO()):
        build(source, target, 1954)
    with closing(sqlite3.connect(target)) as db:
        check(db.execute("SELECT count(*) FROM poems").fetchone() == (2,), "custom cutoff")
    print("PASS cutoff and anomalies_report.csv:", ", ".join(sorted(reasons)))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("database", type=Path, nargs="?", default=ASSET)
    args = parser.parse_args()
    with closing(sqlite3.connect(args.database.resolve().as_uri() + "?mode=ro", uri=True)) as connection:
        verify_schema(connection)
        verify_cipai(connection)
        verify_prosody(connection)
        verify_fts(connection)
        verify_text(connection)
        verify_compliance(connection)
    with tempfile.TemporaryDirectory() as directory:
        verify_pipeline(Path(directory), args.database)
