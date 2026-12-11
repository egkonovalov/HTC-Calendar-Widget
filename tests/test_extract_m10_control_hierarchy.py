import struct
import unittest
from pathlib import Path

from tools.extract_m10_control_hierarchy import (
    DecodeError, decode_property_bag, inspect, format_guid
)

class M10PropertyBagTests(unittest.TestCase):
    def payload(self, guid, pairs):
        data = bytearray(guid)
        data.extend(len(pairs).to_bytes(4, "big"))
        data.append(0)
        for key, value in pairs:
            for item in (key, value):
                encoded = item.encode("utf-16le")
                data.extend(struct.pack("<H", len(item)))
                data.extend(encoded)
        return bytes(data)

    def test_decode_property_bag(self):
        guid = bytes.fromhex("79326dc7268131aeaa4662aa3819a4e9")
        payload = self.payload(guid, [
            ("Control Name", "Calendar_Item_01"),
            ("ControlTypeId", "{8717b6db-0598-42e7-89c8-83eb97e3603d}"),
        ])
        decoded = decode_property_bag(payload)
        self.assertEqual(decoded["guid"], "e9a41938-aa62-46aa-ae31-8126c76d3279")
        self.assertEqual(decoded["properties"]["Control Name"], "Calendar_Item_01")
        self.assertEqual(decoded["pair_count"], 2)
        self.assertEqual(decoded["native_class"], "FxTimeBasedListItem")

    def test_final_single_byte_utf16_truncation(self):
        guid = bytes(range(16))
        payload = self.payload(guid, [("Control Name", "x")])
        decoded = decode_property_bag(payload[:-1])
        self.assertEqual(decoded["properties"]["Control Name"], "x")

    def test_invalid_pair_count_rejected(self):
        payload = bytes(16) + (0).to_bytes(4, "big") + b"\0"
        self.assertIsNone(decode_property_bag(payload))

    def test_original_grid_scene_contains_42_date_cells(self):
        path = Path("app/src/main/assets/original-scenes/qhd/port/Calendar_4x4_ListItem.m10")
        if not path.exists():
            self.skipTest("original scenes are extracted by CI before tests")
        result = inspect(path)
        names = result["unique_control_names"]
        cells = [name for name in names if name.startswith("Calendar_Item_")]
        self.assertEqual(len(cells), 42)
        self.assertEqual(result["control_count"], 380)
        self.assertEqual(result["property_bag_count"], 380)
        self.assertIn("button.calendar_day", names)
        self.assertIn("dynamicimage.calendar_today", names)
        classes = {item["native_class"] for item in result["controls"]}
        self.assertIn("FxButton", classes)
        self.assertIn("FxDynamicImage", classes)
        self.assertIn("FxTextLabel", classes)
        self.assertIn("FxTimelineControl", classes)

    def test_all_original_scenes_have_decodable_property_bags(self):
        root = Path("app/src/main/assets/original-scenes")
        if not root.exists():
            self.skipTest("original scenes are extracted by CI before tests")
        scenes = sorted(root.rglob("*.m10"))
        self.assertEqual(len(scenes), 7)
        total = sum(inspect(path)["property_bag_count"] for path in scenes)
        self.assertEqual(total, 438)

if __name__ == "__main__":
    unittest.main()
