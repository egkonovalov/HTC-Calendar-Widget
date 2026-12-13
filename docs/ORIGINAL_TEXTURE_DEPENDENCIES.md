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

## Which scenes are blocked by each missing image family

The latest scene-level inventory records the following exact references:

- `Calendar_4x4_ListItem.m10`: `calendar_btn_focus.png` and `calendar_btn_press.png` occur 42 times each, and `common_divider_double.9.png` occurs 12 times. These are the critical repeated date-cell assets for the 4×4 month grid.
- `Calendar_4x4_ListView.m10`: the calendar badge, tear-off header, common header/footer, header button states and panel gradient are referenced once each.
- `Agenda_ListView.m10` and `Agenda_Header_ListItem.m10`: share the header, calendar badge and panel resources.
- `Calendar_4x1.m10`: references `calendar_4x1_icon.png`, `common_panel.9.png` and `common_widget_btn_4x1_rest.png`. The latter candidate is used by the compact 4×1 scene, not by the 4×4 date grid.
- `Agenda_ListView.m10`: references `scrollbar_handle_vertical.9.png` three times.

This mapping matters: none of the four exact-basename candidates found in the public ROM scan supplies the two repeated `calendar_btn_focus/press` textures needed by the 4×4 date grid. The compact-widget button candidate must not be mistaken for the missing month-day button states.

## Texture references mapped to their owning Fusion controls

A new pass correlates each UTF-16 image filename's byte offset in the M10 record tree with the nearest owning control property node. This establishes which native control consumes each external image name, rather than only counting filenames in a scene.

| Scene | Image | References | Owning control | Native class |
|---|---|---:|---|---|
| Calendar_4x4_ListItem.m10 | calendar_btn_focus.png | 42 | button.calendar_day | FxButton |
| Calendar_4x4_ListItem.m10 | calendar_btn_press.png | 42 | button.calendar_day | FxButton |
| Calendar_4x4_ListItem.m10 | common_divider_double.9.png | 12 | ListItemAnimations_month | ListItemAnimations |
| Calendar_4x4_ListView.m10 | common_header_btn_focus.png | 1 | button.common_header | FxButton |
| Calendar_4x4_ListView.m10 | common_header_btn_press.png | 1 | button.common_header | FxButton |
| Calendar_4x4_ListView.m10 | common_header_btn_rest.png | 1 | button.common_header | FxButton |
| Calendar_4x4_ListView.m10 | calender_header2.png | 1 | timeline.main_page | FxTimelineControl |
| Agenda_ListView.m10 | scrollbar_handle_vertical.9.png | 3 | AgendaList_ScrollBar | FxProgressBar |
| Calendar_4x1.m10 | common_widget_btn_4x1_rest.png | 1 | button.common_widget_4x1 | FxButton |
| Agenda_ListItem.m10 | common_divider_double.9.png | 1 | ListItem_List | FxSizeBasedListItem |
| Agenda_Header_ListItem.m10 | calender_header2.png | 1 | ListItem_header_Date | FxSizeBasedListItem |

The same mapping pass confirms that the two 4×4 day-state filenames belong to the 42 per-cell date buttons, and that all 42 distinct Calendar_Item owners are represented for each state. The matching calendar_day_focus.png and calendar_day_press.png files embedded in the supplied APK are therefore high-confidence functional aliases for these button states. The alternate names are still not byte-identical names in the M10 references, and exact resolution through the original Fusion resource loader remains unverified.

## Source-APK state-image aliases

The source APK itself contains `calendar_day_focus.png` (1,497 bytes, 69×102) and `calendar_day_press.png` (1,450 bytes, 69×102). They are extracted byte-for-byte as `htc_calendar_day_focus.png` and `htc_calendar_day_press.png`, and the compatibility widget's `htc_calendar_day_selector.xml` already uses them for focused and pressed date cells.

The M10 scene inventory instead names `calendar_btn_focus.png` and `calendar_btn_press.png` (42 references each in the month-item scene). The M10-to-control mapping now confirms these are the two per-cell button-state roles, making the source-APK day-state images high-confidence functional aliases. Their visual dimensions also match the 69×102 cell-state plate. Exact filename resolution through the original Fusion texture loader or byte identity with an exact-version Sense resource package remains unverified. The exact-name inventory therefore continues to mark the M10 references unresolved; this is a mapping question, not a claim that the Android prototype lacks date-state art.

The public reference ROM also contains `calendar_day_focus.png` and `calendar_day_press.png` under those alternate names. Their byte hashes are included in the related-image evidence artifact for direct comparison with the source APK.

The source APK also contains `res/drawable-hdpi/icon.png` (72×72), extracted as `htc_calendar_icon.png` and already used by the compatibility widget for the tear-off badge. It is a plausible visual alias for the M10 names `calendar_calendar_icon.png` and/or `calendar_4x1_icon.png`, but those name mappings have not been proven from the original Fusion resource table.

## External HTC framework/Rosie/widget resource cross-check

A pinned HTC Sensation reference ROM was scanned across 19 packages that can plausibly supply Fusion, framework, launcher, calendar or HTC widget artwork. Every package was downloaded from MiCode/patchrom_sensation commit `9ab16c8fad4a599ca4cd158b41cf1689762117a3` and verified against its Git blob SHA-1 and exact byte length before the ZIP entries were inspected. The packages include `com.htc.resources.apk`, `framework-res.apk`, `fusion.apk`, `Rosie.apk`, `SystemUI.apk`, the reference `htccalendarwidgets3d.apk`, `Calendar.apk`, and 12 other HTC 3D/widget APKs.

