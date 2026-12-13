import tempfile
import unittest
from pathlib import Path

from tools.extract_original_lunar_symbols import TARGETS, parse_dump


class ExtractOriginalLunarSymbolsTest(unittest.TestCase):
    def test_extracts_resource_ids_and_locale_variants(self):
        lines = [
            "      config (default):\n",
            "        resource 0x7f090000 com.htc.htccalendarwidgets:array/htc_mCnMonths: <bag>\n",
            "          Parent=0x00000000(Resolved=0x00000000), Count=12\n",
        ]
        for index in range(12):
            value = "正月" if index == 0 else f"月{index}"
            lines.append(f'          #{index} (Key=0x02000000): (string8) "{value}"\n')
        lines += [
            "      config zh-rCN:\n",
            "        resource 0x7f090000 com.htc.htccalendarwidgets:array/htc_mCnMonths: <bag>\n",
            "          Parent=0x00000000(Resolved=0x00000000), Count=12\n",
        ]
        for index in range(12):
            value = "正月" if index == 0 else f"月{index}"
            lines.append(f'          #{index} (Key=0x02000000): (string8) "{value}"\n')

        lengths = {
            "htc_mCnDays": 30, "htc_mCnDaysSmall": 29, "htc_mCnGans": 10,
            "htc_mCnZhis": 12, "htc_mCnZodiacs": 12, "htc_mSolarTerms": 24,
        }
        for resource_id, name in list(TARGETS.items())[1:]:
            length = lengths.get(name, 1)
            for config in ("(default)", "zh-rCN"):
                lines += [
                    f"      config {config}:\n",
                    f"        resource 0x{resource_id:08x} com.htc.htccalendarwidgets:array/{name}: <bag>\n",
                    f"          Parent=0x00000000(Resolved=0x00000000), Count={length}\n",
                ]
                for index in range(length):
                    lines.append(f'          #{index} (Key=0x02000000): (string8) "x{index}"\n')

        with tempfile.TemporaryDirectory() as directory:
            dump = Path(directory) / "resources.txt"
            dump.write_text("".join(lines), encoding="utf-8")
            result = parse_dump(dump)

        months = result["resources"]["htc_mCnMonths"]
        self.assertEqual("0x7f090000", months["resourceId"])
        self.assertEqual("正月", months["variants"]["default"][0])
        self.assertEqual(24, len(result["resources"]["htc_mSolarTerms"]["variants"]["default"]))


if __name__ == "__main__":
    unittest.main()
