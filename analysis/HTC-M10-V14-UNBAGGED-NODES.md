# HTC M10 v14 — unbagged scene nodes and render resources

## What the complete node decode shows

The v14 decoder now retains nodes with property wrappers even when they have no property bag. This was necessary: most of the visible scene composition is stored in these unbagged nodes.

| Scene | Decoded nodes | Property bags | Known classes | Unbagged nodes |
|---|---:|---:|---|---:|
| \`clock_weather_half.m10\` | 250 | 58 | 41 FxTimelineControl, 14 FxTextLabel, 2 FxHitbox, 1 FxSceneContainer | 192 |
| \`clock_weather_small.m10\` | 251 | 58 | 41 FxTimelineControl, 14 FxTextLabel, 2 FxHitbox, 1 FxSceneContainer | 193 |
| \`weather_scene.m10\` | 53 | 31 | 5 FxTimelineControl, 19 FxTextLabel, 1 FxButton, 1 FxHitbox, 5 FxSceneContainer | 22 |
| \`weather_full.m10\` | 13 | 5 | 1 FxTimelineControl, 1 FxHitbox, 3 FxSceneContainer | 8 |

## Clock composition

The clock scenes contain repeated unbagged nodes named \`0_top\` through \`9_top\`, plus bottom/top flip layers and other composition nodes. These nodes carry Position, Scale, Rotation, Opacity, Visible, Size and Vertices properties. The digits are therefore not a single pre-rendered clock bitmap: the original scene describes separate animated layers.

The same scenes also reference external image resources such as:

- \`clock_weather_am.pn\` and \`clock_weather_pm.pn\`
- \`clock_weather_panel.pn\` / \`clock_weather_panel_l.pn\` (half layout)
- \`clock_weather_panel_s.pn\` / \`clock_weather_panel_s_l.pn\` (small layout)
- \`icon_indicator_location_l.pn\` / \`icon_indicator_location.pn\`

Names such as \`botto\`, \`til\`, and \`to\` are preserved exactly as serialized. They appear truncated in the source property values; the decoder does not invent the missing suffix.

## Weather composition

\`weather_scene.m10\` contains five FxSceneContainer nodes and four forecast timeline controls, with portrait/landscape forecast panel resources \`Weather-P_4x4.pn\` and \`Weather-L-4x4.pn\`. It also references \`common_spinner.pn\` and \`weather_arrow_widget.pn\`.

\`weather_full.m10\` references \`common_footer_update.pn\`, \`common_footer_update_land.pn\`, and \`common_panel.9.pn\`; it is a separate full-weather layout rather than the clock widget's compact weather slot.


## Vertices format recovered

The 48-byte `Vertices` payload is now decoded. Across all four v14 scenes, every observed payload begins with marker `0x44b49a9e` and contains 11 finite float32 values. The consistent layout is four quad corners: three XYZ vertices followed by the final XY vertex, whose Z is zero in every checked sample.

This was validated on 365 nodes (180 half-clock, 180 small-clock, 2 full-weather, 3 forecast-weather). For example, a `9_top` digit layer describes the rectangle `(0,0)`, `(102,0)`, `(102,68)`, `(0,68)`; its Position is `(51,34)` and PivotPosition is `(-51,-34)`. The geometry therefore aligns with a 102×68 quad centered at the control position.

The v14 decoder now exports these four vertices as explicit coordinates in the Android scene JSON. The remaining rendering dependency is the external texture/resource lookup, not the quad geometry.

## Texture/resource boundary

A byte scan of the four v14 M10 files found no recognizable PNG or JPEG file headers. The scene nodes contain resource names and geometry/transform data, but the corresponding \`.pn\` / \`.png\` resources have not yet been located in the widget archive. This does not rule out proprietary compressed texture payloads; it means the ordinary PNG/JPEG extraction route has not found them.

The adapter now exports and packages these unbagged nodes in its normalized Android scene JSON. It must not attempt to draw them until the external texture mapping and the Vertices layout are understood.

## Next implementation gate

1. Locate the referenced texture resources in the HTC system resource package or another original HTC asset source.
2. Decode the Vertices/Size representation and map each image-like node to its texture.
3. Render a static clock/weather frame from the original hierarchy.
4. Only then implement the Flip/tilt/forecast marker playback and nested scene updates.
