import importlib.util
from pathlib import Path
import tempfile, unittest
SCRIPT = Path(__file__).resolve().parents[1] / 'tools' / 'parse_m10_r10_resources.py'
spec = importlib.util.spec_from_file_location('parse_m10_r10_resources', SCRIPT)
module = importlib.util.module_from_spec(spec)
assert spec and spec.loader
spec.loader.exec_module(module)
class R10ResourceTests(unittest.TestCase):
    def test_parses_utf8_bom_and_preserves_ids_and_values(self):
        with tempfile.TemporaryDirectory() as td:
            path = Path(td) / 'sample.r10'
            path.write_bytes(b'\xef\xbb\xbf<resources><string name="1">JAN</string><string name="2">Mon 2026</string></resources>')
            result = module.parse_r10(path)
            self.assertEqual(result['resource_count'], 2)
            self.assertEqual(result['strings'], {'1': 'JAN', '2': 'Mon 2026'})
            self.assertEqual(len(result['sha256']), 64)
    def test_rejects_duplicate_resource_ids(self):
        with tempfile.TemporaryDirectory() as td:
            path = Path(td) / 'duplicate.r10'
            path.write_text('<resources><string name="1">A</string><string name="1">B</string></resources>')
            with self.assertRaises(ValueError): module.parse_r10(path)
    def test_rejects_invalid_xml(self):
        with tempfile.TemporaryDirectory() as td:
            path = Path(td) / 'broken.r10'; path.write_text('<resources>')
            with self.assertRaises(ValueError): module.parse_r10(path)
if __name__ == '__main__': unittest.main()