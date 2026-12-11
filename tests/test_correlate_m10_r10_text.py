import unittest
from tools.correlate_m10_r10_text import correlate
class CorrelationTests(unittest.TestCase):
    def test_maps_numeric_string_ids_without_confusing_default_strings(self):
        controls = [{'control_name':'textlabel.calendar_day_b','native_class':'FxTextLabel','cell_owner_name':'Calendar_Item_01','transform_properties':{'StringID':1,'String':'26','FontID':'Droid Sans24A','Size':[100.0,22.0]}}]
        rows = correlate(controls, {'1':'26','2':'16'})
        self.assertEqual(len(rows),1)
        self.assertEqual(rows[0]['r10_value'],'26')
        self.assertEqual(rows[0]['m10_default_string'],'26')
        self.assertEqual(rows[0]['font_id'],'Droid Sans24A')
    def test_missing_sidecar_id_is_explicitly_unresolved(self):
        rows = correlate([{'transform_properties':{'StringID':9}}], {'1':'JAN'})
        self.assertIsNone(rows[0]['r10_value'])

    def test_original_4x4_month_scene_has_complete_one_to_one_text_bindings(self):
        from pathlib import Path
        from tools.decode_m10_transform_properties import inspect_scene
        from tools.parse_m10_r10_resources import parse_r10
        root = Path('app/src/main/assets/original-scenes/qhd/port')
        scene_path = root / 'Calendar_4x4_ListItem.m10'
        sidecar_path = root / 'Calendar_4x4_ListItem.r10'
        if not scene_path.is_file() or not sidecar_path.is_file():
            self.skipTest('original HTC source APK assets are not present')
        scene = inspect_scene(scene_path)
        resources = parse_r10(sidecar_path)['strings']
        rows = correlate(scene['controls'], resources)
        date_rows = [row for row in rows if row['control'].startswith('textlabel.calendar_day_')]
        self.assertEqual(len(date_rows), 126)
        self.assertEqual(len(resources), 126)
        self.assertEqual({row['resource_id'] for row in date_rows}, {str(i) for i in range(1, 127)})
        self.assertTrue(all(row['r10_value'] == row['m10_default_string'] for row in date_rows))
        from collections import Counter
        self.assertEqual(Counter(row['control'] for row in date_rows), {
            'textlabel.calendar_day_b': 42,
            'textlabel.calendar_day_s': 42,
            'textlabel.calendar_day_lunar': 42,
        })

    def test_original_4x4_header_binds_month_badge_and_weekday_labels(self):
        from pathlib import Path
        from tools.decode_m10_transform_properties import inspect_scene
        from tools.parse_m10_r10_resources import parse_r10
        root = Path('app/src/main/assets/original-scenes/qhd/port')
        scene_path = root / 'Calendar_4x4_ListView.m10'
        sidecar_path = root / 'Calendar_4x4_ListView.r10'
        if not scene_path.is_file() or not sidecar_path.is_file():
            self.skipTest('original HTC source APK assets are not present')
        scene = inspect_scene(scene_path)
        resources = parse_r10(sidecar_path)['strings']
        rows = correlate(scene['controls'], resources)
        labels = [row for row in rows if row['control'].startswith('textlabel.') and row['control'].startswith(('textlabel.calendar_icon_', 'textlabel.common_header_left', 'textlabel.week.'))]
        self.assertEqual(len(labels), 10)
        self.assertTrue(all(row['r10_value'] == row['m10_default_string'] for row in labels))
        by_name = {row['control']: row for row in labels}
        self.assertEqual(by_name['textlabel.common_header_left']['r10_value'], 'Jan 2011')
        self.assertEqual([by_name[f'textlabel.week.{i:02d}']['r10_value'] for i in range(1, 8)],
                         ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT'])
if __name__ == '__main__': unittest.main()