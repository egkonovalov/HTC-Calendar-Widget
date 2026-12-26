# New Desire Launcher — HTC Calendar resource audit

Source APK: New Desire Launcher 0.1.23-ru_sign.apk
Decoded artifact: `new-desire-complete-decoded-resources`
Workflow run: [52017853185](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/52017853185)
Decoded inventory: 3,920 files (3,546 images, 124 XML, 250 other files).

## Confirmed widget-specific resources

The resource table exposes the `s3cal_*` family as drawable resources. These are the native HTC calendar widget layers, not arbitrary screenshots.

| Resource | Dimensions | Role |
|---|---:|---|
| `s3cal_icon.png` | 126×110 | HTC tear-off calendar page used in widget header |
| `s3cal_top.png` | 513×121 | 4×4 month widget header and weekday strip |
| `s3cal_panel.png` | 512×744 | Main dark month-grid panel |
| `s3cal_footer.png` | 513×16 | Bottom frame |
| `s3cal_hline.png` | 507×3 | Horizontal grid line |
| `s3cal_vline_77/150/223/296/368/440.png` | 3×624 each | Vertical grid lines at original column coordinates |
| `s3cal_today.png` | 69×102 | Selected/today cell plate |
| `s3cal_ind_green.png` | 20×20 | Green event indicator |
| `s3cal_ind_grey.png` | 20×20 | Grey event indicator |
| `s3cal4_base.png` | 519×135 | Compact 4×1 calendar/next-event base |

## Widget previews (reference only)

| Resource | Dimensions | Identifies |
|---|---:|---|
| `s3wp_htccalendarwidgets3d_monthview.png` | 513×761 | Original MonthViewWidget composition |
| `s3wp_htccalendarwidgets3d_agendalist.png` | 513×761 | Original AgendaListWidget composition |
| `s3wp_htccalendarwidgets3d_agendaview.png` | 519×135 | Original compact AgendaWidget composition |
| `wp_preview_calendar_monthview_full.png` | 284×449 | Separate launcher preview of month view |
| `wp_preview_calendar_agenda_full.png` | 284×449 | Separate launcher preview of agenda list |
| `wp_preview_calendar_quarter.jpg` | 320×88 | Separate launcher preview of compact agenda |

## Additional Calendar UI artwork

The generic `cal_*` family contains page icon, arrow, headers, footers, list backgrounds, separators and today markers. It belongs to the Calendar UI resource family and is kept distinct from the `s3cal_*` widget scene layers:

- `cal_icon.png` 172×172, `cal_next.png` 76×76
- `cal_header*.png` 136×132 (six material variants)
- `cal_sub_header*.png` 6×90 (six material variants)
- `cal_footer*.png` 128×36 (six material variants)
- `cal_panel*.png` 66×66 (six material variants)
- `cal_list*.png` 46×46 (six material variants)
- `cal_today.png` 144×128, `cal_indicator_today.png` and `cal_indicator_gray.png` 36×36
- `cal_divider*.png` 4×1

## Integration

The Android build now downloads the complete extraction and stages the original widget layer assets and all three widget preview images in `app/src/main/res/drawable-nodpi` under the `htc_new_desire_*` prefix. The month renderer still needs to be switched from its hand-drawn gradient/grid to these exact original layer textures; agenda renderers need the corresponding original header/list/compact assets wired into their RemoteViews.

## Remaining verification

- Map the three source preview layouts to the existing Android RemoteViews and confirm all original pixel geometry.
- Verify the exact text positions and date/event overlays from the source preview and scene data.
- Do not treat the preview PNGs as final widget assets; they are comparison references only.
