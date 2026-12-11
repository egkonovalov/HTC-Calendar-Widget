"""Regression tests for the HTC-compatible FastLZ decoder."""
import importlib.util
from pathlib import Path
import unittest

path = Path(__file__).resolve().parents[1] / "tools" / "decode_fastlz.py"
spec = importlib.util.spec_from_file_location("decode_fastlz", path)
module = importlib.util.module_from_spec(spec)
assert spec and spec.loader
spec.loader.exec_module(module)

class FastLZTests(unittest.TestCase):
    def test_level1_literals(self):
        self.assertEqual(module.decompress(bytes([0x02]) + b"ABC", 3), b"ABC")

    def test_level2_literals(self):
        self.assertEqual(module.decompress(bytes([0x22]) + b"ABC", 3), b"ABC")

    def test_level1_overlapping_match(self):
        self.assertEqual(module.decompress(bytes([0x00]) + b"A" + bytes([0x20, 0x00]), 4), b"AAAA")

    def test_level2_overlapping_match(self):
        self.assertEqual(module.decompress(bytes([0x20]) + b"A" + bytes([0x20, 0x00]), 4), b"AAAA")

    def test_level2_extended_match_length(self):
        stream = bytes([0x22]) + b"ABC" + bytes([0xe0, 0x00, 0x00])
        self.assertEqual(module.decompress(stream, 12), b"ABC" + b"C" * 9)

    def test_rejects_bad_level(self):
        with self.assertRaises(module.FastLZError):
            module.decompress(bytes([0x40]), 10)

    def test_rejects_truncated_literal(self):
        with self.assertRaises(module.FastLZError):
            module.decompress(bytes([0x03]) + b"A", 4)

    def test_rejects_invalid_back_reference(self):
        with self.assertRaises(module.FastLZError):
            module.decompress(bytes([0x20, 0x20, 0x00]), 3)

    def test_output_limit(self):
        with self.assertRaises(module.FastLZError):
            module.decompress(bytes([0x02]) + b"ABC", 2)

if __name__ == "__main__":
    unittest.main()
