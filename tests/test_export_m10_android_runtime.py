import unittest
from tools.export_m10_android_runtime import export_scene

class RuntimeSceneExportTests(unittest.TestCase):
    def test_exports_scalar_vector_and_rotation_tracks(self):
        scene = {"file": "clock_weather_half.m10", "controls": [{
            "offset": "0x1234", "control_name": "timeline.test", "native_class": "FxTimelineControl",
            "class_guid": "guid", "bag_uuid": "uuid", "bag_truncated": False,
            "bag_properties": {"Control Name": "timeline.test"},
            "scene_properties": {
                "Markers": {"decoded": [{"frame": 0, "type": 31, "name": "Build"}, {"frame": 30, "type": 11, "name": "Idle"}, {"frame": 40, "type": 21, "name": "Exit"}]},
                "PlaybackMode": {"wrapper_tag": "0x3f800000"},
                "Opacity": {"decoded_track": {"header_hex": "abcd",
                    "samples": [{"frame": 0, "value": 0.0}, {"frame": 10, "value": 1.0}],
                    "terminal": {"frame": 11, "terminal_word": 7}}},
                "Position": {"decoded_track": {"samples": [
                    {"frame": 0, "value_xyz": [0.0, 1.0, 2.0]},
                    {"frame": 10, "value_xyz": [3.0, 4.0, 5.0]}],
                    "terminal": {"frame": 11, "value_xy": [6.0, 7.0]}}},
                "Rotation": {"decoded_track": {"samples": [
                    {"frame": 0, "quaternion_xyzw": [0.0, 0.0, 0.0, 1.0]},
                    {"frame": 10, "quaternion_xyzw": [0.0, 1.0, 0.0, 0.0]}],
                    "terminal": {"frame": 11, "value_xyz": [0.0, 0.0, 0.0]}}},
                "Name": {"decoded": "timeline.test"},
                "Scale": {"payload_hex": "aabb"}
            }
        }]}
        result = export_scene(scene)
        props = result["controls"][0]["scene"]
        self.assertEqual(props["Opacity"]["kind"], "scalar")
        self.assertEqual(props["Opacity"]["keys"][0]["value"], [0.0])
        self.assertEqual(props["Position"]["kind"], "vector3")
        self.assertEqual(props["Rotation"]["kind"], "quaternion")
        self.assertEqual(props["Opacity"]["terminal"]["terminal_word"], 7)
        self.assertEqual(props["Name"]["value"], "timeline.test")
        self.assertEqual(props["Scale"]["raw_hex"], "aabb")
        self.assertEqual(result["controls"][0]["offset"], "0x1234")
        self.assertEqual([m["name"] for m in result["controls"][0]["markers"]], ["Build", "Idle", "Exit"])
        self.assertEqual(result["controls"][0]["playback"]["PlaybackMode"]["wrapper_word"], 0x3f800000)


    def test_preserves_raw_wrapper_words_for_unclassified_depth_properties(self):
        scene = {"file": "clock_weather_half.m10", "controls": [{
            "offset": "0x474c", "control_name": "til", "scene_properties": {
                "DepthTest": {"wrapper_tag": "0x00000001", "payload_hex": "22474a0e"},
                "DepthSort": {"wrapper_tag": "0x00000000", "payload_hex": "22"},
                "DepthSortLevel": {"wrapper_tag": "0x00000003", "payload_hex": "22474a0e"},
            }
        }]}
        props = export_scene(scene)["controls"][0]["scene"]
        self.assertEqual(props["DepthTest"]["wrapper_word"], 1)
        self.assertEqual(props["DepthSort"]["wrapper_word"], 0)
        self.assertEqual(props["DepthSortLevel"]["wrapper_word"], 3)
        self.assertEqual(props["DepthSort"]["raw_hex"], "22")

    def test_exports_raw_and_decoded_mask_vector_lists(self):
        scene = {"file": "clock_weather_half.m10", "controls": [{
            "offset": "0x2098", "control_name": "mask.clock", "scene_properties": {
                "MaskVertices": {
                    "payload_hex": "22474a0e", "wrapper_tag": "0x42000000",
                    "decoded_vectors": [[1.0, 2.0, 3.0], [4.0, 5.0, 6.0]],
                },
            }
        }]}
        props = export_scene(scene)["controls"][0]["scene"]
        self.assertEqual(props["MaskVertices"]["raw_hex"], "22474a0e")
        self.assertEqual(props["MaskVertices"]["decoded_vectors"],
                         [[1.0, 2.0, 3.0], [4.0, 5.0, 6.0]])
        self.assertEqual(props["MaskVertices"]["wrapper_word"], 0x42000000)

    def test_preserves_repeated_per_keyframe_mask_vertex_instances(self):
        scene = {"file": "clock_weather_half.m10", "controls": [{
            "offset": "0x2098", "control_name": "mask.clock",
            "scene_properties": {},
            "mask_property_instances": {"MaskVertices": [
                {"payload_hex": "first", "wrapper_tag": "0x42000000",
                 "decoded_vectors": [[1.0, 2.0, 3.0]]},
                {"payload_hex": "second", "wrapper_tag": "0x00000000",
                 "frame_index": 1, "decoded_vectors": [[4.0, 5.0, 6.0]]},
            ]},
        }]}
        instances = export_scene(scene)["controls"][0]["mask_property_instances"]["MaskVertices"]
        self.assertEqual(len(instances), 2)
        self.assertEqual(instances[0]["wrapper_word"], 0x42000000)
        self.assertEqual(instances[1]["raw_hex"], "second")
        self.assertEqual(instances[1]["decoded_vectors"], [[4.0, 5.0, 6.0]])
        self.assertEqual(instances[1]["frame_index"], 1)

    def test_exports_parent_child_control_links(self):
        scene = {"file": "scene.m10", "controls": [
            {"offset": "0x10", "control_name": "root", "scene_properties": {}},
            {"offset": "0x20", "control_name": "child", "scene_properties": {}},
        ]}
        tree = {"tree": [{"offset": "0x10", "children": [
            {"offset": "0x20", "children": []}
        ]}]}
        result = export_scene(scene, tree)
        by_name = {control["name"]: control for control in result["controls"]}
        self.assertEqual(by_name["root"]["child_offsets"], ["0x20"])
        self.assertEqual(by_name["child"]["parent_offset"], "0x10")

    def test_exports_hierarchy_when_tree_offsets_are_numeric(self):
        scene = {"file": "scene.m10", "controls": [
            {"offset": "0x10", "control_name": "root", "scene_properties": {}},
            {"offset": "0x20", "control_name": "child", "scene_properties": {}},
            {"offset": "0x30", "control_name": "grandchild", "scene_properties": {}},
        ]}
        tree = {"tree": [{"offset": 16, "children": [
            {"offset": 32, "children": [{"offset": 48, "children": []}]}
        ]}]}
        result = export_scene(scene, tree)
        by_name = {control["name"]: control for control in result["controls"]}
        self.assertEqual(by_name["root"]["child_offsets"], ["0x20"])
        self.assertEqual(by_name["child"]["parent_offset"], "0x10")
        self.assertEqual(by_name["child"]["child_offsets"], ["0x30"])
        self.assertEqual(by_name["grandchild"]["parent_offset"], "0x20")

    def test_skips_non_control_records_when_linking_control_ancestors(self):
        scene = {"file": "scene.m10", "controls": [
            {"offset": "0x10", "control_name": "root", "scene_properties": {}},
            {"offset": "0x30", "control_name": "nested", "scene_properties": {}},
        ]}
        tree = {"tree": [{"offset": 16, "children": [
            {"offset": 24, "children": [{"offset": 48, "children": []}]}
        ]}]}
        result = export_scene(scene, tree)
        by_name = {control["name"]: control for control in result["controls"]}
        self.assertEqual(by_name["nested"]["parent_offset"], "0x10")
        self.assertEqual(by_name["root"]["child_offsets"], ["0x30"])

    def test_does_not_promote_incomplete_terminal_record_to_key(self):
        scene = {"file": "scene.m10", "controls": [{
            "scene_properties": {"Rotation": {"decoded_track": {
                "samples": [{"frame": 0, "quaternion_xyzw": [0, 0, 0, 1]}],
                "terminal": {"frame": 10, "value_xyz": [1, 2, 3]}}}}
        }]}
        result = export_scene(scene)
        rotation = result["controls"][0]["scene"]["Rotation"]
        self.assertEqual(len(rotation["keys"]), 1)
        self.assertEqual(len(rotation["terminal"]["value_xyz"]), 3)

    def test_rejects_bad_or_non_monotonic_keys_by_omitting_track(self):
        scene = {"file": "scene.m10", "controls": [{
            "scene_properties": {"Opacity": {"decoded_track": {
                "samples": [{"frame": 10, "value": 0.5}, {"frame": 5, "value": 0.8}],
                "terminal": {"frame": 20}}}}
        }]}
        result = export_scene(scene)
        self.assertNotIn("Opacity", result["controls"][0]["scene"])

if __name__ == "__main__":
    unittest.main()
