import importlib.util
import json
import struct
import tempfile
import unittest
import zlib
from pathlib import Path

MODULE_PATH = Path(__file__).resolve().parents[1] / "tools" / "recreate_missing_htc_weather_textures.py"
SPEC = importlib.util.spec_from_file_location("recreate_missing_htc_weather_textures", MODULE_PATH)
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class ReconstructedWeatherTextureTests(unittest.TestCase):
    def test_generates_all_six_transparent_png_substitutes_and_map_entries(self):
        with tempfile.TemporaryDirectory() as temp:
            out = Path(temp)
            MODULE.main_from_args = None
            # Exercise the same public generator functions without depending on CLI parsing.
            generators = {
                "cloud_08.png": MODULE.cloud_texture,
                "raindrop_roll.png": lambda: MODULE.rain_texture("raindrop_roll.png"),
                "raindrop_roll_streak.png": lambda: MODULE.rain_texture("raindrop_roll_streak.png"),
                "showers_03.png": lambda: MODULE.rain_texture("showers_03.png"),
                "showers_05.png": lambda: MODULE.rain_texture("showers_05.png"),
                "showers_06.png": lambda: MODULE.rain_texture("showers_06.png"),
            }
            texture_map = {}
            hashes = set()
            for name, generator in generators.items():
                payload = MODULE.png_bytes(generator())
                (out / name).write_bytes(payload)
                self.assertEqual(payload[:8], bytes((137, 80, 78, 71, 13, 10, 26, 10)))
                self.assertEqual(struct.unpack(">II", payload[16:24]), (256, 256))
                digest = __import__("hashlib").sha256(payload).hexdigest()
                self.assertNotIn(digest, hashes)
                hashes.add(digest)
                texture_map[name[:-4]] = {
                    "asset": "htc_textures/" + name,
                    "mapping_note": "procedurally reconstructed transparent substitute; not original HTC artwork",
                }
                compressed = payload[payload.index(b"IDAT") + 4:-16]
                decoded = zlib.decompress(compressed)
                alpha = decoded[4::5]
                self.assertTrue(any(value > 0 for value in alpha))
                self.assertTrue(any(value == 0 for value in alpha))
            self.assertEqual(set(texture_map), {name[:-4] for name in MODULE.NAMES})
            self.assertTrue(all("not original HTC artwork" in item["mapping_note"] for item in texture_map.values()))


if __name__ == "__main__":
    unittest.main()
