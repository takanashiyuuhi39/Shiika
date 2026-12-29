"""Check the shipped Phase 0 fixture. Run with Python 3 and FTS5 enabled."""
import argparse
import json
import sqlite3
from contextlib import closing
from pathlib import Path

from build_core_db import ASSET, SCHEMA, TRAD, eligible, parse_paragraph


def check(ok, message):
    if not ok:
        raise AssertionError(message)


def verify(db):
    schema = json.loads(SCHEMA.read_text(encoding="utf-8"))["database"]
    check(db.execute("PRAGMA integrity_check").fetchall() == [("ok",)], "SQLite integrity")
    check(not db.execute("PRAGMA foreign_key_check").fetchall(), "broken foreign key")
    check(db.execute("PRAGMA user_version").fetchone()[0] == schema["version"], "version")
    check(db.execute("SELECT identity_hash FROM room_master_table WHERE id=42").fetchone()
          == (schema["identityHash"],), "Room identity")
    counts = dict(db.execute("SELECT dynasty_id,count(*) FROM poems GROUP BY dynasty_id"))
    check(set(counts) == set(range(1, 7)) and all(2 <= n <= 3 for n in counts.values()), counts)
    print("PASS SQLite / Room v1 / sample:", dict(sorted(counts.items())))

    for table, field in [("poems", "title"), ("poems", "content"), ("authors", "name"),
                         ("cipai_info", "name"), ("collections", "name"), ("featured_lines", "text")]:
        rows = db.execute(f"SELECT {field}_simp,{field}_trad FROM {table}").fetchall()
        check(rows and all(s and s.strip() and TRAD(s) == t for s, t in rows), f"{table}.{field}")
    print("PASS OpenCC: 6 simp/trad field pairs")

    ids = set(db.execute("SELECT id FROM poems"))
    check(ids == set(db.execute("SELECT rowid FROM poem_fts")), "FTS rowids")
    cases = {
        "ALL": ("", "天阶", {301}),
        "TITLE_ONLY": ("{title_simp title_trad}:", "鸛雀", {302}),
        "CONTENT_ONLY": ("{content_simp content_trad}:", "臥看", {301}),
        "COLLECTION": ("collection_names:", "全宋词", {401, 402}),
    }

    def match(prefix, keyword):
        phrase = prefix + '"' + " ".join(keyword).replace('"', '""') + '"'
        return {row[0] for row in db.execute("SELECT rowid FROM poem_fts WHERE poem_fts MATCH ?", (phrase,))}

    for scope, (prefix, keyword, expected) in cases.items():
        hits = match(prefix, keyword)
        check(hits == expected, f"{scope} {hits}")
        print(f"PASS FTS5 {scope} {keyword} -> {sorted(hits)}")
    for scope, keyword in [("TITLE_ONLY", "天阶"), ("CONTENT_ONLY", "秋夕"),
                           ("COLLECTION", "秋夕"), ("COLLECTION", "樂府全宋")]:
        check(not match(cases[scope][0], keyword), f"scope leak: {scope}")

    variants = db.execute("""SELECT paragraph_index,start_offset,end_offset,base_text,variant_text,
                           content_simp FROM poem_variants JOIN poems ON poems.id=poem_id
                           WHERE title_simp='秋夕'""").fetchall()
    check({row[3:5] for row in variants} == {("天阶", "天街"), ("卧", "坐")}, "variant pairs")
    for index, start, end, base, _, text in variants:
        paragraph = text.splitlines()[index].encode("utf-16-le")
        check("一作" not in text and paragraph[start*2:end*2].decode("utf-16-le") == base, "offset")
    links = set(db.execute("""SELECT p.id,c.name_simp FROM poems p
                        JOIN poem_collections pc ON p.id=pc.poem_id
                        JOIN collections c ON pc.collection_id=c.id WHERE p.genre='词'"""))
    check(links == {(401, "全宋词"), (401, "东坡乐府"), (402, "全宋词"), (402, "漱玉词")}, links)
    print("PASS variants: 天阶/天街, 卧/坐 (UTF-16); collections: 2 x 2")

    lines = db.execute("""SELECT f.id,f.text_simp,p.content_simp,f.author_name=a.name_simp,
                          f.title=p.title_simp FROM featured_lines f JOIN poems p ON p.id=f.poem_id
                          JOIN authors a ON a.id=p.author_id ORDER BY f.id""").fetchall()
    check(lines and all(i == key and text in poem and author and title
                        for i, (key, text, poem, author, title) in enumerate(lines, 1)), "lines")
    print(f"PASS featured_lines: {len(lines)} contiguous IDs and matching sources")


def verify_filters():
    modern = dict(dynasty="近代", year=1949, death_year=1975)
    check(eligible(modern, 1975) and not eligible(modern, 1974), "inclusive cutoff")
    check(not eligible(dict(modern, death_year=None), 1975), "unknown death")
    check(not eligible(dict(modern, year=1950), 1975), "post-1949")
    clean, variants = parse_paragraph("𠮷天阶夜色凉如水。(天阶 一作：天街)")
    check(clean == "𠮷天阶夜色凉如水。" and variants[0][:4] == (2, 4, "天阶", "天街"), "explicit base")
    print("PASS year filters and explicit variants after supplementary characters")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("database", type=Path, nargs="?", default=ASSET)
    args = parser.parse_args()
    with closing(sqlite3.connect(args.database.resolve().as_uri() + "?mode=ro", uri=True)) as connection:
        verify(connection)
    verify_filters()
