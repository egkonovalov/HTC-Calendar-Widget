# Original HTC M10 texture dependencies

Date: 2026-12-11

## Verified extraction result

CI scans the seven original M10 scene binaries embedded in the supplied APK and searches the APK ZIP entries for every referenced image filename. The current run found 15 distinct image references and **zero exact filename matches** in the supplied APK.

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

A public decompiled HTC resource package repository, HTCStarShip/com.htc.resources.apk, was checked by exact basename. It contains:

- common_divider_double.9.png (exact basename, drawable-hdpi)
- common_panel_gradient.png only in drawable-land-hdpi (landscape-qualified variant)

It does not contain the other 13 referenced basenames. The landscape-only gradient is not treated as a portrait resource. The package's ROM/version provenance is also not established as byte-identical to the supplied Calendar APK, so no cross-version image has been silently substituted.

The public decompiled Harmonia Evo V Rosie package was also checked for these exact filenames; none of the 15 names was present there.

## Porting consequence

These filenames are referenced by the original Fusion scene descriptions but are not embedded in the supplied Calendar APK. They are external HTC framework/Rosie resources or resources expected from the original Sense installation. The original APK alone therefore does not provide enough raster material to reproduce every scene pixel-for-pixel.

Keep the current port labelled as a compatibility implementation/prototype until the matching Sense framework/Rosie resources and scene rendering semantics are recovered. Do not redraw or substitute unrelated assets and claim they are original.

A matching HTC Sense ROM framework/resource package containing the original files (or an extracted original HTC system image) is needed to complete exact artwork recovery. The APK already in this repository remains the authoritative source for the Calendar package and its embedded M10/R10 scenes.
