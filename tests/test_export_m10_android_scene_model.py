import unittest
from tools.export_m10_android_scene_model import export_model

def control(name, cls="FxTextLabel", cell=None, position=None, props=None, scene=None):
    return {"control_name":name,"native_class":cls,"cell_owner_name":cell,
            "cell_effective_position":position,"transform_properties":props or {},
            "scene_properties":scene or {}}

class SceneModelTests(unittest.TestCase):
    def make_scenes(self):
        cells=[]
        for row in range(6):
            for col in range(7):
                i=row*7+col+1
                cells.append(control("Calendar_Item_%02d"%i,"FxTimelineControl",
                                     props={"Position":[36.5+73*col,52+104*row,0]}))
        cells += [
            control("textlabel.calendar_day", "FxTimelineControl", cell="Calendar_Item_01",
                    position=[36.5,52,0], props={"Position":[36.5,52,0],
                    "Markers":[{"frame":0,"type":6,"name":"day"}]}),
            control("textlabel.calendar_day_b",cell="Calendar_Item_01",
                    position=[36.5,58.5,0],props={"String":"26","StringID":1,"Size":[100,22],"FontID":"Droid Sans24A","InFrame":0,"Duration":7}),
            control("textlabel.calendar_day_s",cell="Calendar_Item_01",
                    position=[36.5,45.0,0],props={"String":"26","StringID":2,"Size":[100,22],"FontID":"Droid Sans22A","InFrame":9,"Duration":491}),
            control("textlabel.calendar_day_lunar",cell="Calendar_Item_01",
                    position=[36.5,85.0,0],props={"String":"16","StringID":3,"Size":[60,22],"FontID":"Droid Sans16A","InFrame":9,"Duration":491}),
            control("dynamicimage.calendar_today","FxDynamicImage",cell="Calendar_Item_01",
                    position=[36.5,52,0],props={"Dimensions":[69,102]},
                    scene={"Image Stub Name":"dynamicimage_calendar_today"}),
            control("dynamicimage.calendar_indicator","FxDynamicImage",cell="Calendar_Item_01",
                    position=[58.94726,13.05616,0],props={"Dimensions":[20,20]},
                    scene={"Image Stub Name":"dynamicimage_calendar_indicator"}),
        ]
        header=[control("textlabel.week.%02d"%i,position=[37+73*(i-1),22.5,0],
                        props={"String":label,"FontID":"Droid Sans18A"})
                for i,label in enumerate(("SUN","MON","TUE","WED","THU","FRI","SAT"),1)]
        return [{"file":"Calendar_4x4_ListItem.m10","controls":cells},
                {"file":"Calendar_4x4_ListView.m10","controls":header}]
    def test_exports_original_42_cell_geometry_and_template(self):
        model=export_model(self.make_scenes())
        grid=model["month_grid"]
        self.assertEqual((grid["columns"],grid["rows"],grid["cell_count"]),(7,6,42))
        self.assertEqual(grid["horizontal_spacing"],73)
        self.assertEqual(grid["vertical_spacing"],104)
        self.assertEqual(len(grid["template_controls"]),6)
        self.assertEqual(model["dynamic_image_stubs"],
                         ["dynamicimage_calendar_indicator","dynamicimage_calendar_today"])
        controls={c["name"]:c for c in grid["template_controls"]}
        self.assertEqual(controls["dynamicimage.calendar_indicator"]["dimensions"],[20,20])
        self.assertEqual(controls["dynamicimage.calendar_today"]["dimensions"],[69,102])
    def test_exports_both_original_day_text_states_and_lunar_label(self):
        model=export_model(self.make_scenes())
        controls={c["name"]:c for c in model["month_grid"]["template_controls"]}
        self.assertEqual(controls["textlabel.calendar_day_b"]["position"],[36.5,58.5,0])
        self.assertEqual(controls["textlabel.calendar_day_b"]["font"],"Droid Sans24A")
        self.assertEqual(controls["textlabel.calendar_day_s"]["position"],[36.5,45.0,0])
        self.assertEqual(controls["textlabel.calendar_day_s"]["font"],"Droid Sans22A")
        self.assertEqual(controls["textlabel.calendar_day_s"]["in_frame"],9)
        self.assertEqual(controls["textlabel.calendar_day_lunar"]["position"],[36.5,85.0,0])
        self.assertEqual(controls["textlabel.calendar_day_lunar"]["font"],"Droid Sans16A")
        self.assertEqual(controls["textlabel.calendar_day_lunar"]["in_frame"],9)

    def test_exports_all_seven_original_weekday_labels_with_18_unit_font(self):
        model=export_model(self.make_scenes())
        labels={c["name"]:c for c in model["header_controls"]}
        self.assertEqual(len(labels),7)
        for index,label in enumerate(("SUN","MON","TUE","WED","THU","FRI","SAT"),1):
            control=labels["textlabel.week.%02d"%index]
            self.assertEqual(control["string"],label)
            self.assertEqual(control["font"],"Droid Sans18A")

    def test_exports_all_scene_image_references_and_timeline_markers(self):
        scenes=self.make_scenes()
        scenes[0]["image_references"]=[{
            "name":"calendar_btn_focus.png","offset":"0x100",
            "control_name":"button.calendar_day","native_class":"FxButton",
            "cell_owner_name":"Calendar_Item_01"}]
        scenes[1]["image_references"]=[{
            "name":"common_header.png","offset":"0x200",
            "control_name":"timeline.tiltanim","native_class":"FxTimelineControl",
            "cell_owner_name":None}]
        model=export_model(scenes)
        self.assertEqual(model["referenced_image_names"],
                         ["calendar_btn_focus.png","common_header.png"])
        self.assertEqual([x["image_reference_count"] for x in model["scene_inventory"]],[1,1])
        self.assertEqual(model["animation_markers"]["Calendar_4x4_ListItem.m10:textlabel.calendar_day"],
                         [{"frame":0,"type":6,"name":"day"}])

    def test_rejects_missing_grid_cell(self):
        scenes=self.make_scenes()
        scenes[0]["controls"]=[c for c in scenes[0]["controls"] if c.get("control_name") != "Calendar_Item_42"]
        with self.assertRaises(ValueError):
            export_model(scenes)

if __name__ == "__main__":
    unittest.main()
