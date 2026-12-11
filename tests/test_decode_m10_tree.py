import struct
import tempfile
import unittest
from pathlib import Path

from tools.decode_m10_tree import M10Error, decode_file, parse_records

def record(tag, payload=b"", flags=1):
    size_flags = (len(payload) << 4) | flags
    padded = payload + b"\0" * ((-len(payload)) & 3)
    return struct.pack("<II", size_flags, tag) + padded

def m10(payload, root_tag=0x12345678, root_flags=1, version=2):
    return b"!01m" + struct.pack("<II", version, (len(payload) << 4) | root_flags) + struct.pack("<I", root_tag) + payload

class M10TreeTests(unittest.TestCase):
    def test_nested_record_tree(self):
        child = record(0xAABBCCDD, b"abcd", 2)
        parent = record(0x11223344, child, 1)
        result = decode_file(self.write_temp(m10(parent)))
        top = result["root"]["children"]
        self.assertEqual(len(top), 1)
        self.assertEqual(top[0]["tag"], 0x11223344)
        self.assertEqual(top[0]["children"][0]["tag"], 0xAABBCCDD)
        self.assertEqual(top[0]["children"][0]["payload_hex"], "61626364")

    def test_empty_payload_node(self):
        result = decode_file(self.write_temp(m10(record(7))))
        self.assertEqual(result["root"]["children"][0]["size"], 0)

    def test_bad_magic_rejected(self):
        with self.assertRaises(M10Error):
            decode_file(self.write_temp(b"NOPE" + b"\0" * 20))

    def test_bad_root_boundary_rejected(self):
        with self.assertRaises(M10Error):
            decode_file(self.write_temp(b"!01m" + struct.pack("<III", 2, 0x101, 0x1234)))

    def test_original_scenes_all_have_valid_tree(self):
        scene_dir = Path("app/src/main/assets/original-scenes")
        if not scene_dir.exists():
            self.skipTest("original APK scenes are extracted by the CI workflow")
        scenes = sorted(scene_dir.rglob("*.m10"))
        self.assertEqual(len(scenes), 7)
        for scene in scenes:
            with self.subTest(scene=scene.name):
                decoded = decode_file(scene)
                self.assertEqual(decoded["version"], 2)
                self.assertEqual(decoded["root"]["payload_offset"] + decoded["root"]["size"],
                                 decoded["file_size"])
                self.assertEqual(len(decoded["root"]["children"]), 7)

    @staticmethod
    def write_temp(data):
        temp = tempfile.NamedTemporaryFile(delete=False, suffix=".m10")
        temp.write(data)
        temp.close()
        return Path(temp.name)

if __name__ == "__main__":
    unittest.main()
