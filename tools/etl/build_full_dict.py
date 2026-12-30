"""Run with Python 3.11+, requirements.txt and JDK 17+ before build_seed_dict.py.

Only cache misses contact source hosts. Verify all inputs on every rebuild.
"""
import hashlib
import json
import re
import sqlite3
import subprocess
import zipfile
from contextlib import closing
from pathlib import Path
from tempfile import TemporaryDirectory

from build_seed_dict import KANGXI, SCHEMA
from compliance import registered_packs
from text_rules import HERE, ROOT, SEARCH

CACHE = ROOT / "build/dict-sources"
OUTPUT = HERE / "dist/dict_static.db"
REGISTRY = HERE / "source_packs.json"
EXPECTED = {"moe-revised": 163909, "moe-idioms": 5489, "kangxi": 46814, "shuowen": 9833}
SIMPLIFY = str.maketrans(SEARCH)
EXTRA = """
PRAGMA user_version=2;
CREATE TABLE idiom_entries(
    id TEXT PRIMARY KEY, headword_trad TEXT NOT NULL, headword_simp TEXT NOT NULL,
    pinyin TEXT, definition TEXT NOT NULL, source TEXT, source_text TEXT, examples TEXT,
    source_comment TEXT, source_reference TEXT, allusion TEXT, citations TEXT
);
CREATE INDEX idiom_trad ON idiom_entries(headword_trad);
CREATE INDEX idiom_simp ON idiom_entries(headword_simp);
CREATE TABLE shuowen_entries(
    id TEXT PRIMARY KEY, char_trad TEXT NOT NULL, char_simp TEXT NOT NULL,
    radical TEXT, explanation TEXT NOT NULL
);
CREATE INDEX shuowen_trad ON shuowen_entries(char_trad);
CREATE INDEX shuowen_simp ON shuowen_entries(char_simp);
CREATE TABLE shuowen_variants(
    id TEXT PRIMARY KEY, entry_id TEXT NOT NULL REFERENCES shuowen_entries(id),
    char_trad TEXT, char_simp TEXT, explanation TEXT NOT NULL
);
CREATE INDEX variant_parent ON shuowen_variants(entry_id);
CREATE INDEX variant_trad ON shuowen_variants(char_trad);
CREATE INDEX variant_simp ON shuowen_variants(char_simp);
"""


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def fetch(pack):
    url = pack["download"]
    repo = pack["repo_or_url"].removeprefix("https://github.com/")
    commit = pack["commit"]
    if not (url.startswith(f"https://raw.githubusercontent.com/{repo}/{commit}/")
            or url == f"https://codeload.github.com/{repo}/zip/{commit}"):
        raise ValueError(f"Unregistered source URL: {url}")
    CACHE.mkdir(parents=True, exist_ok=True)
    target = CACHE / pack["sha256"]
    if target.is_file() and digest(target) == pack["sha256"]:
        return target
    print("Downloading", pack["name"], flush=True)
    with TemporaryDirectory(dir=CACHE) as directory:
        temp = Path(directory) / "download"
        subprocess.run(["java", str(HERE / "FetchDictionary.java"), url, str(temp)], check=True)
        if digest(temp) != pack["sha256"]:
            raise ValueError(f"Source SHA-256 mismatch: {url}")
        temp.replace(target)
    return target


def revised(path):
    for row in json.loads(path.read_text("utf-8")):
        title = row["title"]
        yield (f"moedict:{row['id']}:{row['het_sort']}", title, title.translate(SIMPLIFY),
               row["pinyin"], row["bopomofo"], json.dumps([row["definition"]], ensure_ascii=False))


def idioms(path):
    for row in json.loads(path.read_text("utf-8")):
        title = row["title"]
        yield (f"idiom:{row['id']}", title, title.translate(SIMPLIFY), row["pinyin"],
               row["definition"], row["source_source"], row["source_content"], row["用法例句"],
               row["source_comment"], row["source_reference"], row["典故說明"], row["書證"])


