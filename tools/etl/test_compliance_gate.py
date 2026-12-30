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
from compliance import REGISTRY, dictionary_packs, registered_packs
from build_full_poetry import normalize, qu_metadata
from extract_commentaries import SOURCES, checked_selections, reviewed_core, unique_quote
from poetry_sources import PREFACES, poetry_pack, reviewed_prefaces
from build_full_dict import EXPECTED, idioms, revised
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
        packs = dictionary_packs()
        self.assertEqual(EXPECTED.keys(), packs.keys())
        for key, pack in packs.items():
            self.assertEqual("CC BY-ND 3.0 TW" if key.startswith("moe-") else "Public Domain",
                             pack["license"])
            self.assertRegex(pack["sha256"], r"^[a-f0-9]{64}$")
            self.assertIn(pack["commit"], pack["download"])
        (self.root / "THIRD_PARTY_LICENSES.md").write_text("moe-revised", "utf-8")
        with patch("compliance.ROOT", self.root):
            self.assertEqual({}, registered_packs(REGISTRY))

    def test_poetry_locks_extraction_and_fail_closed(self):
        for key, license in [("mao-shi", "Public Domain"), ("chinese-poetry-full", "MIT")]:
            pack = poetry_pack(key)
            self.assertEqual(license, pack["license"])
            self.assertEqual(pack["download"], pack["repo_or_url"].replace("github.com", "codeload.github.com")
                             + "/zip/" + pack["commit"])
            self.assertFalse(pack["allow_public_domain_notes"])
        self.assertEqual(305, len(reviewed_prefaces()))
        changed = self.root / PREFACES.name
        rows = reviewed_prefaces()
        rows["sample:101"] = "未核验"
        changed.write_text(json.dumps(rows), "utf-8")
        with patch("poetry_sources.PREFACES", changed), self.assertRaisesRegex(ValueError, "Unreviewed"):
            reviewed_prefaces()
        with patch("compliance.ROOT", self.root), self.assertRaisesRegex(ValueError, "R7"):
            reviewed_prefaces()

    def test_commentary_locks_and_tamper_rejection(self):
        selections = reviewed_core()
        for key in SOURCES:
            pack = poetry_pack(key)
            self.assertEqual("Public Domain", pack["license"])
            self.assertTrue(pack["source_author"])
            self.assertIn(pack["commit"], pack["download"])
            self.assertRegex(pack["full_extract_sha256"], r"^[a-f0-9]{64}$")
        selections["kr4h0140"][0][2] += "篡改"
        with self.assertRaisesRegex(ValueError, "Unreviewed"):
            checked_selections(selections, "extract_sha256")

    def test_ambiguous_quote_and_wrong_author_are_rejected(self):
        self.compile([poem("one", title="同题", paragraphs=["测试文本，仅供检查。甲"]),
                      poem("two", title="同题", paragraphs=["测试文本，仅供检查。乙"])])
        with closing(sqlite3.connect(self.target)) as db:
            self.assertIsNone(unique_quote(db, "测试", "同题", "测试文本仅供检查"))
            self.assertIsNone(unique_quote(db, "异名", "同题", "测试文本仅供检查甲"))
            self.assertIsNone(unique_quote(db, "测试", "异题", "测试文本仅供检查甲"))
            self.assertIsNotNone(unique_quote(db, "测试", "同题", "测试文本仅供检查甲"))

    def test_full_import_whitelists_ancient_text_and_deduplicates_across_scripts(self):
        self.assertIsNone(qu_metadata("幺・正文误入，题名未完"))
        self.assertEqual("双调", qu_metadata("双调・新水令")["gongdiao"])
        self.assertEqual("点绛唇", qu_metadata("诈妮子调风月・仙吕/点绛唇")["qupai_name"])
        _, play = normalize(dict(author="无名氏《张协状元》", title="一枝花", paragraphs=["测试文本"]),
                            "元曲", {})
        self.assertEqual(("无名氏", "《张协状元》一枝花"), (play["author"], play["title"]))
        row = dict(title="秋夜", author="佚名", paragraphs=["風起秋江上。"],
                   notes="未核验", translation="未核验", appreciation="未核验", commentaries=["未核验"])
        identity, clean = normalize(row, "全唐诗", {})
        self.assertNotIn("未核验", str(clean))
        self.assertEqual(identity, normalize(dict(row, paragraphs=["风起秋江上！"]), "全唐诗", {})[0])
        for unsafe in ("甲（校记）", "乙〔一〕", "赏析：丙", "丁□"):
            self.assertEqual("editorial_or_damaged", normalize(dict(row, paragraphs=[unsafe]), "全唐诗", {}))
        self.compile([poem("forged", commentaries=[{"source_work": "伪造"}])])
        with closing(sqlite3.connect(self.target)) as db:
            self.assertEqual(0, db.execute("SELECT count(*) FROM poem_commentaries").fetchone()[0])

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