The expanded scan found four exact-basename candidates:

| Referenced name | Package path | Bytes | SHA-256 | Qualification |
|---|---|---:|---|---|
| common_divider_double.9.png | `com.htc.resources.apk!/res/drawable-hdpi/common_divider_double.9.png` | 139 | `2e502bd0e49106be0c6673564ca9b02b73639fe79425620c8e296dfc654a2be4` | 1×2 grayscale/alpha 9-patch candidate |
| common_widget_btn_4x1_rest.png | `com.htc.resources.apk!/res/drawable-hdpi/common_widget_btn_4x1_rest.png` | 2,782 | `1495db31d27e5ec5bcb3e07483743ba7ea0d96f5f425cb9a69501c05ec77a638` | 103×126 rounded dark panel/button candidate |
| common_panel_gradient.png | `com.htc.resources.apk!/res/drawable-land-hdpi/common_panel_gradient.png` | 364,457 | `f0a79d00c0d4b244f73f9f341c3a9e4d7046669841d17d4322096c5813f73801` | 657×395 landscape-only gradient; not a verified portrait asset |
| scrollbar_handle_vertical.9.png | `framework-res.apk!/res/drawable-hdpi/scrollbar_handle_vertical.9.png` | 361 | `c234e7837235ac2b4323d93b992ea044eb055156b53017073c505b63edd798b5` | Framework scrollbar resource; exact basename only |

The HTCStarShip decompiled resource repository also contains `common_divider_double.9.png`, but that copy is 82 bytes rather than the 139-byte MiCode candidate. This confirms that exact basenames alone do not establish byte identity across HTC ROM builds.

The other 11 referenced basenames remain unresolved after the 19-package scan:

- calendar_4x1_icon.png
- calendar_btn_focus.png
- calendar_btn_press.png
- calendar_calendar_icon.png
- calender_header2.png
- common_footer.png
- common_header.png
- common_header_btn_focus.png
- common_header_btn_press.png
- common_header_btn_rest.png
- common_panel.9.png

The full package verification and candidate inventory are generated in CI as `HTC-Calendar-reference-framework-resource-candidates`. None of the four candidates has been copied into `app/src/main/res` or `app/src/main/assets`: the public reference Calendar APK is version 3.8.2213362932.352617, while the supplied original is version 3.0.2118332464.140764, so byte identity with the user's Sense build is not established.

## Rejected near-name substitutions

Manual inspection of the older HTCStarShip resource set rules out several tempting filename substitutions:

- `common_widget_btn_focus.png` and `common_widget_btn_press.png` are blue pill-shaped controls, not the dark calendar-day state plates used by the original month grid.
- `common_panel_fullscreen_base.9.png` is a thin black 9-patch bar, and `common_panel_container_mask.9.png` is a white rounded mask; neither is a verified replacement for `common_panel.9.png`.
- `common_divider_items.9.png` is not byte-identical to the referenced `common_divider_double.9.png` and is not substituted.

These near-name files remain useful evidence for the resource naming family, but they are not copied into the app.

## Porting consequence

These filenames are referenced by the original Fusion scene descriptions but are not embedded in the supplied Calendar APK. They are external HTC framework/Rosie resources or resources expected from the original Sense installation. The original APK alone therefore does not provide enough raster material to reproduce every scene pixel-for-pixel.

Keep the current port labelled as a compatibility implementation/prototype until the matching Sense framework/Rosie resources and scene rendering semantics are recovered. Do not redraw or substitute unrelated assets and claim they are original.

A matching HTC Sense ROM framework/resource package containing the original files (or an extracted original HTC system image) is needed to complete exact artwork recovery. The APK already in this repository remains the authoritative source for the Calendar package and its embedded M10/R10 scenes.

## Exact-base Sense 3.0 ROM lead (not yet acquired)

A further source lead is the official Virtuous Unity v2.35.0 ROM. Its release announcement explicitly states that it is based on the official HTC Pyramid/Sensation build **1.45.401.2**, the same base associated with the supplied Calendar APK generation. The release package was listed as 410 MB with MD5 `8d6f420602d8652ed3a09d39a6366738`; the published download target was Multiupload ID `K50JVGS59F` ([Virtuous Unity v2.35.0 release](https://www.virtuousrom.com/2011/08/release-of-virtuous-unity-v2350.html)). The historical Multiupload endpoint is currently inaccessible through the available retrieval route, so the ROM has **not** been acquired or scanned.

If a mirror of that exact package is recovered, prioritize extracting `com.htc.resources.apk`, `framework-res.apk`, and `fusion.apk` and compare the 11 unresolved filenames and byte hashes against the original scene references. This is a high-value exact-base candidate, not proof that the missing files are present. Virtuous published a policy welcoming reuse of ROM portions with notice, credit and a project link ([Virtuous ROM reuse policy](https://www.virtuousrom.com/2011/08/)); any reuse should retain provenance and follow that stated policy.

## Integrity note for the newer Calendar candidate archive

The repository copy of `research/v417-calendar-resource-candidates.zip` failed an integrity check in CI: `unzip` reported 3,828 missing bytes and overlapping ZIP components. It was **not extracted** and no files from it are being used. The build no longer depends on that archive. Re-acquire the original supplied APK and regenerate the candidate archive if those newer-version assets need further comparison.
