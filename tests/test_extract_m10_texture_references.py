"""Tests for original HTC texture reference discovery."""
import importlib.util
from pathlib import Path
import unittest

path = Path(__file__).resolve().parents[1] / "tools" / "extract_m10_texture_references.py"
spec = importlib.util.spec_from_file_location("extract_m10_texture_references", path)
module = importlib.util.module_from_spec(spec)
assert spec and spec.loader
spec.loader.exec_module(module)

class TextureReferenceTests(unittest.TestCase):
    def test_extracts_utf16_image_filename(self):
        data = b"prefix" + "calendar_btn_press.png".encode("utf-16le") + b"\x00\x00"
        self.assertEqual(module.extract_image_references(data), [(6, "calendar_btn_press.png")])

    def test_ignores_scene_control_names(self):
        data = "textlabel.calendar_day".encode("utf-16le") + b"\x00\x00"
        self.assertEqual(module.extract_image_references(data), [])

    def test_ignores_paths_and_non_image_strings(self):
        data = ("assets/icons/icon.png\x00" + "font_name\x00").encode("utf-16le")
        self.assertEqual(module.extract_image_references(data), [])

    def test_deduplicates_are_left_to_inventory_caller(self):
        data = ("same.png\x00same.png\x00").encode("utf-16le")
        self.assertEqual([name for _, name in module.extract_image_references(data)],
                         ["same.png", "same.png"])

if __name__ == "__main__":
    unittest.main()
