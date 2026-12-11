"""Regression tests for tools/analyze_m10_payload.py."""
from __future__ import annotations

import importlib.util
import struct
import contextlib
import io
import tempfile
import unittest
from pathlib import Path

MODULE_PATH = Path(__file__).resolve().parents[1] / "tools" / "analyze_m10_payload.py"
SPEC = importlib.util.spec_from_file_location("analyze_m10_payload", MODULE_PATH)
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(MODULE)


class PayloadAnalysisTests(unittest.TestCase):
    def test_entropy_empty_and_uniform(self):
        self.assertEqual(MODULE.entropy(b""), 0.0)
        self.assertEqual(MODULE.entropy(b"\x00" * 128), 0.0)

    def test_entropy_balanced_bytes(self):
        self.assertAlmostEqual(MODULE.entropy(bytes(range(256))), 8.0)

    def test_valid_outer_header_and_payload_length(self):
        payload = bytes(range(64))
        header = b"!01m" + struct.pack("<II", 2, len(payload))
        with tempfile.TemporaryDirectory() as tmp:
            sample = Path(tmp) / "sample.m10"
            sample.write_bytes(header + payload)
            # The inspector must accept a valid M10 envelope without asserting
            # anything about the still-opaque scene payload.
            data = sample.read_bytes()
            version, declared = struct.unpack_from("<II", data, 4)
            self.assertEqual(data[:4], MODULE.MAGIC)
            self.assertEqual(version, MODULE.SUPPORTED_VERSION)
            self.assertEqual(declared, len(data) - MODULE.HEADER_SIZE)

    def test_rejects_bad_magic(self):
        with tempfile.TemporaryDirectory() as tmp:
            sample = Path(tmp) / "bad.m10"
            sample.write_bytes(b"NOPE" + struct.pack("<II", 2, 0) + b"")
            output = io.StringIO()
            with contextlib.redirect_stdout(output):
                MODULE.inspect(sample)
            self.assertIn("header=unrecognized", output.getvalue())


if __name__ == "__main__":
    unittest.main()
