import struct
import unittest
from pathlib import Path

from tools.decode_m10_transform_properties import inspect_scene, property_id, decode_value, decode_markers, decode_mask_vector_list

class M10TransformDecodeTests(unittest.TestCase):
    def test_djb2_property_ids(self):
        self.assertEqual(property_id("Name"), 0x7c898026)
        self.assertEqual(property_id("Position"), 0x44b4de9a)
        self.assertEqual(property_id("Rotation"), 0x1efcecf5)
        self.assertEqual(property_id("Visible"), 0x5d19f533)
        self.assertEqual(property_id("String"), 0x51ee9bdc)
        self.assertEqual(property_id("StringID"), 0x08050c89)
        self.assertEqual(property_id("Color"), 0x0cfa2224)
        self.assertEqual(decode_value("String", b""), "")
        keyframe_bytes = bytes.fromhex("010203040506")
        self.assertEqual(decode_value("Keyframes", keyframe_bytes),
                         {"raw_hex": "010203040506", "size": 6})
        self.assertEqual(decode_value("StringID", struct.pack("<i", 24)), 24)
        self.assertEqual(decode_value("Color", struct.pack("<4f", 0.5, 0.5, 0.5, 1.0)),
                         [0.5, 0.5, 0.5, 1.0])
        self.assertEqual(decode_value("Dimensions", struct.pack("<II", 20, 20)), [20, 20])
        self.assertEqual(decode_value("Dimensions", struct.pack("<II", 69, 102)), [69, 102])
        vertices = struct.pack("<20f", *range(20))
        decoded_vertices = decode_value("Vertices", vertices)
        self.assertEqual(len(decoded_vertices), 4)
        self.assertEqual(decoded_vertices[0], [0.0, 1.0, 2.0, 3.0, 4.0])
        self.assertEqual(decoded_vertices[3], [15.0, 16.0, 17.0, 18.0, 19.0])

    def test_mask_vector_lists_decode_and_preserve_raw_payload(self):
        vectors = [(1.0, 2.0, 3.0), (-4.0, 5.5, 6.25)]
        payload = struct.pack("<6f", *(value for vector in vectors for value in vector))
        record_word = (len(payload) << 4) | 2
        raw = bytes.fromhex("22474a0e") + struct.pack("<II", record_word, 0x7c989e34) + payload
        # MaskVertices is a nested List<List<Vector3>> indexed by keyframe,
        # so it must not be decoded as a flat Vector3 list.
        self.assertIsNone(decode_mask_vector_list("MaskVertices", raw))
        self.assertEqual(decode_value("MaskVertices", raw)["raw_hex"], raw.hex())

        # Normals and planes use the simple List<Vector3> property type.
        self.assertEqual(decode_value("MaskNormals", raw)["vector_count"], 2)
        self.assertEqual(decode_value("MaskPlanes", raw)["vector_count"], 2)

        # The actual clock scene's geometry records advertise four more bytes
        # than are present in the exported wrapper payload. Keep them raw.
        for name, payload_size, actual_size in (
                ("MaskVertices", 252, 248),
                ("MaskNormals", 24, 20),
                ("MaskPlanes", 24, 20)):
            truncated_raw = (bytes.fromhex("22474a0e")
                             + struct.pack("<II", (payload_size << 4) | 2, 0x7c989e34)
                             + bytes(actual_size))
            self.assertIsNone(decode_mask_vector_list(name, truncated_raw))

        # Wrong wrapper/tag, truncated payload, or non-finite components stay raw.
        bad_tag = bytes.fromhex("22474a0e") + struct.pack("<II", record_word, 0x12345678) + payload
        self.assertIsNone(decode_mask_vector_list("MaskVertices", bad_tag))
        truncated = raw[:-1]
        self.assertIsNone(decode_mask_vector_list("MaskVertices", truncated))
        nan_payload = struct.pack("<3f", float("nan"), 0.0, 0.0)
        nan_raw = bytes.fromhex("22474a0e") + struct.pack("<II", (len(nan_payload) << 4) | 2,
                                                           0x7c989e34) + nan_payload
        self.assertIsNone(decode_mask_vector_list("MaskVertices", nan_raw))

    def test_dense_and_sparse_m10_v2_animation_tracks(self):
        def header(count,sparse=False):
            data=bytearray(44)
            data[0:4]=bytes.fromhex("42000000")
            data[4:8]=bytes.fromhex("e7308d7c")
            data[8:12]=bytes.fromhex("e7299450")
            data[12:16]=bytes.fromhex("42000000")
            data[16:20]=bytes.fromhex("1e23a82d")
            data[24:28]=bytes.fromhex("42000000")
            data[28:32]=bytes.fromhex("c0618c7c")
            struct.pack_into("<I",data,32,(0x80000000 if sparse else 0)|count)
            data[40:44]=bytes.fromhex("3a671963")
            return data

        dense=header(2)+struct.pack("<6f",1,2,3,4,5,6)
        decoded=decode_value("Position",bytes(dense))["decoded_track"]
        self.assertEqual(decoded["kind"],"vector3")
        self.assertEqual(decoded["sampling_mode"],"dense")
        self.assertEqual(decoded["samples"][0]["frame"],0)
        self.assertEqual(decoded["samples"][1]["value"],[4.0,5.0,6.0])

        sparse=header(2,True)+struct.pack("<IIfIIf",0,10,0.25,10,30,0.75)
        decoded=decode_value("Opacity",bytes(sparse))["decoded_track"]
        self.assertEqual(decoded["kind"],"scalar")
        self.assertEqual(decoded["sampling_mode"],"sparse")
        self.assertEqual(decoded["samples"][0]["value"],0.25)
        self.assertEqual(decoded["samples"][1]["frame"],10)
        self.assertEqual(decoded["terminal"]["frame"],40)

    def test_timeline_marker_records(self):
        raw = bytearray(struct.pack("<I", 2))
        raw.extend(struct.pack("<III", 0, 6, 3))
        raw.extend("day".encode("utf-16le"))
        raw.extend(struct.pack("<III", 9, 6, 9))
        raw.extend("day_lunar".encode("utf-16le"))
        self.assertEqual(decode_markers(bytes(raw)), [
            {"frame": 0, "type": 6, "name": "day"},
            {"frame": 9, "type": 6, "name": "day_lunar"},
        ])
        button = bytearray(struct.pack("<I", 2))
        button.extend(struct.pack("<III", 10, 2, 10))
        button.extend("up_to_down".encode("utf-16le"))
        button.extend(struct.pack("<III", 20, 2, 10))
        button.extend("down_to_up".encode("utf-16le"))
        self.assertEqual([x["name"] for x in decode_markers(bytes(button))],
                         ["up_to_down", "down_to_up"])

    def test_original_grid_cell_geometry(self):
        path = Path("app/src/main/assets/original-scenes/qhd/port/Calendar_4x4_ListItem.m10")
        if not path.exists():
            self.skipTest("original scenes are extracted by CI before tests")
        result = inspect_scene(path)
        cells = {item["control_name"]: item for item in result["controls"]
                 if item["control_name"].startswith("Calendar_Item_")}
        self.assertEqual(len(cells), 42)
        self.assertEqual(cells["Calendar_Item_01"]["transform_properties"]["Position"],
                         [36.5, 52.0, -0.0])
        self.assertEqual(cells["Calendar_Item_02"]["transform_properties"]["Position"],
                         [109.5, 52.0, -0.0])
        self.assertEqual(cells["Calendar_Item_08"]["transform_properties"]["Position"],
                         [36.5, 156.0, -0.0])
        self.assertEqual(cells["Calendar_Item_01"]["transform_properties"]["Scale"],
                         [1.0, 1.0, 1.0])
        day_timeline = next(item for item in result["controls"]
                            if item["control_name"] == "textlabel.calendar_day"
                            and item["native_class"] == "FxTimelineControl")
        self.assertEqual(day_timeline["transform_properties"]["Markers"], [
            {"frame": 0, "type": 6, "name": "day"},
            {"frame": 9, "type": 6, "name": "day_lunar"},
        ])
        day_button = next(item for item in result["controls"]
                          if item["control_name"] == "button.calendar_day"
                          and item["cell_owner_name"] == "Calendar_Item_01")
        self.assertEqual([m["name"] for m in day_button["transform_properties"]["Markers"]],
                         ["up_to_down", "down_to_up"])
        self.assertTrue(cells["Calendar_Item_01"]["transform_properties"]["Visible"])
        day_label = next(item for item in result["controls"]
                         if item["control_name"] == "textlabel.calendar_day_b"
                         and item["cell_owner_name"] == "Calendar_Item_01")
        self.assertEqual(day_label["transform_properties"]["FontID"], "Droid Sans24A")
        self.assertEqual(day_label["transform_properties"]["Size"], [100.0, 22.0])
        indicator = next(item for item in result["controls"]
                         if item["control_name"] == "dynamicimage.calendar_indicator"
                         and item["cell_owner_name"] == "Calendar_Item_01")
        self.assertEqual(indicator["scene_properties"]["Image Stub Name"],
                         "dynamicimage_calendar_indicator")
        self.assertEqual(indicator["transform_properties"]["Dimensions"], [20, 20])
        today = next(item for item in result["controls"]
                     if item["control_name"] == "dynamicimage.calendar_today"
                     and item["cell_owner_name"] == "Calendar_Item_01")
        self.assertEqual(today["transform_properties"]["Dimensions"], [69, 102])
        second_day = next(item for item in result["controls"]
                          if item["control_name"] == "textlabel.calendar_day_b"
                          and item["cell_owner_name"] == "Calendar_Item_02")
        self.assertEqual(second_day["cell_effective_position"], [109.5, 58.5, 0.0])
        second_hitbox = next(item for item in result["controls"]
                             if item["control_name"] == "button.calendar_day.hitbox"
                             and item["cell_owner_name"] == "Calendar_Item_02")
        self.assertEqual(second_hitbox["cell_effective_position"], [73.0, 0.0, 0.0])

        # The two scene button-state textures are bound to the 42 original date buttons.
        refs = result["image_references"]
        focus = [ref for ref in refs if ref["name"] == "calendar_btn_focus.png"]
        press = [ref for ref in refs if ref["name"] == "calendar_btn_press.png"]
        self.assertEqual(len(focus), 42)
        self.assertEqual(len(press), 42)
        for group in (focus, press):
            self.assertEqual({ref["control_name"] for ref in group}, {"button.calendar_day"})
            self.assertEqual({ref["native_class"] for ref in group}, {"FxButton"})
            self.assertEqual(len({ref["cell_owner_name"] for ref in group}), 42)
        dividers = [ref for ref in refs if ref["name"] == "common_divider_double.9.png"]
        self.assertEqual(len(dividers), 12)
        self.assertEqual({ref["control_name"] for ref in dividers},
                         {"ListItemAnimations_month"})

    def test_all_original_scenes_decode(self):
        root = Path("app/src/main/assets/original-scenes")
        if not root.exists():
            self.skipTest("original scenes are extracted by CI before tests")
        scenes = sorted(root.rglob("*.m10"))
        self.assertEqual(len(scenes), 7)
        decoded = [inspect_scene(path) for path in scenes]
        total = sum(item["control_count"] for item in decoded)
        self.assertEqual(total, 438)
        self.assertEqual(
            {key for item in decoded for key in item["unknown_property_ids"]},
            set(),
        )

if __name__ == "__main__":
    unittest.main()
