"""Build Shiika's versioned Room asset from local JSON, without network access."""
import argparse
import hashlib
import json
import re
import sqlite3
import tempfile
from contextlib import closing
from pathlib import Path

from opencc import OpenCC

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
SCHEMA = ROOT / "core/data/schemas/app.shiika.data.PoetryCoreDatabase/1.json"
ASSET = ROOT / "app/src/main/assets/databases/poetry_core.db"
DYNASTIES = {"先秦": 1, "汉": 2, "唐": 3, "宋": 4, "元": 5, "近代": 6}
SIMP = OpenCC("t2s").convert
TRAD = OpenCC("s2t").convert
VARIANT = re.compile(
    r"[（(]\s*([^（）()，。！？；：:\s]*?)\s*一作\s*[:：]?\s*"
    r"[「『“\"]?([^（）()「」『』“”\"\s]+?)[」』”\"]?\s*[）)]"
)


def stable_id(*keys):
    # Keep user references stable when an unrelated input file is added or filtered.
    digest = hashlib.blake2b("\0".join(keys).encode(), digest_size=8).digest()
    return int.from_bytes(digest, "big") & ((1 << 63) - 1)


def utf16_len(text):
    return len(text.encode("utf-16-le")) // 2


def parse_paragraph(text):
    """Resolve inline (一作X) or explicit (Y 一作：X) against the cleaned paragraph."""
    text = SIMP(text.strip())
    clean, variants, cursor = "", [], 0
    for match in VARIANT.finditer(text):
        clean += text[cursor:match.start()]
        base, alt = match.groups()
        if not base:
            # The abbreviated notation assumes an equal-length reading immediately before it.
            base = clean.rstrip("，。！？；、")[-len(alt):]
        start = clean.rfind(base)
        if not base or start < 0 or re.search(r"[，。！？；、\s]", base):
            raise ValueError(f"Cannot locate variant in {text!r}")
        offset = utf16_len(clean[:start])
        variants.append((offset, offset + utf16_len(base), base, alt, match[0]))
        cursor = match.end()
    clean += text[cursor:]
    if not clean or re.search(r"[（(][^（）()]*一作", clean):
        raise ValueError(f"Invalid paragraph or unresolved variant: {text!r}")
    return clean, variants


def featured_lines(paragraphs):
    """Keep short complete sentences with two or three substantial clauses."""
    seen = set()
    for paragraph in paragraphs:
        for line in re.findall(r"[^。！？；]+[。！？]", paragraph):
            line = line.strip()
            clauses = re.split("[，、]", line[:-1])
            if (2 <= len(clauses) <= 3 and all(3 <= len(s) <= 10 and s.isalpha() for s in clauses)
                    and line not in seen):
                seen.add(line)
                yield line


