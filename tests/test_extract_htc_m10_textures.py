import json
import tempfile
import unittest
import zipfile
from pathlib import Path

from tools.extract_htc_m10_textures import extract


class HtcM10TextureExtractionTests(unittest.TestCase):
    def test_resolves_clock_assets_from_widget_apk_and_digit_supplementals_from_framework(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            clock_apk = root / "HtcClock3DWidget.apk"
            framework_apk = root / "com.htc.resources.apk"
            scene = root / "clock_weather_half.m10"
            output = root / "out"
            scene.write_bytes(
                "clock_weather_panel.png\0common_digit_0.png\0".encode("utf-16le")
            )
            with zipfile.ZipFile(clock_apk, "w") as archive:
                archive.writestr("res/drawable-nodpi/clock_weather_panel.png", b"panel")
            with zipfile.ZipFile(framework_apk, "w") as archive:
                archive.writestr("res/drawable-hdpi/common_digit_0.png", b"digit")

            manifest = extract([clock_apk, framework_apk], [scene], output)
            mapping = json.loads((output / "texture-map.json").read_text())
            self.assertEqual(mapping["clock_weather_panel.png"]["source_apk"],
                             "HtcClock3DWidget.apk")
            self.assertEqual(mapping["common_digit_0.png"]["source_apk"],
                             "com.htc.resources.apk")
            self.assertEqual((output / "clock_weather_panel.png").read_bytes(), b"panel")
            self.assertEqual((output / "common_digit_0.png").read_bytes(), b"digit")
            self.assertEqual(manifest["unresolved"], [])

    def test_png_reference_can_resolve_exact_htc_pn_texture_entry(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            apk, scene, output = root / "widget.apk", root / "scene.m10", root / "out"
            scene.write_bytes("clock_weather_panel.png\0".encode("utf-16le"))
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("assets/clock_weather_panel.pn", b"pn-texture")
            manifest = extract([apk], [scene], output)
            self.assertEqual((output / "clock_weather_panel.pn").read_bytes(), b"pn-texture")
            self.assertEqual(manifest["unresolved"], [])

    def test_clock_panel_uses_original_shared_htc_weather_panel_alias(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            clock_apk = root / "HtcClock3DWidget.apk"
            framework_apk = root / "com.htc.resources.apk"
            scene = root / "clock_weather_half.m10"
            output = root / "out"
            scene.write_bytes("clock_weather_panel.png\\0clock_weather_panel_l.png\\0".encode("utf-16le"))
            with zipfile.ZipFile(clock_apk, "w") as archive:
                archive.writestr("assets/Port/clock_weather_half.m10", b"scene")
            with zipfile.ZipFile(framework_apk, "w") as archive:
                archive.writestr("res/drawable-hdpi/common_weather_panel.png", b"original-htc-panel")

            manifest = extract([clock_apk, framework_apk], [scene], output)
            mapping = json.loads((output / "texture-map.json").read_text())
            for name in ("clock_weather_panel.png", "clock_weather_panel_l.png"):
                self.assertEqual(mapping[name]["source_apk"], "com.htc.resources.apk")
                self.assertEqual(mapping[name]["source_apk_entry"],
                                 "res/drawable-hdpi/common_weather_panel.png")
                self.assertIn("original HTC shared weather-panel", mapping[name]["mapping_note"])
            self.assertEqual(manifest["unresolved"], [])

    def test_weather_m_scene_uses_matching_htc_medium_weather_icon_id(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            framework_apk = root / "com.htc.resources.apk"
            scene = root / "weather_m_15.m10"
            output = root / "out"
            scene.write_bytes("weather_m_15.png\0".encode("utf-16be"))
            with zipfile.ZipFile(framework_apk, "w") as archive:
                archive.writestr(
                    "res/drawable-hdpi/common_m_weather_15.png", b"htc-weather-15")
            manifest = extract([framework_apk], [scene], output)
            mapping = json.loads((output / "texture-map.json").read_text())
            self.assertEqual(mapping["weather_m_15.pn"]["source_apk_entry"],
                             "res/drawable-hdpi/common_m_weather_15.png")
            self.assertEqual(mapping["weather_m_15.png"]["source_apk_entry"],
                             "res/drawable-hdpi/common_m_weather_15.png")
            self.assertNotIn("eather_m_15.png", mapping)
            self.assertEqual((output / "common_m_weather_15.png").read_bytes(),
                             b"htc-weather-15")
            self.assertEqual(manifest["unresolved"], [])

    def test_first_apk_wins_for_same_exact_resource_path(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            first, second = root / "first.apk", root / "second.apk"
            scene, output = root / "scene.m10", root / "out"
            scene.write_bytes("icon.png\0".encode("utf-16le"))
            for apk, value in ((first, b"first"), (second, b"second")):
                with zipfile.ZipFile(apk, "w") as archive:
                    archive.writestr("res/drawable-hdpi/icon.png", value)
            extract([first, second], [scene], output)
            self.assertEqual((output / "icon.png").read_bytes(), b"first")


if __name__ == "__main__":
    unittest.main()
