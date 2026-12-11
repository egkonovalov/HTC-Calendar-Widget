"""Regression tests for tools/analyze_m10_payload.py."""
from __future__ import annotations
import importlib.util, struct, contextlib, io, tempfile, unittest
from pathlib import Path
MODULE_PATH=Path(__file__).resolve().parents[1]/"tools"/"analyze_m10_payload.py"
SPEC=importlib.util.spec_from_file_location("analyze_m10_payload",MODULE_PATH)
MODULE=importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)
class PayloadAnalysisTests(unittest.TestCase):
    def test_entropy_empty_and_uniform(self):
        self.assertEqual(MODULE.entropy(b""),0.0)
        self.assertEqual(MODULE.entropy(b"\x00"*128),0.0)
    def test_entropy_balanced_bytes(self):
        self.assertAlmostEqual(MODULE.entropy(bytes(range(256))),8.0)
    def test_parses_encoded_payload_length_and_flags(self):
        payload=bytes(range(64))
        header=b"!01m"+struct.pack("<II",2,(len(payload)<<4)|1)+struct.pack("<I",0x7c8bed89)
        parsed=MODULE.parse_header(header+payload)
        self.assertEqual(parsed["version"],2)
        self.assertEqual(parsed["payload_length"],64)
        self.assertEqual(parsed["length_flags"],1)
        self.assertEqual(parsed["metadata_word"],0x7c8bed89)
    def test_rejects_bad_magic(self):
        with self.assertRaisesRegex(ValueError,"magic"):
            MODULE.parse_header(b"NOPE"+struct.pack("<III",2,1,0))
    def test_rejects_truncated_header(self):
        with self.assertRaisesRegex(ValueError,"truncated"):
            MODULE.parse_header(b"!01m")
    def test_rejects_payload_length_mismatch(self):
        data=b"!01m"+struct.pack("<II",2,(65<<4)|1)+struct.pack("<I",0)+bytes(64)
        with self.assertRaisesRegex(ValueError,"length mismatch"):
            MODULE.parse_header(data)
    def test_rejects_unsupported_version(self):
        data=b"!01m"+struct.pack("<II",3,(0<<4)|1)+struct.pack("<I",0)
        with self.assertRaisesRegex(ValueError,"version"):
            MODULE.parse_header(data)
    def test_inspector_reports_invalid_magic(self):
        with tempfile.TemporaryDirectory() as tmp:
            sample=Path(tmp)/"bad.m10"; sample.write_bytes(b"NOPE"+bytes(12))
            output=io.StringIO()
            with contextlib.redirect_stdout(output): MODULE.inspect(sample)
            self.assertIn("header=invalid",output.getvalue())
if __name__=="__main__":unittest.main()
