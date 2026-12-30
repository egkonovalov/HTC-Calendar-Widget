import tempfile
import unittest
from pathlib import Path

from tools.m10_v14_reader import DecodeError, inspect, parse_region


class M10V14ReaderTests(unittest.TestCase):
    def test_tag_first_nested_records_and_utf16_string(self):
        # Root container: tag 0x11111111, 8-byte payload containing a leaf.
        string_payload = (0x0E4A4722).to_bytes(4, "little") + "HTC".encode("utf-16le")
        leaf = (0x22222222).to_bytes(4, "little") + ((len(string_payload) << 4) | 2).to_bytes(4, "little") + string_payload
        padded_leaf = leaf + b"\\x00" * ((-len(leaf)) % 4)
        container = (0x11111111).to_bytes(4, "little") + ((len(padded_leaf) << 4) | 1).to_bytes(4, "little") + padded_leaf
        parsed = parse_region(container, 0, len(container))
        self.assertEqual(parsed[0]["tag"], 0x11111111)
        self.assertEqual(parsed[0]["children"][0]["text"], "HTC")

    def test_rejects_bad_nested_boundary(self):
        bad = (0x11111111).to_bytes(4, "little") + ((64 << 4) | 1).to_bytes(4, "little") + b"12345678"
        with self.assertRaises(DecodeError):
            parse_region(bad, 0, len(bad))

    def test_inspects_v14_file_and_preserves_trailer(self):
        root = (0x11111111).to_bytes(4, "little") + (1).to_bytes(4, "little")
        header = b"!01m" + (14).to_bytes(4, "little") + (1).to_bytes(4, "little") + (16 * (16 + len(root) + 4) - 319).to_bytes(4, "little")
        content = header + root + b"TAIL"
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "test.m10"
            path.write_bytes(content)
            result = inspect(path)
        self.assertEqual(result["trailer_hex"], b"TAIL".hex())
        self.assertEqual(result["record_count"], 1)
        self.assertEqual(result["max_depth"], 0)

    def test_rejects_wrong_version(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "bad.m10"
            path.write_bytes(b"!01m" + (2).to_bytes(4, "little") + (1).to_bytes(4, "little") + b"\0" * 8)
            with self.assertRaises(DecodeError):
                inspect(path)


if __name__ == "__main__":
    unittest.main()
