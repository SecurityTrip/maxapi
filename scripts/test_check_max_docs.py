"""Offline checks for the weekly MAX documentation monitor."""
import contextlib
import io
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import check_max_docs as monitor


class CheckMaxDocsTest(unittest.TestCase):
    def test_review_and_detect_changes(self):
        with tempfile.TemporaryDirectory() as work, contextlib.redirect_stdout(io.StringIO()) as log:
            schema = Path(work) / "schema.yaml"
            baseline = Path(work) / "docs.json"
            schema.write_text("schema", encoding="utf-8")
            upstream = {monitor.SCHEMA_URL: "schema", monitor.DOCS + "page/index.md": "one two"}
            with patch.multiple(monitor, SCHEMA=schema, BASELINE=baseline, PAGES=["page"], fetch=upstream.__getitem__):
                self.assertTrue(monitor.check(refresh=True))
                original = baseline.read_bytes()
                upstream[monitor.DOCS + "page/index.md"] = "one\n two"
                self.assertTrue(monitor.check())
                upstream[monitor.DOCS + "page/index.md"] = "changed"
                self.assertFalse(monitor.check())
                self.assertIn(monitor.DOCS + "page/", log.getvalue())
                self.assertEqual(original, baseline.read_bytes())
                self.assertTrue(monitor.check(refresh=True))
                upstream[monitor.SCHEMA_URL] = "new schema"
                self.assertFalse(monitor.check())
                self.assertEqual("schema", schema.read_text(encoding="utf-8"))

    def test_do_not_accept_an_html_error_page(self):
        with patch.object(monitor, "urlopen") as request:
            request.return_value.__enter__.return_value.read.return_value = b"<html>" + b"x" * 100
            with self.assertRaises(ValueError):
                monitor.fetch(monitor.SCHEMA_URL)
