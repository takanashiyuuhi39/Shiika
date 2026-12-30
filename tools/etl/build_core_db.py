"""Build the curated Room v3 database, or use --input for a local JSON file or directory."""
import argparse
import csv
import hashlib
import json
import shutil
import sqlite3
import tempfile
from collections import defaultdict
from contextlib import closing
from difflib import SequenceMatcher
from pathlib import Path

from compliance import Audit, MAX_DEATH_YEAR, identifier, rejection
from extract_commentaries import SOURCES, fold, normalized_preface, reviewed_core, reviewed_full, source_kind
from poetry_sources import poetry_pack, reviewed_prefaces
from text_rules import (HERE, OVERRIDES, ROOT, SIMP, featured_lines, pair, parse_paragraph,
                        token_groups, tokens, utf16)

SCHEMA = ROOT / "core/data/schemas/me.yuuhi39.shiika.data.PoetryCoreDatabase/3.json"
ASSET = ROOT / "app/src/main/assets/databases/poetry_core.db"
OUTPUT = HERE / "output" / "poetry_core.db"
FORMS = {
    "四言诗": ("SHI", "GUTI"), "古体诗": ("SHI", "GUTI"), "乐府": ("SHI", "YUEFU"),
    "五言绝句": ("SHI", "WUJUE"), "七言绝句": ("SHI", "QIJUE"),
    "五言律诗": ("SHI", "WULV"), "七言律诗": ("SHI", "QILV"),
    "词": ("CI", "CI"), "曲": ("QU", "XIAOLING"), "散曲小令": ("QU", "XIAOLING"),
    "套数": ("QU", "TAOSHU"), "杂剧": ("QU", "ZAJU"), "赋": ("FU", "FU"),
    "现代诗": ("MODERN", "MODERN"),
}