def create_schema(db):
    schema = json.loads(SCHEMA.read_text(encoding="utf-8"))["database"]
    for entity in schema["entities"]:
        for item in [entity, *entity.get("indices", [])]:
            db.execute(item["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
    for sql in schema["setupQueries"]:
        db.execute(sql)
    db.execute(f"PRAGMA user_version = {schema['version']}")
    db.execute("""CREATE VIRTUAL TABLE poem_fts USING fts5(
        title_simp, title_trad, content_simp, content_trad, collection_names,
        tokenize='unicode61'
    )""")


def records(source):
    files = sorted(source.rglob("*.json")) if source.is_dir() else [source]
    if not files:
        raise ValueError(f"No JSON files under {source}")
    for path in files:
        data = json.loads(path.read_text(encoding="utf-8-sig"))
        yield from data if isinstance(data, list) else [data]


def eligible(row, max_death_year):
    year = row.get("year")
    if year is not None and int(year) > 1949:
        return False
    if SIMP(row["dynasty"]) == "近代":
        death = row.get("death_year")
        if death is None or not 0 < int(death) <= max_death_year:
            return False
        if year is None and int(death) > 1949:
            return False  # Without a year this may be a post-1949 work.
    return True


def add_poem(db, row):
    dynasty = SIMP(row["dynasty"])
    epoch = DYNASTIES[dynasty]
    author, title = SIMP(row["author"].strip()), SIMP(row["title"].strip())
    raw = row["paragraphs"]
    if not author or not title or not isinstance(raw, list) or not raw:
        raise ValueError(f"Missing title, author or paragraphs: {row}")
    poem_id = row.get("id", stable_id(dynasty, author, title))
    author_id = stable_id(dynasty, author)
    db.execute("""INSERT INTO authors(id,name_simp,name_trad,dynasty_id,birth_year,death_year)
                  VALUES(?,?,?,?,?,?) ON CONFLICT(id) DO NOTHING""",
               (author_id, author, TRAD(author), epoch, row.get("birth_year"), row.get("death_year")))
    cipai_id = None
    if row.get("cipai"):
        name = SIMP(row["cipai"])
        cipai_id = stable_id(name)
        db.execute("""INSERT INTO cipai_info(id,name_simp,name_trad)
                      VALUES(?,?,?) ON CONFLICT(id) DO NOTHING""", (cipai_id, name, TRAD(name)))

    parsed = [parse_paragraph(p) for p in raw]
    paragraphs = [p for p, _ in parsed]
    content = "\n".join(paragraphs)
    lines = list(featured_lines(paragraphs))
    title_trad, content_trad = TRAD(title), TRAD(content)
    db.execute("""INSERT INTO poems(id,title_simp,title_trad,author_id,dynasty_id,genre,cipai_id,
                  year_hint,content_simp,content_trad,notes,translation,appreciation,is_featured)
                  VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
               (poem_id, title, title_trad, author_id, epoch, SIMP(row["genre"]), cipai_id,
                str(row.get("year") or dynasty), content, content_trad, row.get("notes"),
                row.get("translation"), row.get("appreciation"), bool(lines)))
    for index, (_, variants) in enumerate(parsed):
        db.executemany("""INSERT INTO poem_variants(poem_id,paragraph_index,start_offset,end_offset,
                          base_text,variant_text,source_note) VALUES(?,?,?,?,?,?,?)""",
                       [(poem_id, index, *v) for v in variants])
    db.executemany("""INSERT INTO featured_lines(poem_id,text_simp,text_trad,author_name,title)
                      VALUES(?,?,?,?,?)""",
                   [(poem_id, line, TRAD(line), author, title) for line in lines])

    names = []
    for entry in row.get("collections", []):
        if isinstance(entry, str):
            entry = {"name": entry}
        name = SIMP(entry["name"])
        key = stable_id(name)
        db.execute("""INSERT INTO collections(id,name_simp,name_trad)
                      VALUES(?,?,?) ON CONFLICT(id) DO NOTHING""", (key, name, TRAD(name)))
        db.execute("INSERT INTO poem_collections(poem_id,collection_id,note) VALUES(?,?,?)",
                   (poem_id, key, entry.get("note")))
        names.extend([name, TRAD(name)])

    # unicode61 normally treats an uninterrupted Chinese sentence as a single token.
    # Only the index uses spaces. PoemDao builds the corresponding quoted phrase.
    fields = [" ".join(s) for s in (title, title_trad, content, content_trad)]
    # An extra token prevents a phrase spanning two unrelated collection names.
    fields.append(" boundary ".join(" ".join(name) for name in dict.fromkeys(names)))
    db.execute("INSERT INTO poem_fts(rowid,title_simp,title_trad,content_simp,content_trad,"
               "collection_names) VALUES(?,?,?,?,?,?)", (poem_id, *fields))


def build(source, output, max_death_year):
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        path = Path(tmp) / "core.db"
        with closing(sqlite3.connect(path)) as db, db:
            db.execute("PRAGMA foreign_keys = ON")
            create_schema(db)
            skipped = 0
            for row in records(source):
                if eligible(row, max_death_year):
                    add_poem(db, row)
                else:
                    skipped += 1
            db.execute("INSERT INTO poem_fts(poem_fts) VALUES('integrity-check')")
            counts = {t: db.execute(f"SELECT count(*) FROM {t}").fetchone()[0] for t in
                      ("poems", "authors", "poem_collections", "poem_variants", "featured_lines", "poem_fts")}
            if not counts["poems"]:
                raise ValueError("No eligible poems, refusing to replace the asset")
        path.replace(output)
    print(output)
    print(" ".join(f"{key}={n}" for key, n in counts.items()), f"skipped={skipped}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, default=HERE / "sample")
    parser.add_argument("--output", type=Path, default=ASSET)
    parser.add_argument("--max-death-year", type=int, default=1975,
                        help="Inclusive cutoff for modern authors (default: %(default)s)")
    args = parser.parse_args()
    build(args.input, args.output, args.max_death_year)
