import unittest
from tools.export_m10_v2_android_runtime import export_scene

class M10V2RuntimeExportTests(unittest.TestCase):
    def test_exports_parent_chain_markers_and_xyz_from_xyzuv_quads(self):
        scene={
            "file":"s_01.m10",
            "controls":[
                {
                    "control_name":"s_01","native_class":"FxTimelineControl",
                    "node_offset":"0x10","parent_control_offset":None,
                    "child_control_offsets":["0x20"],"guid":"timeline-guid",
                    "scene_properties":{"Control Name":"s_01"},
                    "transform_properties":{
                        "Position":[0.0,0.0,0.0],"Rotation":[0.0,0.0,0.0,1.0],
                        "Scale":[1.0,1.0,1.0],"Markers":[
                            {"frame":0,"type":31,"name":"In"},
                            {"frame":30,"type":11,"name":"Rest"}]
                    }
                },
                {
                    "control_name":"sun.png","native_class":"FxDynamicImage",
                    "node_offset":"0x20","parent_control_offset":"0x10",
                    "child_control_offsets":[],"guid":"image-guid",
                    "scene_properties":{},
                    "transform_properties":{
                        "Position":[1.0,2.0,0.0],"Rotation":[0.0,0.0,0.0,1.0],
                        "Scale":[1.0,1.0,1.0],
                        "Vertices":[[0,0,0,0,0],[10,0,0,1,0],
                                    [10,10,0,1,1],[0,10,0,0,1]],
                        "Opacity":{"decoded_track":{
                            "kind":"scalar","sampling_mode":"sparse",
                            "header_hex":"track-header","wrapper_word":0,
                            "samples":[
                                {"frame":0,"frame_delta_to_next":10,"value":0.2},
                                {"frame":10,"frame_delta_to_next":30,"value":0.8}],
                            "terminal":{"frame":40,"terminal_word":30}
                        }}
                    }
                }
            ]
        }
        result=export_scene(scene)
        self.assertEqual(result["source"],"original HTC M10 v2")
        root,sprite=result["controls"]
        self.assertEqual(root["child_offsets"],["0x20"])
        self.assertEqual(sprite["parent_offset"],"0x10")
        self.assertEqual(sprite["scene"]["Vertices"]["value"],
                         [[0,0,0],[10,0,0],[10,10,0],[0,10,0]])
        self.assertEqual(sprite["scene"]["TextureUV"]["value"],
                         [[0,0],[1,0],[1,1],[0,1]])
        self.assertEqual([m["name"] for m in root["markers"]],["In","Rest"])
        self.assertEqual(sprite["native_class"],"FxDynamicImage")
        self.assertEqual(sprite["scene"]["Opacity"]["kind"],"scalar")
        self.assertEqual(sprite["scene"]["Opacity"]["keys"],
                         [{"frame":0,"value":[0.2]},{"frame":10,"value":[0.8]}])
        self.assertEqual(sprite["scene"]["Opacity"]["terminal"]["frame"],40)

if __name__=="__main__":
    unittest.main()
