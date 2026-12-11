"""Tests for the pinned HTC Sense framework resource inventory."""
import io
import importlib.util
from pathlib import Path
import unittest
import zipfile

path = Path(__file__).resolve().parents[1] / "tools" / "inspect_reference_htc_resources.py"
spec = importlib.util.spec_from_file_location("inspect_reference_htc_resources", path)
module = importlib.util.module_from_spec(spec)
assert spec and spec.loader
spec.loader.exec_module(module)


class ReferenceResourceTests(unittest.TestCase):
    def test_git_blob_sha1_uses_git_blob_header(self):
        self.assertEqual(
            module.git_blob_sha1(b"hello"),
            "b6fc4c620b67d95f953a5c1c1230aaab5db5a1b0",
        )

    def test_inventory_finds_exact_basenames_and_hashes_payload(self):
        output = io.BytesIO()
        with zipfile.ZipFile(output, "w") as archive:
            archive.writestr("res/drawable-hdpi/common_header.png", b"header")
            archive.writestr("res/drawable-land-hdpi/common_panel_gradient.png", b"gradient")
            archive.writestr("assets/unrelated.png", b"other")
        found = module.inventory_archive(
            output.getvalue(),
            ("common_header.png", "common_panel_gradient.png"),
        )
        self.assertEqual(found["common_header.png"]["path"], "res/drawable-hdpi/common_header.png")
        self.assertEqual(found["common_header.png"]["bytes"], 6)
        self.assertEqual(found["common_panel_gradient.png"]["path"],
                         "res/drawable-land-hdpi/common_panel_gradient.png")

    def test_lists_related_names_without_promoting_them_to_exact_matches(self):
        output = io.BytesIO()
        with zipfile.ZipFile(output, "w") as archive:
            archive.writestr("res/drawable/calendar_month_bg.png", b"candidate")
            archive.writestr("res/drawable/common_header.png", b"exact")
            archive.writestr("res/drawable/calendar_month_bg.xml", b"not-png")
        rows = module.related_asset_entries(output.getvalue())
        self.assertEqual(rows[0][0:2], ("res/drawable/calendar_month_bg.png", 9))
        self.assertEqual(rows[0][2], module.hashlib.sha256(b"candidate").hexdigest())
        self.assertEqual(rows[0][3], b"candidate")

    def test_does_not_match_partial_or_unrelated_names(self):
        output = io.BytesIO()
        with zipfile.ZipFile(output, "w") as archive:
            archive.writestr("res/drawable/common_header_btn_rest.png", b"not-header")
        found = module.inventory_archive(output.getvalue(), ("common_header.png",))
        self.assertEqual(found, {})


if __name__ == "__main__":
    unittest.main()
