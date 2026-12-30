import struct
import unittest
import uuid
import tempfile
from pathlib import Path

from tools.decode_m10_v14_properties import (
    PROPERTY_ID_NAMES, NATIVE_TYPE_NAMES, decode_property_bag, decode_marked_vector, decode_markers, decode_vector_track, decode_scalar_track, decode_rotation_track, decode_quad_vertices, decode_layer_wrapper_value, inspect_scene, STRING_MARKER, VERTEX_QUAD_MARKER,
    property_id, decode_diffuse_color, decode_anti_aliased, decode_marked_string, decode_mask_vector_list,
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

    def test_scene_container_guids_from_native_registry(self):
        self.assertEqual(
            NATIVE_TYPE_NAMES["dfe642e7-c66f-4170-bd36-cb5153e60a5f"],
            "FxSceneContainer",
        )
        self.assertEqual(
            NATIVE_TYPE_NAMES["6e1188c0-8340-47d3-b6b9-2d4c059d1256"],
            "FxCellSceneContainer",
        )

    def test_v14_inspect_scene_keeps_unbagged_named_node(self):
        def record(tag, flags, payload):
            packed = (len(payload) << 4) | flags
            padding = b"\x00" * ((-len(payload)) & 3)
            return struct.pack("<II", tag, packed) + payload + padding

        marker = struct.pack("<I", STRING_MARKER) + "unbagged.image".encode("utf-16le")
        name_value = record(property_id("Name"), 2, marker)
        key_marker = record(0x22C58B2A, 2, b"")
        wrapper = record(0x3F800000, 1, key_marker + name_value)
        parent = record(0x12345678, 1, wrapper)
        data = bytearray(b"!01m" + struct.pack("<III", 14, 1, 0) + parent + b"\x00" * 4)
        struct.pack_into("<I", data, 12, len(data) * 16 - 319)

        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "unbagged.m10"
            path.write_bytes(data)
            result = inspect_scene(path)

        self.assertEqual(result["control_count"], 1)
        self.assertEqual(result["controls"][0]["native_class"], "unmapped")
        self.assertEqual(result["controls"][0]["control_name"], "unbagged.image")
        self.assertEqual(
            result["controls"][0]["scene_properties"]["Name"]["decoded"],
            "unbagged.image",
        )

    def test_v14_quad_vertices_layout(self):
        # Literal marker recovered from clock_weather_half.m10, not the constant under test.
        self.assertEqual(VERTEX_QUAD_MARKER, 0x44B4DE9A)
        raw = struct.pack(
            "<I11f", VERTEX_QUAD_MARKER,
            0.0, 0.0, 0.0,
            102.0, 0.0, 0.0,
            102.0, 68.0, 0.0,
            0.0, 68.0,
        )
        self.assertEqual(
            decode_quad_vertices(raw),
            [[0.0, 0.0, 0.0], [102.0, 0.0, 0.0],
             [102.0, 68.0, 0.0], [0.0, 68.0, 0.0]],
        )
        self.assertIsNone(decode_quad_vertices(raw[:-4]))
        self.assertIsNone(decode_quad_vertices(struct.pack("<I", 0) + raw[4:]))

    def test_layer_values_are_stored_in_property_wrapper_tag(self):
        self.assertEqual(decode_layer_wrapper_value("Layer", 0x41200000), 10.0)
        self.assertEqual(decode_layer_wrapper_value("Layer", 0xBF800000), -1.0)
        self.assertEqual(decode_layer_wrapper_value("LayerParent", 7), 7)
        self.assertEqual(decode_layer_wrapper_value("LayerParent", 0xFFFFFFFF), -1)

    def test_native_sprite_property_hashes(self):
        self.assertEqual(PROPERTY_ID_NAMES[property_id("DiffuseColor")], "DiffuseColor")
        self.assertEqual(PROPERTY_ID_NAMES[property_id("AntiAliased")], "AntiAliased")
        self.assertEqual(PROPERTY_ID_NAMES[property_id("BlendMode")], "BlendMode")

    def test_diffuse_color_uses_rgb_payload_and_alpha_wrapper(self):
        raw = struct.pack("<I3f", STRING_MARKER, 1.0, 0.5, 0.25)
        self.assertEqual(
            decode_diffuse_color(raw, 0x80),
            [1.0, 0.5, 0.25, 128 / 255.0],
        )
        self.assertIsNone(decode_diffuse_color(raw[:-4], 0x80))
        self.assertIsNone(decode_diffuse_color(raw, 0x100))

    def test_simple_mask_vector_lists_use_wrapper_word_as_final_float(self):
        vectors = [1.0, 2.0, 3.0, 4.0, 5.0, 6.0]
        payload = struct.pack("<6f", *vectors)
        wrapper_word = struct.unpack("<I", payload[-4:])[0]
        raw = (
            struct.pack("<I", STRING_MARKER)
            + struct.pack("<II", (len(payload) << 4) | 2, 0x7C989E34)
            + payload[:-4]
        )
        expected = [[1.0, 2.0, 3.0], [4.0, 5.0, 6.0]]
        self.assertEqual(decode_mask_vector_list("MaskNormals", raw, wrapper_word), expected)
        self.assertEqual(decode_mask_vector_list("MaskPlanes", raw, wrapper_word), expected)
        # One MaskVertices wrapper decodes to one inner keyframe list. Repeated
        # wrappers are aggregated separately by inspect_scene().
        self.assertEqual(decode_mask_vector_list("MaskVertices", raw, wrapper_word), expected)

    def test_mask_vector_list_rejects_bad_nested_record(self):
        payload = struct.pack("<3f", 1.0, 2.0, 3.0)
        wrapper_word = 0
        raw = (
            struct.pack("<I", STRING_MARKER)
            + struct.pack("<II", (12 << 4) | 2, 0x12345678)
            + payload[:-4]
        )
        self.assertIsNone(decode_mask_vector_list("MaskVertices", raw, wrapper_word))
        self.assertIsNone(decode_mask_vector_list("Position", raw, wrapper_word))

    def test_anti_aliased_boolean_comes_from_wrapper_word(self):
        self.assertTrue(decode_anti_aliased(0x3F800000))
        self.assertFalse(decode_anti_aliased(0))

    def test_known_property_hashes(self):
        self.assertEqual(PROPERTY_ID_NAMES[property_id("Position")], "Position")
        self.assertEqual(PROPERTY_ID_NAMES[property_id("Scale")], "Scale")
        self.assertEqual(PROPERTY_ID_NAMES[property_id("Rotation")], "Rotation")

    def test_marked_font_id_string(self):
        raw = struct.pack("<I", STRING_MARKER) + "Roboto20".encode("utf-16le")
        self.assertEqual(decode_marked_string(raw), "Roboto20")
        self.assertIsNone(decode_marked_string(raw[:-1]))
        self.assertIsNone(decode_marked_string(b"\\x00\\x00\\x00\\x00"))

    def test_marked_vector(self):
        raw = struct.pack("<I2f", STRING_MARKER, -50.0, -50.0)
        self.assertEqual(decode_marked_vector(raw, 2), [-50.0, -50.0])

    def test_timeline_markers(self):
        name = "tilt_P".encode("utf-16le")
        raw = struct.pack("<IIIII", STRING_MARKER, 1, 0, 30, len("tilt_P")) + name
        self.assertEqual(decode_markers(raw), [{"frame": 0, "type": 30, "name": "tilt_P"}])

    def test_truncated_final_timeline_marker_is_preserved(self):
        first = struct.pack("<III", 0, 30, 6) + "tilt_P".encode("utf-16le")
        final = struct.pack("<III", 32, 30, 6) + "tilt".encode("utf-16le")
        raw = struct.pack("<II", STRING_MARKER, 2) + first + final
        self.assertEqual(decode_markers(raw), [
            {"frame": 0, "type": 30, "name": "tilt_P"},
            {"frame": 32, "type": 30, "name": "tilt",
             "declared_chars": 6, "truncated": True},
        ])

    def test_vector_track_header_samples_and_terminal(self):
        header = bytes.fromhex(
            "e9a3153e42000000e7308d7ce7299450"
            "420000001e23a82d0000000042000000"
            "c0618c7c02000080820100003a671963"
        )
        sample = struct.pack("<IIfff", 0, 10, 1.0, 1.07, 1.0)
        terminal = struct.pack("<IIff", 10, 50, 1.0, 1.0)
        result = decode_vector_track(header + sample + terminal)
        self.assertIsNotNone(result)
        self.assertEqual(result["samples"][0]["frame"], 0)
        self.assertAlmostEqual(result["samples"][0]["value_xyz"][1], 1.07, delta=1e-6)
        self.assertEqual(result["terminal"]["frame"], 10)
        self.assertEqual(result["terminal"]["terminal_word"], 50)

    def test_rejects_inconsistent_header_record_count(self):
        header = bytearray.fromhex(
            "e9a3153e42000000e7308d7ce7299450"
            "420000001e23a82d0000000042000000"
            "c0618c7c02000080820100003a671963"
        )
        struct.pack_into("<I", header, 36, 0x80000003)
        sample = struct.pack("<IIfff", 0, 10, 1.0, 1.0, 1.0)
        terminal = struct.pack("<IIff", 10, 0, 1.0, 1.0)
        self.assertIsNone(decode_vector_track(bytes(header) + sample + terminal))

    def test_vector_frame_delta_matches_next_keyframe(self):
        header = bytearray.fromhex(
            "e9a3153e42000000e7308d7ce7299450"
            "420000001e23a82d0000000042000000"
            "c0618c7c02000080820100003a671963"
        )
        struct.pack_into("<I", header, 36, 0x80000003)
        first = struct.pack("<IIfff", 0, 123, 10.0, 20.0, 0.0)
        second = struct.pack("<IIfff", 123, 1, 11.0, 20.0, 0.0)
        terminal = struct.pack("<IIff", 124, 77, 12.0, 20.0)
        result = decode_vector_track(header + first + second + terminal)
        self.assertIsNotNone(result)
        self.assertEqual(result["samples"][0]["frame_delta_to_next"], 123)
        self.assertEqual(result["samples"][1]["frame"] -
                         result["samples"][0]["frame"], 123)
        self.assertEqual(result["terminal"]["terminal_word"], 77)

    def test_rotation_quaternion_track_and_terminal_metadata(self):
        header = bytes.fromhex(
            "e9a3153e42000000e7308d7ce7299450"
            "420000001e23a82d0000000042000000"
            "c0618c7c02000080820100003a671963"
        )
        sample = struct.pack("<IIffff", 0, 1, 0.0, 0.0, 0.0, 1.0)
        terminal = struct.pack("<IIfff", 1, 35, -1.0, 0.0, 0.0)
        result = decode_rotation_track(header + sample + terminal)
        self.assertIsNotNone(result)
        self.assertEqual(result["samples"][0]["frame"], 0)
        self.assertEqual(result["samples"][0]["frame_delta_to_next"], 1)
        self.assertEqual(result["samples"][0]["quaternion_xyzw"], [0.0, 0.0, 0.0, 1.0])
        self.assertEqual(result["terminal"]["frame"], 1)
        self.assertEqual(result["terminal"]["terminal_word"], 35)
        self.assertEqual(result["terminal"]["value_xyz"], [-1.0, 0.0, 0.0])

    def test_scalar_opacity_track(self):
        header = bytearray.fromhex(
            "e9a3153e42000000e7308d7ce7299450"
            "420000001e23a82d0000000042000000"
            "c0618c7c02000080820100003a671963"
        )
        struct.pack_into("<I", header, 36, 0x80000003)
        samples = struct.pack("<IIf", 0, 1, 0.0) + struct.pack("<IIf", 1, 1, 0.5)
        terminal = struct.pack("<II", 2, 39)
        result = decode_scalar_track(header + samples + terminal)
        self.assertIsNotNone(result)
        self.assertEqual(result["samples"][1]["frame"], 1)
        self.assertAlmostEqual(result["samples"][1]["value"], 0.5)
        self.assertEqual(result["terminal"]["terminal_word"], 39)

if __name__ == "__main__":
    unittest.main()