def load(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def records(source):
    files = sorted(source.rglob("*.json")) if source.is_dir() else [source]
    for path in files:
        data = load(path)
        yield from data if isinstance(data, list) else [data]


def stable(kind, *parts):
    key = json.dumps(parts, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return kind + ":" + hashlib.blake2b(key.encode(), digest_size=12).hexdigest()


def insert(db, table, **fields):
    # Only schema column names are interpolated. Values are always bound.
    names = ",".join('"' + key.replace('"', '""') + '"' for key in fields)
    placeholders = ",".join("?" for _ in fields)
    db.execute(f"INSERT INTO {table}({names}) VALUES({placeholders})", tuple(fields.values()))


def create_schema(db):
    schema = load(SCHEMA)["database"]
    for entity in schema["entities"]:
        for item in [entity, *entity.get("indices", [])]:
            db.execute(item["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
    for sql in schema["setupQueries"]:
        db.execute(sql)
    db.execute(f"PRAGMA user_version = {schema['version']}")
    db.execute("""CREATE VIRTUAL TABLE poem_fts USING fts5(
        poem_id UNINDEXED, title_tokens, content_tokens, author_tokens, collection_tokens,
        tokenize='unicode61'
    )""")


def catalog(db):
    data = load(HERE / "raw/catalog.json")
    dynasties, tunes = {}, {}
    for order, row in enumerate(data["dynasties"]):
        name, trad = pair(row.pop("name"), "SIMP")
        insert(db, "dynasties", **row, name_simp=name, name_trad=trad, sort_order=order)
        dynasties[name] = row["id"]
    for row in data["cipai"]:
        key = row["id"]
        name, trad = pair(row["name"], "SIMP")
        insert(db, "cipai_info", id=key, canonical_name_simp=name, canonical_name_trad=trad,
               origin=row.get("origin"), notes=row.get("notes"))
        tunes[name] = key
        for alias in row.get("aliases", []):
            simp, trad = pair(alias, "SIMP")
            insert(db, "cipai_aliases", id=stable("cipai_alias", key, simp), cipai_id=key,
                   alias_simp=simp, alias_trad=trad)
            tunes[simp] = key
        for pattern in row.get("patterns", []):
            pattern_id = stable("pattern", key, pattern["source"], pattern["variant_name"])
            insert(db, "cipai_patterns", id=pattern_id, cipai_id=key, **pattern)
    return dynasties, tunes


class Corpus:
    def __init__(self, db, cutoff, report):
        self.db, self.cutoff, self.report = db, cutoff, report
        self.audit = Audit()
        self.deaths = {}
        self.registry = load(OVERRIDES / "id_registry.json")
        self.patch = load(OVERRIDES / "manual_patch.json")
        self.dynasties, self.tunes = catalog(db)
        self.authors = {}
        self.collections = {}
        self.poems = set()
        self.previous = defaultdict(list)
        self.prefaces = None

    def author(self, row, epoch, script):
        name, trad = pair(row["author"].strip(), script)
        key = self.registry["authors"].get(f"{epoch}:{name}", stable("author", epoch, name))
        if key not in self.authors:
            metadata = {k: row.get(k) for k in ("birth_year", "death_year", "dynasty_span",
                                               "courtesy_name", "local_bio", "wiki_title")}
            metadata["primary_dynasty_id"] = epoch
            metadata.update(self.patch["authors"].get(key, {}))
            aliases = metadata.pop("aliases", row.get("aliases", {}))
            insert(self.db, "authors", id=key, name_simp=name, name_trad=trad, **metadata)
            words = [name]
            for alias, kind in sorted(aliases.items()):
                simp, alt = pair(alias, "SIMP")
                insert(self.db, "author_aliases", id=stable("alias", key, simp), author_id=key,
                       alias_simp=simp, alias_trad=alt, alias_type=kind)
                words.append(simp)
            self.authors[key] = words
        return key

    def link(self, poem_id, entries, script):
        names = []
        for entry in entries:
            entry = {"name": entry} if isinstance(entry, str) else entry
            name, trad = pair(entry["name"], script)
            if name not in self.collections:
                key = stable("collection", name)
                insert(self.db, "collections", id=key, name_simp=name, name_trad=trad,
                       description=entry.get("description"), dynasty_hint=entry.get("dynasty_hint"))
                self.collections[name] = key
            insert(self.db, "poem_collections", poem_id=poem_id,
                   collection_id=self.collections[name], note=entry.get("note"))
            names.append(name)
        return names

    def add(self, raw, *, editions=None):
        source = identifier(raw.get("source_id"))
        key = self.registry["poems"].get(source, stable("poem", source))
        row = {**raw, **self.patch["poems"].get(key, {})}

        def warn(reason, detail=""):
            self.report.writerow([source, row.get("title"), row.get("author"), reason, detail,
                                  row.get("source_pack")])

        def reject(reason, detail=""):
            self.audit.reasons[reason] += 1
            warn(reason, detail)

        problem = self.audit.prepare(row)
        if problem:
            return reject(problem)
        if source in self.registry["poems"] and row["source_pack"] != "shiika-sample":
            return reject("reserved_source_id")

        dynasty = SIMP(row.get("dynasty") or "")
        epoch = self.dynasties.get(dynasty, dynasty if dynasty in self.dynasties.values() else None)
        genre = SIMP(row.get("genre") or "")
        form, subgenre = FORMS.get(genre, ("CI", "CI") if row.get("cipai") else ("SHI", "GUTI"))
        form = row.get("form_category", "MODERN" if genre == "MODERN" else form)
        modern = epoch == "modern_pre_1949" or form == "MODERN"
        problem = rejection(row, modern, self.cutoff)
        if problem:
            return reject(problem, row.get("death_year"))
        if not epoch:
            return reject("unknown_dynasty", dynasty)
        if key in self.poems:
            return reject("duplicate_source_id", key)
        script = row.get("source_script", "SIMP")
        author_key = (epoch, pair(row["author"].strip(), script)[0])
        if modern and author_key in self.deaths and self.deaths[author_key] != str(row["death_year"]):
            return reject("conflicting_death_year")
        title, title_trad = pair(row["title"].strip(), script)
        tune = None
        if form == "CI":
            name = SIMP(row.get("cipai") or title.split("·")[0])
            tune = self.tunes.get(name)
            if not tune and row["source_pack"] in ("chinese-poetry", "chinese-poetry-full") and row.get("cipai"):
                tune = self.tunes[name] = stable("cipai", name)
                insert(self.db, "cipai_info", id=tune, canonical_name_simp=name,
                       canonical_name_trad=pair(name, "SIMP")[1])
            if not tune:
                warn("unmatched_cipai", name)
        if not isinstance(row["paragraphs"], list):
            raise ValueError(f"{source}: paragraphs must be an array")
        paragraphs, spans, variants = [], [], list(row.get("variants", []))
        candidates = []
        for index, text in enumerate(row["paragraphs"]):
            clean, fillers, readings, unknown = parse_paragraph(text.strip(), index, form == "QU")
            if unknown:
                if clean is None:
                    return reject("malformed_brackets", text)
                warn("unknown_brackets", " ".join(unknown))
            else:
                candidates.append(clean)
            paragraphs.append(clean.strip())
            spans.extend(fillers)
            variants.extend(readings)
        if not any(paragraphs):
            return reject("missing_text")
        content, trad = pair("\n".join(paragraphs), script)
        if row["source_pack"] == "chinese-poetry-full" and len(content) != len(trad):
            return reject("utf16_width_changed")
        if row["source_pack"] == "chinese-poetry-full" and (max(content) > "\uffff" or max(trad) > "\uffff"):
            # Keep the source glyph when OpenCC would move a UTF-16 anchor by a
            # code unit (e.g. a BMP traditional character with a non-BMP mapping).
            original, converted = (trad, content) if script == "TRAD" else (content, trad)
            aligned = "".join(a if (ord(a) > 0xffff) != (ord(b) > 0xffff) else b
                              for a, b in zip(original, converted))
            if script == "TRAD":
                content = aligned
            else:
                trad = aligned
        simple_lines = content.split("\n")
        if any(utf16(a) != utf16(b) for a, b in zip(simple_lines, trad.split("\n"))):
            if row["source_pack"] == "chinese-poetry-full":
                return reject("utf16_width_changed")
            raise ValueError(f"{source}: conversion changed UTF-16 offsets")
        # Compare only admitted, parsed text, in exactly the script stored by Room.
        if editions is not None:
            target = editions.consider(key, author_key[1], title, tune, content, row["collections"][0])
            if target:
                self.audit.totals[row["source_pack"]]["merged_variant"] += 1
                warn("merged_variant", f"{row['collections'][0]} -> {target}")
                return target
        self.deaths.setdefault(author_key, str(row.get("death_year")))
        author_id = self.author(row, epoch, script)
        # The full importer indexes normalized bodies instead of quadratic author scans.
        if row["source_pack"] != "chinese-poetry-full":
            normalized = tokens(content).replace(" ", "")
            for old_id, other in self.previous[author_id]:
                similarity = SequenceMatcher(None, normalized, other, autojunk=False)
                if (similarity.real_quick_ratio() >= 0.9 and similarity.quick_ratio() >= 0.9
                        and similarity.ratio() >= 0.9):
                    warn("possible_duplicate", old_id)
            self.previous[author_id].append((key, normalized))

        preface = pair(row["preface"], script) if row.get("preface") else (None, None)
        lines = []
        for line in featured_lines(candidates):
            simp, alt = pair(line, script)
            if simp in content and alt in trad:
                lines.append((simp, alt))
                if row["source_pack"] == "chinese-poetry-full":
                    break
        insert(self.db, "poems", id=key, title_simp=title, title_trad=title_trad,
               author_id=author_id, dynasty_id=epoch, form_category=form,
               subgenre=row.get("subgenre", subgenre), cipai_id=tune, gongdiao=row.get("gongdiao"),
               qupai_name=row.get("qupai_name"), year_hint=row.get("year_hint", row.get("year")),
               preface_simp=preface[0], preface_trad=preface[1], attribution_note=row.get("attribution_note"),
               source_script=script, chenzi_spans_json=json.dumps(spans) if spans else None,
               content_simp=content, content_trad=trad, notes=row.get("notes"),
               translation=row.get("translation"), appreciation=row.get("appreciation"),
               is_featured=bool(lines))
        self.poems.add(key)
        self.audit.accept(row, key, modern)
        if self.prefaces is None:
            self.prefaces = reviewed_prefaces()
        if source in self.prefaces and row["source_pack"] in ("shiika-sample", "chinese-poetry"):
            first, stop, rest = self.prefaces[source].partition("。")
            for order, (kind, text) in enumerate((("TITLE_NOTE", first + stop), ("COMMENTARY", rest))):
                if text:
                    insert(self.db, "poem_commentaries", id=stable("commentary", key, "mao-shi", kind),
                           poem_id=key, kind=kind, source_work="毛诗序", content_simp=SIMP(text),
                           content_trad=text, sort_order=order)
        for variant in variants:
            if variant["granularity"] == "INLINE":
                paragraph = simple_lines[variant["paragraph_index"]].encode("utf-16-le")
                selection = paragraph[variant["start_offset"] * 2:variant["end_offset"] * 2]
                if selection.decode("utf-16-le") != variant["base_text"]:
                    raise ValueError(f"{source}: invalid variant {variant}")
            insert(self.db, "poem_variants", id=stable("variant", key, variant), poem_id=key, **variant)
        words = self.authors[author_id]
        for simp, alt in lines:
            insert(self.db, "featured_lines", id=stable("line", key, simp), poem_id=key,
                   text_simp=simp, text_trad=alt, author_name=words[0], title=title)
        names = self.link(key, row.get("collections", []), script)
        insert(self.db, "poem_fts", poem_id=key, title_tokens=tokens(title),
               content_tokens=tokens(content), author_tokens=token_groups(words),
               collection_tokens=token_groups(names))

    def commentaries(self, full):
        selections = reviewed_full(self.db) if full else reviewed_core()
        for order, source in enumerate(SOURCES, 1):
            pack = poetry_pack(source)
            kind = source_kind(source)
            for key, volume, text in selections[source]:
                if key not in self.poems:
                    continue
                simp, trad = pair(text, "TRAD")
                # Retain the reviewed, punctuated wording of the existing preface
                # when the historical edition confirms it, without doubling it.
                if kind == "TITLE_NOTE":
                    preface, alt = self.db.execute(
                        "SELECT preface_simp,preface_trad FROM poems WHERE id=?", (key,)).fetchone()
                    normalized = normalized_preface(text)
                    if preface and fold(preface) == fold(alt) == normalized:
                        simp, trad = preface, alt
                insert(self.db, "poem_commentaries", id=stable("commentary", key, source, volume, kind),
                       poem_id=key, kind=kind, source_work=pack["name"], source_author=pack["source_author"],
                       content_simp=simp, content_trad=trad, sort_order=order * 1000 + volume)

    def redirects(self):
        for item in self.registry["redirects"]:
            ids = {"POEM": self.poems, "AUTHOR": self.authors}[item["entity_type"]]
            if item["old_id"] in ids:
                raise ValueError(f"Cannot redirect a live ID: {item}")
            if item["new_id"] in ids:
                insert(self.db, "entity_redirects", **item)


def build(source, output, max_death_year=MAX_DEATH_YEAR, *, extend=None):
    output.parent.mkdir(parents=True, exist_ok=True)
    report = output.with_name("anomalies_report.csv")
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        path = Path(tmp) / "core.db"
        with report.open("w", encoding="utf-8-sig", newline="") as out, closing(sqlite3.connect(path)) as db, db:
            writer = csv.writer(out)
            writer.writerow(["source_id", "title", "author", "reason", "detail", "source_pack"])
            db.execute("PRAGMA foreign_keys = ON")
            if extend:
                db.execute("PRAGMA cache_size = -131072")
            create_schema(db)
            corpus = Corpus(db, max_death_year, writer)
            inputs = records(source) if isinstance(source, Path) else source
            rows = sorted(inputs, key=lambda r: (
                r.get("source_pack") != "shiika-sample", identifier(r.get("source_id")),
                json.dumps(r, sort_keys=True, ensure_ascii=False)))
            for row in rows:
                corpus.add(row)
            if extend:
                if len(corpus.poems) != len(rows):
                    raise ValueError("Incomplete core")
                extend(corpus)
            if corpus.poems:
                corpus.commentaries(bool(extend))
            corpus.audit.write(output.with_name("compliance_audit_summary.md"), max_death_year)
            corpus.redirects()
            db.execute("INSERT INTO poem_fts(poem_fts) VALUES('optimize')")
            db.execute("INSERT INTO poem_fts(poem_fts) VALUES('integrity-check')")
            if not corpus.poems:
                raise ValueError(f"No eligible poems. Existing asset preserved. See {report}")
            counts = {t: db.execute(f"SELECT count(*) FROM {t}").fetchone()[0] for t in
                      ("poems", "authors", "poem_collections", "poem_variants", "poem_commentaries",
                       "featured_lines", "poem_fts")}
        with closing(sqlite3.connect(path)) as db:
            db.execute("VACUUM")
        path.replace(output)
    print(" ".join(f"{k}={v}" for k, v in counts.items()), f"skipped={sum(corpus.audit.reasons.values())}")
    print(output, report, sep="\n")
    return report


def publish():
    ASSET.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=ASSET.parent) as tmp:
        staged = Path(tmp) / ASSET.name
        shutil.copyfile(OUTPUT, staged)
        staged.replace(ASSET)
    print(ASSET)


def main(curated_rows):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, help="Override curated sources, e.g. tools/etl/sample")
    parser.add_argument("--output", type=Path, help="Custom database path (does not publish to APK assets)")
    parser.add_argument("--max-death-year", type=int, default=MAX_DEATH_YEAR, help="Inclusive cutoff, capped at %(default)s")
    args = parser.parse_args()
    output = args.output or OUTPUT
    source = args.input or list(curated_rows())
    build(source, output, args.max_death_year)
    if not args.output:
        if not args.input:
            with closing(sqlite3.connect(output)) as db:
                count = db.execute("SELECT count(*) FROM poems").fetchone()[0]
            if count != len(source) or not 1000 <= count <= 3000 or output.stat().st_size > 8_000_000:
                raise ValueError("Curated package incomplete or outside APK budget. Existing asset preserved.")
        publish()


if __name__ == "__main__":
    from import_curated_corpus import curated_rows

    main(curated_rows)
