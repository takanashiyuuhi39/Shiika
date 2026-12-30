"""Run directly with the ETL environment. No downloads or writes to APK assets."""
import csv
import io
import json
import sqlite3
import tempfile
import unittest
from contextlib import closing, redirect_stdout
from pathlib import Path
from unittest.mock import patch

from build_core_db import build
from compliance import registered_packs
from build_full_dict import EXPECTED, REGISTRY, idioms, revised
from build_seed_dict import OUTPUT as SEED


def poem(key, **fields):
    return dict({"source_pack": "shiika-sample", "source_id": key, "author": "测试",
                 "dynasty": "唐", "title": key, "paragraphs": ["测试文本，仅供检查。"]}, **fields)


class ComplianceTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.target = self.root / "test.db"

    def compile(self, rows, **kwargs):
        source = self.root / "test.json"
        source.write_text(json.dumps(rows), "utf-8")
        with redirect_stdout(io.StringIO()):
            build(source, self.target, **kwargs)

    def reasons(self):
        with (self.root / "anomalies_report.csv").open(encoding="utf-8-sig") as stream:
            return {row["title"]: row["reason"] for row in csv.DictReader(stream)
                    if row["reason"] != "possible_duplicate"}

    def summary(self):
        return (self.root / "compliance_audit_summary.md").read_text("utf-8")

    def test_dictionary_registration_and_license_binding(self):
        packs = registered_packs(REGISTRY)
        self.assertEqual(EXPECTED.keys(), packs.keys())
        for key, pack in packs.items():
            self.assertEqual("CC BY-ND 3.0 TW" if key.startswith("moe-") else "Public Domain",
                             pack["license"])
            self.assertRegex(pack["sha256"], r"^[a-f0-9]{64}$")
            self.assertIn(pack["commit"], pack["download"])
        (self.root / "THIRD_PARTY_LICENSES.md").write_text("moe-revised", "utf-8")
        with patch("compliance.ROOT", self.root):
            self.assertEqual({}, registered_packs(REGISTRY))

    def test_dictionary_text_preserved_verbatim(self):
        # Format sentinels, not corpus data. Newlines, punctuation and spaces are significant.
        path = self.root / "fixture.json"
        fields = ("definition", "source_source", "source_content", "用法例句", "source_comment",
                  "source_reference", "典故說明", "書證")
        row = {key: f"  {key}．\n *1*風　" for key in fields}
        row.update(title="風", id="01", het_sort="1", pinyin="", bopomofo="")
        path.write_text(json.dumps([row]), "utf-8")
        word, = revised(path)
        self.assertEqual(("風", "风"), word[1:3])
        self.assertEqual([row["definition"]], json.loads(word[-1]))
        idiom, = idioms(path)
        self.assertEqual(tuple(row[key] for key in fields), idiom[4:])

    def test_seed_size_counts_and_licenses(self):
        self.assertLess(SEED.stat().st_size - 40960, 500000)
        with closing(sqlite3.connect(SEED.as_uri() + "?mode=ro", uri=True)) as db:
            meta = dict(db.execute("SELECT key,value FROM dict_meta"))
            self.assertIn("CC BY-ND 3.0 TW", meta["license"])
            self.assertIn("7468696e6b", meta["kangxi_license"])
            words, = db.execute("SELECT count(DISTINCT headword_trad) FROM moedict_entries").fetchone()
            chars, = db.execute("SELECT count(*) FROM kangxi_entries").fetchone()
            self.assertEqual((320, 130), (words, chars))
            self.assertEqual((str(words), str(chars)), (meta["entry_count"], meta["kangxi_count"]))

    def test_strip_and_audit_unknown_fragments_even_for_opt_in(self):
        row = poem("text", notes="注", translation="译", appreciation="赏析",
                   paragraphs=["测试文本（来源不明），仅供检查。"])
        for flag in (False, "true", True):
            packs = registered_packs()
            packs["shiika-sample"]["allow_public_domain_notes"] = flag
            with patch("compliance.registered_packs", return_value=packs):
                self.compile([row])
            with closing(sqlite3.connect(self.target)) as db:
                fields = db.execute("SELECT notes,translation,appreciation,content_simp FROM poems").fetchone()
            self.assertEqual("测试文本，仅供检查。", fields[3])
            self.assertEqual(("注", "译", "赏析") if flag is True else (None,) * 3, fields[:3])
            self.assertIn("| 0 | 0 | 0 |" if flag is True else "| 1 | 1 | 1 |", self.summary())
            self.assertIn("来源不明", (self.root / "anomalies_report.csv").read_text("utf-8-sig"))

    def test_malformed_annotation_cannot_leave_partial_text(self):
        self.compile([poem("a"), poem("b", paragraphs=["正文（批语（嵌套）未结束", "次行。"])])
        self.assertEqual({"b": "malformed_brackets"}, self.reasons())

    def test_no_implicit_ids_or_unregistered_packs(self):
        missing = poem("no-id", id="legacy")
        del missing["source_id"]
        self.compile([poem("ok"), missing, poem("blank", source_id=" "),
                      poem("none", source_pack=None), poem("unknown", source_pack="other"),
                      poem("second", source_id="ok")])
        self.assertEqual({"no-id": "missing_source_id", "blank": "missing_source_id",
                          "none": "missing_source_pack", "unknown": "unregistered_source_pack",
                          "second": "duplicate_source_id"}, self.reasons())
        self.assertIn("总输入 6，入库 1，拒收 5", self.summary())
        self.assertIn("| missing_source_id | 2 |", self.summary())

    def test_missing_license_binding_preserves_previous_output(self):
        self.compile([poem("valid")])
        previous = self.target.read_bytes()
        (self.root / "THIRD_PARTY_LICENSES.md").write_text("shiika-sample", "utf-8")
        with patch("compliance.ROOT", self.root), self.assertRaisesRegex(ValueError, "No eligible"):
            self.compile([poem("invalid")])
        self.assertEqual(previous, self.target.read_bytes())
        self.assertIn("| unregistered_source_pack | 1 |", self.summary())
        self.assertEqual({"invalid": "unregistered_source_pack"}, self.reasons())

    def test_inconsistent_author_dates_and_duplicate_ids_are_rejected(self):
        self.compile([poem("a", dynasty="近代", death_year=1936),
                      poem("b", dynasty="近代", death_year=1940),
                      poem("c", dynasty="近代", year=1949, death_year=1936),
                      poem("d", source_pack="chinese-poetry", source_id="sample:301")])
        self.assertEqual({"b": "conflicting_death_year", "c": "posthumous_work_year",
                          "d": "reserved_source_id"}, self.reasons())
        self.assertIn("总输入 4，入库 1，拒收 3", self.summary())

    def test_inclusive_limits_for_both_modern_flags(self):
        def modern(key, **values):
            return poem(key, **{"dynasty": "近代", "death_year": 1955, "year": 1949, **values})
        rows = [modern("limit"), modern("late", death_year=1956), modern("no-death", death_year=None),
                modern("no-year", year=None), modern("late-year", year=1950),
                modern("hint", year_hint="1950年"), modern("bad-year", year="未知"),
                poem("form", form_category="MODERN"), poem("epoch", dynasty="modern_pre_1949")]
        for options in ({}, {"max_death_year": 1975}):
            self.compile(rows, **options)
            self.assertEqual({"late": "death_year_exceeded", "no-death": "missing_death_year",
                              "late-year": "post_1949", "hint": "post_1949", "bad-year": "invalid_work_year",
                              "no-year": "unknown_work_year", "form": "missing_death_year",
                              "epoch": "missing_death_year"}, self.reasons())
            self.assertIn("总输入 9，入库 1，拒收 8。近代诗 1 首", self.summary())
            self.assertIn("| limit | 测试 | 1955 | shiika-sample | limit |", self.summary())
        self.compile([poem("ancient"), modern("limit")], max_death_year=1954)
        self.assertEqual({"limit": "death_year_exceeded"}, self.reasons())


if __name__ == "__main__":
    unittest.main(verbosity=2)
