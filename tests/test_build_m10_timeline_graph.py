import struct
import unittest

from tools.build_m10_timeline_graph import build, decode_markers


def marker_payload(items):
    raw = bytearray(struct.pack("<II", 0x0E4A4722, len(items)))
    for frame, kind, name in items:
        encoded = name.encode("utf-16le")
        raw.extend(struct.pack("<III", frame, kind, len(name)))
        raw.extend(encoded)
    return {"payload_hex": raw.hex()}


class TimelineGraphTests(unittest.TestCase):
    def test_marker_action_hints_preserve_numeric_type(self):
        markers = decode_markers(marker_payload([
            (0, 31, "Build"), (30, 11, "Idle"), (40, 21, "Exit"),
            (10, 11, "Flip"), (10, 30, "tilt"),
        ]))
        self.assertEqual([m["action_hint"] for m in markers],
                         ["forecast_build", "forecast_idle", "forecast_exit",
                          "clock_digit_flip", "clock_tilt"])
        self.assertEqual([m["type"] for m in markers], [31, 11, 21, 11, 30])

    def test_graph_links_nested_timelines_and_tracks(self):
        properties = [{
            "file": "scene.m10",
            "controls": [
                {"offset": "0x10", "control_name": "timeline.root",
                 "native_class": "FxTimelineControl", "scene_properties": {
                     "PlaybackMode": {"wrapper_tag": "0x3f800000"},
                     "Markers": marker_payload([(0, 31, "Build")]),
                 }},
                {"offset": "0x20", "control_name": "timeline.child",
                 "native_class": "FxTimelineControl", "scene_properties": {
                     "Position": {"decoded_track": {
                         "samples": [{"frame": 0, "frame_delta_to_next": 5,
                                      "value_xyz": [0.0, 0.0, 0.0]}],
                         "terminal": {"frame": 5, "terminal_word": 0,
                                      "value_xy": [5.0, 0.0]},
                     }},
                 }},
            ],
        }]
        trees = [{
            "file": "scene.m10",
            "tree": [{
                "offset": 16,
                "children": [{
                    "offset": 32,
                    "children": [],
                }],
            }],
        }]
        graph = build(properties, trees)[0]
        root, child = graph["timelines"]
        self.assertEqual(root["playback_fields"]["PlaybackMode"]["fusion_fx_mode"], "LOOPING")
        self.assertEqual(root["child_timelines"][0]["name"], "timeline.child")
        self.assertEqual(child["parent_timeline"]["name"], "timeline.root")
        self.assertEqual(child["curves"]["Position"]["terminal_frame"], 5)
        self.assertEqual(child["tracks"]["Position"]["samples"][0]["frame_delta_to_next"], 5)


if __name__ == "__main__":
    unittest.main()
