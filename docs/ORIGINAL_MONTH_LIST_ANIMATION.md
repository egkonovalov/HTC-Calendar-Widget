# Original HTC month-list animation restoration

## Source scene

The motion belongs to `TBListItem_Calendar_month` in
`Calendar_4x4_ListItem.m10`. Its child `ListItemAnimations_month` owns the
42 date-cell controls. The original marker table defines:

| Marker | Frame | Meaning |
|---|---:|---|
| `offscreen_first` | 0 | list item enters from the first off-screen position |
| `onscreen_first` | 10 | list item reaches its on-screen position |
| `offscreen_last` | 20 | list item exits to the last off-screen position |

## Decoded transform

The animated property is `Position`, with 21 dense source samples. X remains
227.5 and Z remains 0. Y moves from -377.5 at frame 0, through 247.5 at frame
10, to 871.5 at frame 20. The final keyframe has a 480-frame span, so the
timeline holds that last value through frame 500.

The Android implementation stores the original Y samples in
`OriginalMonthListAnimation`. The widget transition renderer uses the
on-screen marker (frame 10) as its rest position and plays the source curve
toward frame 0 or frame 20. The adjacent month enters from the opposite side
while the current month leaves. This reproduces the original vertical
virtualized-list motion; it is not a 3D leaf curl.

## Limits

The original Fusion list's gesture physics and native event timing are not
fully available. The Android widget uses the decoded M10 path and a short
RemoteViews frame sequence. The frame cadence is an Android compatibility
choice; it is not claimed to be the original Fusion frame rate.
