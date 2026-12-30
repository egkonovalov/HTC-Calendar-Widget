import unittest

from tools.decode_m10_v2_scene_nodes import FACTORY_HINTS, should_include_node


class NativeCameraSceneDecodeTest(unittest.TestCase):
    def test_native_camera_factory_id_is_registered(self):
        self.assertEqual(
            "Camera",
            FACTORY_HINTS[0x2B4171CE][0],
        )

    def test_unnamed_camera_node_is_not_dropped(self):
        self.assertTrue(should_include_node("", {"Ortho": True}, "Camera"))

    def test_unrelated_unnamed_node_is_still_filtered(self):
        self.assertFalse(should_include_node("", {"Position": [0, 0, 0]}, "unmapped"))

    def test_named_control_and_timeline_are_preserved(self):
        self.assertTrue(should_include_node("clock_root", {}, "unmapped"))
        self.assertTrue(should_include_node("", {"Markers": []}, "FxTimelineControl"))


if __name__ == "__main__":
    unittest.main()
