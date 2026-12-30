import struct
import unittest

from tools.analyze_m10_animated_properties import decode_animated_property

def record(tag, payload):
    word = (len(payload) << 4) | 2
    data = struct.pack("<II", word, tag) + payload
    return data + b"\x00" * ((-len(data)) % 4)

class AnimatedPropertyTests(unittest.TestCase):
    def test_decodes_vector3_keyframes(self):
        payload = (
            struct.pack("<ii3f", 0, 10, 10.0, 20.0, 0.0) +
            struct.pack("<ii3f", 10, 490, 10.0, 20.0, 60.0)
        )
        raw = b"".join([
            record(0x7c8d30e7, b"TYPE"),
            record(0x2da8231e, struct.pack("<I", 0)),
            record(0x7c8c61c0, struct.pack("<I", 0x80000002)),
            record(0x6319673a, payload),
        ])
        decoded = decode_animated_property("Position", raw.hex())
        self.assertEqual(decoded["keyframe_count"], 2)
        self.assertEqual(decoded["record_stride"], 20)
        self.assertEqual(decoded["keyframes"][0]["frame"], 0)
        self.assertEqual(decoded["keyframes"][1]["span_frames"], 490)
        self.assertEqual(decoded["keyframes"][1]["value"], [10.0, 20.0, 60.0])

    def test_accepts_non_500_timeline_duration(self):
        payload = (
            struct.pack("<ii3f", 0, 10, 1.0, 2.0, 3.0) +
            struct.pack("<ii3f", 10, 609, 4.0, 5.0, 6.0)
        )
        raw = b"".join([
            record(0x7c8d30e7, b"TYPE"),
            record(0x2da8231e, struct.pack("<I", 0)),
            record(0x7c8c61c0, struct.pack("<I", 0x80000002)),
            record(0x6319673a, payload),
        ])
        decoded = decode_animated_property("Position", raw.hex(), 619)
        self.assertEqual(decoded["terminal_frame"], 619)
        with self.assertRaises(ValueError):
            decode_animated_property("Position", raw.hex(), 500)

    def test_rejects_component_mismatch(self):
        payload = struct.pack("<ii4f", 0, 1, 0.0, 0.0, 0.0, 1.0)
        raw = b"".join([
            record(0x7c8d30e7, b"TYPE"),
            record(0x2da8231e, struct.pack("<I", 0)),
            record(0x7c8c61c0, struct.pack("<I", 0x80000001)),
            record(0x6319673a, payload),
        ])
        with self.assertRaises(ValueError):
            decode_animated_property("Position", raw.hex())

if __name__ == "__main__":
    unittest.main()
