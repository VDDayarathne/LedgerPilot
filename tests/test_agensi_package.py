"""Security and integrity checks for the local distribution builder."""
import contextlib
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

spec = importlib.util.spec_from_file_location("agensi_package", Path(__file__).resolve().parents[1] / "scripts/package-agensi.py")
package = importlib.util.module_from_spec(spec)
spec.loader.exec_module(package)


class PackageTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.skill = self.root / "SKILL.md"
        self.skill.write_text("---\nname: example\ndescription: Local example\n---\n", encoding="utf-8")
        self.output = self.root / "output.zip"

    def build(self, entries, secrets=()):
        with patch.object(package, "candidates", return_value=entries), patch.object(package, "private_values", return_value=secrets), patch.object(package, "OUTPUT", self.output), contextlib.redirect_stdout(io.StringIO()):
            package.build()

    def test_archive_root_and_manifest_integrity(self):
        self.build({"SKILL.md": self.skill})
        first = self.output.read_bytes()
        self.build({"SKILL.md": self.skill})
        self.assertEqual(first, self.output.read_bytes())
        with zipfile.ZipFile(self.output) as archive:
            self.assertEqual(set(archive.namelist()), {"SKILL.md", "manifest.json"})
            self.assertEqual(json.loads(archive.read("manifest.json"))[0]["path"], "SKILL.md")
            self.assertIsNone(archive.testzip())

    def test_private_configuration_rejected_before_writing(self):
        private = self.root / ".env"
        private.write_text("DB_PASSWORD=example", encoding="utf-8")
        with self.assertRaises(ValueError):
            self.build({"SKILL.md": self.skill, "assets/.env": private})
        self.assertFalse(self.output.exists())

    def test_exact_secret_rejected_even_in_allowed_text(self):
        self.skill.write_text("accidentally copied secret-value-for-test", encoding="utf-8")
        with self.assertRaises(ValueError):
            self.build({"SKILL.md": self.skill}, [b"secret-value-for-test"])
        self.assertFalse(self.output.exists())

    def test_private_key_marker_rejected(self):
        self.skill.write_text("-----BEGIN PRIVATE KEY-----", encoding="utf-8")
        with self.assertRaises(ValueError):
            self.build({"SKILL.md": self.skill})

    def test_application_inventory_excludes_live_storage_and_installed_dependencies(self):
        entries = package.candidates()
        self.assertIn("SKILL.md", entries)
        self.assertEqual(set(entries), {"SKILL.md", "scripts/invoice_review.py", "templates/invoice-review.json"})
        for name in entries:
            self.assertFalse({"uploads", "backups", "node_modules", ".venv", ".git"}.intersection(Path(name).parts), name)
            self.assertNotEqual(Path(name).name, ".env")


if __name__ == "__main__":
    unittest.main()
