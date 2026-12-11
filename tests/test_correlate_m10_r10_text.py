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
if __name__ == '__main__': unittest.main()