def kangxi(path):
    with path.open(encoding="utf-8") as stream:
        for line in stream:
            title, _, text = line.rstrip("\r\n").split("\t")
            radical = re.search(r"【([^】]+?)字部】", text)[1]
            # v3f provides no stroke total. Retain verified seed counts where known.
            strokes = KANGXI[title][1] if title in KANGXI else None
            yield title, title.translate(SIMPLIFY), radical, strokes, text.replace("\ueab1", "\n").strip()


def shuowen(archive, variants):
    for name in sorted(archive.namelist()):
        if re.fullmatch(r"[^/]+/data/\d+\.json", name):
            row = json.loads(archive.read(name))
            title = row["wordhead"]
            key = f"shuowen:{row['id']}"
            for index, variant in enumerate(row["variants"]):
                # Five unencoded forms have a gloss but no transcribed headword.
                char = variant["wordhead"] or None
                variants.append((f"{key}:{index}", key, char, char and char.translate(SIMPLIFY),
                                 variant["explanation"]))
            yield key, title, title.translate(SIMPLIFY), row["radical"], row["explanation"]


def build():
    packs = registered_packs(REGISTRY)
    if packs.keys() != EXPECTED.keys():
        raise ValueError("Missing dictionary source or R7 license binding")
    sources = {key: fetch(pack) for key, pack in packs.items()}
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=OUTPUT.parent) as directory:
        temp = Path(directory) / OUTPUT.name
        with closing(sqlite3.connect(temp)) as db, db, zipfile.ZipFile(sources["shuowen"]) as archive:
            db.execute("PRAGMA foreign_keys=ON")
            db.executescript(SCHEMA + EXTRA)
            variants = []
            meta = {
                "schema_version": "2", "pack_type": "full",
                "license": ("中華民國教育部（Ministry of Education, R.O.C.）《重編國語辭典修訂本》"
                            " https://dict.revised.moe.edu.tw/ 《成語典》 https://dict.idioms.moe.edu.tw/ "
                            "CC BY-ND 3.0 TW 姓名標示－禁止改作 https://creativecommons.org/licenses/by-nd/3.0/tw/ "
                            "國家教育研究院維護，Kisaragi Hiu 轉檔。清《康熙字典》、漢許慎《說文解字》原文公版。7468696e6b 整理本轉換換行符，shuowenjiezi/shuowen 整理本選錄字頭、部首、原文及重文。"),
                "kangxi_license": (HERE / "KANGXI-LICENSE.txt").read_text("utf-8"),
                "shuowen_license": archive.read(next(n for n in archive.namelist() if n.endswith("/LICENSE"))).decode(),
                "sources": json.dumps(packs, ensure_ascii=False, sort_keys=True),
            }
            for key, table, rows, columns in [
                ("moe-revised", "moedict", revised(sources["moe-revised"]), 6),
                ("moe-idioms", "idiom", idioms(sources["moe-idioms"]), 12),
                ("kangxi", "kangxi", kangxi(sources["kangxi"]), 5),
                ("shuowen", "shuowen", shuowen(archive, variants), 5),
            ]:
                placeholders = ",".join("?" * columns)
                count = db.executemany(f"INSERT INTO {table}_entries VALUES ({placeholders})", rows).rowcount
                if count != EXPECTED[key]:
                    raise ValueError(f"Unexpected {key} count: {count}")
                meta[table + "_count"] = str(count)
                print(table, count, flush=True)
            if len(variants) != 1253:
                raise ValueError("Unexpected Shuowen variant count")
            db.executemany("INSERT INTO shuowen_variants VALUES (?, ?, ?, ?, ?)", variants)
            meta["shuowen_variant_count"] = str(len(variants))
            meta["entry_count"] = meta["moedict_count"]
            db.executemany("INSERT INTO dict_meta VALUES (?, ?)", meta.items())
            if db.execute("PRAGMA integrity_check").fetchall() != [("ok",)]:
                raise ValueError("SQLite integrity check failed")
        checksum = digest(temp)
        sidecar = temp.with_suffix(".db.sha256")
        sidecar.write_text(f"{checksum}  {OUTPUT.name}\n", "ascii", newline="\n")
        temp.replace(OUTPUT)
        sidecar.replace(OUTPUT.with_suffix(".db.sha256"))
        print(OUTPUT, OUTPUT.stat().st_size, checksum)


if __name__ == "__main__":
    build()
