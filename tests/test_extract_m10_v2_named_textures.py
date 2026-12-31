import importlib.util
import unittest
from pathlib import Path

MODULE_PATH = Path(__file__).resolve().parents[1] / "tools" / "extract_m10_v2_named_textures.py"
SPEC = importlib.util.spec_from_file_location("extract_m10_v2_named_textures", MODULE_PATH)
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)

class HtcM10V2TextureAliasTests(unittest.TestCase):
    def test_audited_resource_aliases_are_explicit(self):
        expected = {
            "sun 2": "sun.png",
            "sun 3": "sun.png",
            "sun 4": "sun.png",
            "cloud_1": "cloud_01.png",
            "cloud_7": "cloud_07.png",
            "raw8_Lens_Flare2.png": "gl_lens_flare2.png",
            "mirage_lightyellow.png": "gl_mirage_lightyellow.png",
            "lighting_01": "lightning_01.png",
            "rain 2": "rain.png",
            "leaf_01": "windy_leaf_01.png",
            "leaf_04": "windy_leaf_04.png",
            "haze (130%) 2": "haze.png",
            "wave_01": "wave01.png",
            "shower_01": "showers_01.png",
            "sleet": "hailstone_sleet.png",
            "fall_sleet.png": "snow_sleet.png",
        }
        self.assertEqual(MODULE.HTC_RESOURCE_ALIASES, expected)

    def test_unverified_names_do_not_get_fuzzy_aliases(self):
        for name in ("cloud_08", "cloud_09", "showers_03", "showers_05",
                     "showers_06", "raindrop_roll", "wave_02"):
            with self.subTest(name=name):
                self.assertEqual(MODULE.candidate_names(name), [name])

    def test_exact_name_is_always_preferred(self):
        self.assertEqual(MODULE.candidate_names("sun.png"), ["sun.png"])
        self.assertEqual(MODULE.candidate_names("sun 3"), ["sun 3", "sun.png"])

if __name__ == "__main__":
    unittest.main()
