import unittest
from tools.m10_v14_forensics import inspect_bytes, markdown
class M10V14ForensicsTests(unittest.TestCase):
 def test_v14_header_and_tag_inventory(self):
  data=b"!01m"+(14).to_bytes(4,"little")+(1).to_bytes(4,"little")+(0x5fed01).to_bytes(4,"little")+bytes.fromhex("89 ed 8b 7c")
  r=inspect_bytes(data,"clock_weather_half.m10")
  self.assertEqual(r["status"],"v14-framing-unresolved")
  self.assertFalse(r["legacy_v2_compatible"])
  self.assertEqual(r["known_tag_occurrences"]["0x7c8bed89"]["count"],1)
 def test_rejects_invalid_magic(self):
  with self.assertRaises(ValueError): inspect_bytes(b"not-an-m10-file!!")
 def test_report_disclaims_decoding(self):
  d=b"!01m"+(14).to_bytes(4,"little")+(1).to_bytes(4,"little")+(1).to_bytes(4,"little")
  self.assertIn("not a scene decoder",markdown([inspect_bytes(d,"scene.m10")]))
if __name__=="__main__": unittest.main()
