# M10 decoder research — source availability

Date: 2026-12-11

## Verified historical information

The December 2011 Virtuous ROM announcement says the M10Tools decoder/encoder was intended to become open source, but the announcement does not publish a source archive or repository. It explicitly says the original developer would not provide the existing source code. It also notes that M10-embedded images use several special formats.

Source: https://www.virtuousrom.com/2011/12/m10-tools-is-going-open-source-help.html

## Consequence for this port

- Do not treat the historical announcement as evidence that a usable decoder source is available.
- Do not substitute the unrelated Monster Hunter `mhtools` project; its documented formats are not HTC Sense M10.
- Continue with a format-specific parser built from the supplied HTC scene files, with every inferred field recorded separately from confirmed fields.
- Keep original `.m10` and `.r10` files byte-for-byte unchanged.
- Do not mark the original visual scenes as integrated until scene objects, transforms, materials/textures, and text resources have been decoded and mapped to Android rendering.

## Current confirmed boundary

The project has already recorded the common M10 outer header (`!01m`, version 2, and the file-length field). This document does not claim that the scene body or embedded image formats have been decoded.



## R10 companion resource tables decoded

A dedicated parser now reads all seven original .r10 sidecars as UTF-8 XML, preserving their numeric resource IDs, literal values and SHA-256 hashes. The extracted source set contains 143 string entries:

- `Calendar_4x4_ListView.r10`: 10 entries, including month label, year/month heading and seven weekday labels (stored in Sunday-to-Saturday ID order in this source file).
- `Calendar_4x4_ListItem.r10`: 126 entries, arranged as 42 repeated triplets. The literal values are retained without assigning semantic meaning to each triplet member until the corresponding Fusion text-control resource binding is confirmed.
- `Calendar_4x1.r10`: 2 entries.
- `Agenda_ListView.r10`: 4 entries, including the empty-page label.
- `Calendar_Grid_ListItem.r10`: 1 entry.
- The two agenda list-item sidecars contain empty resource tables.

The parser emits a JSON resource table into the app's original-scene assets and a Markdown inventory. Unit tests cover UTF-8 BOM handling, duplicate IDs and malformed XML. This decodes the R10 string sidecars; it does not decode M10 texture payloads, timeline curves or runtime control bindings.


## Verified M10 StringID to R10 resource correlation

The calendar month-cell sidecar is now correlated against the decoded M10 text-control properties by numeric `StringID`, not by positional guessing.

For `Calendar_4x4_ListItem.m10`:

- All 42 `Calendar_Item_XX` cells contain exactly three `FxTextLabel` controls: `textlabel.calendar_day_b`, `textlabel.calendar_day_s`, and `textlabel.calendar_day_lunar`.
- These controls expose 126 unique StringIDs (1–126); the companion `Calendar_4x4_ListItem.r10` contains exactly the same 126 IDs.
- Every one of the 126 M10 default strings matches its R10 value. There are zero missing IDs and zero value mismatches.
- Each cell repeats the same three semantic roles: primary day number (font `Droid Sans24A`, 100×22, first 7 frames), secondary day number (font `Droid Sans22A`, 100×22, starts at frame 9), and lunar day number (font `Droid Sans16A`, 60×22, starts at frame 9).
- The R10 sidecar values are the actual per-control default text values, not a set of translations or font-size declarations. The numeric IDs bind each per-cell text element to its exact sidecar entry.

The new `tools/correlate_m10_r10_text.py` emits a machine-readable binding table and Markdown report. CI tests both a positive StringID mapping and the explicit unresolved case for a missing ID. This closes the text-resource binding for the original month-cell scene; it does not yet implement dynamic date substitution, lunar-calendar computation, or Fusion animation playback on Android.


The same correlation also closes the original `Calendar_4x4_ListView.m10` header:
- 10 text controls bind to all 10 entries in `Calendar_4x4_ListView.r10`, with zero missing IDs or default-string mismatches.
- IDs 1–3 are the tear-off badge month abbreviation (`JAN`), large day number (`24`), and month/year heading (`Jan 2011`).
- IDs 4–10 are the seven weekday labels. Their M10 control names and R10 values establish the original left-to-right order as Sunday, Monday, Tuesday, Wednesday, Thursday, Friday, Saturday.
- The badge uses `Droid Sans14BA` and `Droid Sans43BA`; the month heading uses `Droid Sans24A`; weekday labels use `Droid Sans18A`.

CI now verifies both the 126 month-cell bindings and these 10 header bindings against the original sidecars.

## Additional reference-ROM cross-check

A public decompilation of HTC Calendar package `com.htc.htccalendarwidgets` from a Sense ROM was located in [Chairshot215/Harmonia_Evo_V_Decompiled](https://github.com/Chairshot215/Harmonia_Evo_V_Decompiled), commit `a974a385cf318e241b507aeb261a44f9adc90618`. Its manifest identifies version `3.8.2213362932.352617`, while the supplied original APK is `3.0.2118332464.140764`; therefore this is a cross-version reference only.

A CI comparison downloaded the public ROM's 14 M10/R10 scene and sidecar files and compared SHA-256 hashes against the byte-for-byte extraction from the supplied APK:

- Exact byte matches: `Calendar_4x4_ListItem.m10`, `Agenda_Header_ListItem.r10`, `Agenda_ListItem.r10`, and `Calendar_Grid_ListItem.r10`.
- The other 10 files differ. In particular, the main `Calendar_4x4_ListItem.m10` is identical (853,920 bytes), but its `.r10` sidecar differs.
- The generated CI artifact `HTC-Calendar-reference-M10-comparison` contains the full sizes and SHA-256 comparison table.

This provides a second byte-identical copy of one major scene and some sidecars, but it does not decode the scene graph, resolve the different sidecar, or supply a usable parser. The different files must not be replaced with the public ROM's variants.

The same decompiled package's `Components.smali` also lists the style-1 scene object names: the header button/title/month labels, a month Fusion list, seven weekday labels, and 42 repeated `Calendar_Item_01`–`Calendar_Item_42` items. Each grid item exposes a date label, date button, today image, and event indicator. This is a useful object-name cross-check, not a source of object bounds or transforms.

