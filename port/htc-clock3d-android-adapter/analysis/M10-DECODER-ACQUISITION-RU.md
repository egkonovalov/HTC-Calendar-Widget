# M10 decoder acquisition — research note (2026-12-30)

## Verified history
- M10Tools 0.5.26.387 was a Windows utility by Diamondback2010/Flemmard for decompile/edit/recompile of HTC Sense M10 files. A contemporary Mobile01 post preserves the original Multiupload URL, but that host is no longer a dependable source: http://www.multiupload.com/RO1AN3LHY6
- Virtuous ROM's December 2011 announcement says the format reverse engineering was done by Flemmard and Diamondback, but Flemmard would not provide his source. The promised open-source future decoder/encoder was a plan, not proof of an actual public source release: https://www.virtuousrom.com/2011/12/m10-tools-is-going-open-source-help.html
- Virtuous Ten Studio is the official successor and had experimental M10 support for Sense 3.0/3.5/3.6/4.0 in release 1.7.24.5563: https://www.virtuousrom.com/2012/07/virtuous-ten-studio-17245563.html
- VTS 3.6.30.14100 is listed as a 23.8 MB Windows x86/x64 release dated 2014-07-20: https://virtuous-ten-studio.software.informer.com/versions/

## Local originals
- Original HTC HtcClock3DWidget.apk from MiCode/patchrom_sensation commit 9ab16c8fad4a599ca4cd158b41cf1689762117a3.
- Extracted original M10 scene files are in the separate archive htc-m10-original-assets.zip.
- Main scenes: clock_weather.m10 (707,624 bytes), Clock_Weather_4x1.m10 (800,308 bytes); many supporting s_*.m10 and clock-face variants.
- Files begin with magic bytes `21 30 31 6d` (ASCII `!01m`), followed by version/header data. The main scene header contains a little-endian value 0x00acc181 at offset 8; the file is 707,624 bytes. This field is not yet understood and must not be treated as an established file length.
- Basic scans did not identify ordinary zlib streams or readable scene strings. The payload appears proprietary/binary; no valid scene extraction has yet been achieved.

## Current blocker and next actions
1. Acquire a legitimate VTS 3.6 or 1.7.24.5563 installer (or original M10Tools 0.5.26.387 archive) from an accessible, trustworthy mirror.
2. Run it in an isolated Windows environment and test opening/exporting `clock_weather.m10` and its dependencies.
3. Inventory extracted textures, meshes, scene objects, named controls and timelines. Compare output to original HTC scene screenshots and smali control names.
4. Only then implement a native Android renderer. Keep Sense4 Weather disconnected until stage 1 is independently working.

Do not distribute cracked builds or redistribute proprietary VTS binaries. No claim is made that M10 decoding has succeeded.
