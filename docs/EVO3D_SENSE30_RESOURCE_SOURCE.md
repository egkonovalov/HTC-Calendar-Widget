# Alternative HTC Sense 3.0 resource source: EVO 3D (Shooter_U)

## Decision

Use the **HTC EVO 3D GSM / Shooter_U Gingerbread 1.20.401.2** firmware as the first alternative source to investigate, ahead of the later 3.28.401.1 package.

Reason: EVO 3D originally shipped with Android 2.3.4 and HTC Sense 3.0, while the later 3.28.401.1 update is Android 4.0.3 / Sense 3.6. The project needs the Sense 3.0-era Fusion/M10 assets and calendar widget, so the Gingerbread base is the closer match.

## Verified references

- 4PDA device firmware thread identifies the European stock RUU:
  `RUU_Shooter_U_HTC_Europe_1.20.401.2_Radio_10.53.9020.00_10.13.9020.08_2M_release_203403_signed`
  and lists a rooted/deodexed `Stock Rooted 1.20.401.2` ZIP.
  Source: https://4pda.to/forum/index.php?showtopic=258892 (archive section around lines 860–868).
- The same thread's application inventory explicitly identifies `htccalendarwidgets3d.apk` as containing all three HTC calendar widgets.
  Source: https://4pda.to/forum/index.php?showtopic=258892
- An Androidruu mirror is listed for the official RUU:
  https://www.androidruu.com/getdownload.php?file=Shooter%2FRUU_Shooter_U_HTC_Europe_1.20.401.2_Radio_10.53.9020.00_10.13.9020.08_2M_release_203403_signed.exe
- An old Narod mirror is listed for the rooted/deodexed system ZIP:
  https://narod.ru/disk/40861625001/EU_Shooter_1.20.401.2_ROOTED.zip.html
- Virtuous Shooter 1.0.2 is documented as based on RUU 1.20.401.2, Android 2.3.4, and includes Sense-era system components; its old Multiupload links are not currently verified:
  https://forum.frandroid.com/topic/69993-romaug-17-virtuous-shooter-v102-1204012kernel-stock-htc/

## Important correction

Do **not** use EVO 3D 3.28.401.1 as the primary Sense 3.0 donor. That is the later ICS / Sense 3.6 release. It may still contain useful compatible legacy artwork, but every candidate asset must be compared before reuse.

## Acquisition status

The above pages and filenames are verified as historical references. The binary RUU and rooted ZIP have **not** been downloaded or integrity-checked in this environment: the old Narod URL is inaccessible and the Androidruu download endpoint could not be retrieved here. Do not mark the donor package as acquired until the file is downloaded and its checksum is verified.

## Extraction checklist once a donor archive is available

1. Extract `htccalendarwidgets3d.apk` and compare package version, M10 scene names, and scene hashes against the APK already stored at `original/htccalendarwidgets3d.apk`.
2. Extract `com.htc.resources.apk`, `framework-res.apk`, and relevant HTC framework APKs only as supplementary sources.
3. Inventory `/system/customize/resource`, `/system/media`, and all APK `assets/` and `res/drawable*` entries for the 11 missing scene textures.
4. Compare M10 files byte-for-byte first; then compare decoded dimensions, alpha channels, color profiles, and texture payload formats.
5. Import only verified original resources. Do not replace missing artwork with theme assets or generated approximations.
6. Record SHA-256 for every extracted donor file and preserve source path / APK provenance in the resource manifest.

## Scope

This donor is for **resource extraction only**. Its old native 32-bit Fusion libraries are not assumed to run on Android 9–16; the portable renderer and M10 animation implementation remain separate engineering tasks.
