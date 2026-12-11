# Original HTC M10 texture dependencies

Date: 2026-12-11

## Verified extraction result

CI scans the seven original M10 scene binaries embedded in the supplied APK and searches the APK ZIP entries for every referenced image filename. The latest run found 15 distinct image references and **zero exact filename matches** in the supplied APK.

The referenced resources are:

- calendar_4x1_icon.png
- calendar_btn_focus.png
- calendar_btn_press.png
- calendar_calendar_icon.png
- calender_header2.png
- common_divider_double.9.png
- common_footer.png
- common_header.png
- common_header_btn_focus.png
- common_header_btn_press.png
- common_header_btn_rest.png
- common_panel.9.png
- common_panel_gradient.png
- common_widget_btn_4x1_rest.png
- scrollbar_handle_vertical.9.png

The supplied APK does contain six other original raster resources (calendar icon, day focus/press/today plates, and green/grey event indicators). Those are extracted byte-for-byte by the existing asset pipeline and are not interchangeable with the 15 missing scene references.

## External HTC framework resource cross-check

The public decompiled repository `HTCStarShip/com.htc.resources.apk` was checked by exact basename. Its `master` tree (Git tree SHA `5732ec58d912da3a7eeee3769ed77ec3dafcb01e`) contains three of the 15 names:

| Referenced name | Exact repository path | Bytes | Status |
|---|---|---:|---|
| common_divider_double.9.png | `res/drawable-hdpi/common_divider_double.9.png` | 82 | Exact basename; byte identity with the user's ROM is unverified |
| common_widget_btn_4x1_rest.png | `res/drawable-hdpi/common_widget_btn_4x1_rest.png` | 2,782 | Exact basename; newly confirmed in the repository tree; byte identity with the user's ROM is unverified |
| common_panel_gradient.png | `res/drawable-land-hdpi/common_panel_gradient.png` | 364,457 | Landscape-qualified variant only; not valid evidence for the portrait scene |

The other 12 referenced basenames were not found in that repository tree. The public repository's ROM/version provenance is not established as byte-identical to the supplied Calendar APK. Therefore none of these external files has been silently copied into the app or treated as a verified original match.

The public decompiled Harmonia Evo V Rosie package was also checked for the exact names; none of the 15 names was present there.

## Porting consequence

These filenames are referenced by the original Fusion scene descriptions but are not embedded in the supplied Calendar APK. They are external HTC framework/Rosie resources or resources expected from the original Sense installation. The original APK alone therefore does not provide enough raster material to reproduce every scene pixel-for-pixel.

Keep the current port labelled as a compatibility implementation/prototype until the matching Sense framework/Rosie resources and scene rendering semantics are recovered. Do not redraw or substitute unrelated assets and claim they are original.

A matching HTC Sense ROM framework/resource package containing the original files (or an extracted original HTC system image) is needed to complete exact artwork recovery. The APK already in this repository remains the authoritative source for the Calendar package and its embedded M10/R10 scenes.
