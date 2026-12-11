# Exact Sense ROM resource intake

This folder is reserved for framework/Rosie assets from the **same HTC Sense 3.0 ROM build** that supplied `original/htccalendarwidgets3d.apk` (package version `3.0.2118332464.140764`).

Please add these files here if you have the matching ROM or a device backup:

- `com.htc.resources.apk` — from `/system/framework/`
- `framework-res.apk` — from `/system/framework/`
- `Rosie.apk` — from `/system/app/`
- `fusion.apk` — from `/system/app/`

Optional: add `htccalendarwidgets3d.apk` only if it is the original installed copy from that same ROM and differs from `original/htccalendarwidgets3d.apk`.

## Important

- Prefer the exact Sense 3.0 build, not a later Sense 3.6/4.x ROM. A later public reference ROM has already been scanned and still lacks 11 exact image names.
- Do not rename the APK files; the CI intake scanner uses their original names.
- The scanner will report hashes and candidate image paths. It will not silently copy unrelated or cross-version artwork into the app.
- If you only have a full RUU/ROM ZIP, extract the four APKs above from its `system/` directory and upload those files.

A historical candidate ROM lead is the HTC Sensation Europe 1.45.401.2 Sense 3.0 RUU, listed by Shipped-ROMs as a 382.47 MB file with MD5 `b927fa1ff2407753ba15274a75b160e3`: https://www.shipped-roms.com/download?file=RUU_Pyramid_HTC_Europe_1.45.401.2_Radio_10.56.9035.00U_10.14.9035.01_M_release_208857_signed.exe&model=Pyramid

That ROM is only a lead, not a verified match to the supplied Calendar APK. The exact package version/fingerprint must be checked before integrating any of its resources.
