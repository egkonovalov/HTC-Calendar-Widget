import struct
import unittest
import uuid

from tools.decode_m10_v14_properties import (
    PROPERTY_ID_NAMES, decode_property_bag, decode_marked_vector, decode_markers, STRING_MARKER,
    property_id,
)

class V14PropertyBagTests(unittest.TestCase):
    def make_bag(self, pairs):
        payload = bytearray(uuid.UUID("27898d87-ec62-542a-96e5-ca8d7a4a8435").bytes_le)
        payload += struct.pack("<I", 0x04e4b2cc)
        payload += len(pairs).to_bytes(4, "big")
        for key, value in pairs:
            for text in (key, value):
                encoded = text.encode("utf-16be")
                payload += (len(text)).to_bytes(2, "big") + encoded
        return bytes(payload)

    def test_decodes_control_type_and_name(self):
        payload = self.make_bag([
            ("ControlTypeId", "{04e4b2cc-3584-4a7a-8dca-e596542aec62}"),
            ("Control Name", "button.weather.hitbox "),
        ])
        result = decode_property_bag(payload)
        self.assertIsNotNone(result)
        self.assertEqual(result["native_class"], "FxHitbox")
        self.assertEqual(result["properties"]["Control Name"], "button.weather.hitbox ")
        self.assertEqual(result["auxiliary_word"], "0x04e4b2cc")
        self.assertFalse(result["truncated"])

    def test_truncated_final_string_is_preserved(self):
        payload = bytearray(self.make_bag([
            ("ControlTypeId", "{04e4b2cc-3584-4a7a-8dca-e596542aec62}"),
            ("Control Name", "button.weather.hitbox "),
        ]))
        payload = payload[:-2]
        result = decode_property_bag(bytes(payload))
        self.assertIsNotNone(result)
        self.assertTrue(result["truncated"])

    def test_known_property_hashes(self):
        self.assertEqual(PROPERTY_ID_NAMES[property_id("Position")], "Position")
        self.assertEqual(PROPERTY_ID_NAMES[property_id("Scale")], "Scale")
        self.assertEqual(PROPERTY_ID_NAMES[property_id("Rotation")], "Rotation")

    def test_marked_vector(self):
        raw = struct.pack("<I2f", STRING_MARKER, -50.0, -50.0)
        self.assertEqual(decode_marked_vector(raw, 2), [-50.0, -50.0])

    def test_timeline_markers(self):
        name = "tilt_P".encode("utf-16le")
        raw = struct.pack("<IIIII", STRING_MARKER, 1, 0, 30, len("tilt_P")) + name
        self.assertEqual(decode_markers(raw), [{"frame": 0, "type": 30, "name": "tilt_P"}])

if __name__ == "__main__":
    unittest.main()
