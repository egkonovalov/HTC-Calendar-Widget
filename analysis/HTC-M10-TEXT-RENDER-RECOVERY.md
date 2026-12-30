# HTC M10 text rendering recovery

Date: 2026-12-30  
Branch: `port/new-desire-clock-weather`

## Native Text property registration

The ARM disassembly of `Text::RegisterProperties()` confirms these native
properties:

- `Size`
- `HorzAlignment`, `VertAlignment`
- `FontID`
- `LineHeight`
- `Ellipsis`
- `FadingDirection`, `FadingEdgeStrength`
- `Multiline`
- `Shadow`, `ShadowDirection`, `ShadowDistance`, `ShadowColor`,
  `ShadowOpacity`
- `StyleID`
- `LabelHeightMode`, `MaxLineCount`, `LineHeightMode`
- `EnableBackGround`

This confirms that the previous single-size/single-font Canvas text pass was
only a placeholder. The scene's FxTextLabel control also carries host-side
properties such as `Color`, font size, link styling, background, and
fade-on-change options. These values must be decoded with their exact wrapper
semantics; the raw wrapper word must not automatically be treated as a float
or enum.

The target scene's FontID payloads decode to resource identifiers such as
`Roboto20`, `Roboto22`, `Roboto26`, and `Roboto50`. The native
`FontLibrary::FindFont(FontIdAttributes const&)` compares a float font-size
field at `FontIdAttributes + 0x14`, alongside family and style flags. The
adapter now resolves the family prefix and numeric size suffix from each
FontID and uses that authored size in M10 local coordinates. The wrapper
style bits (values 1/2 in the target scene) remain unresolved and are not yet
mapped to bold/italic.

## Sprite material properties

`Sprite::RegisterSpriteProperties()` independently confirms:

- `Size`
- `DiffuseColor`
- `DiffuseMap`
- `BlendMode`
- `AntiAliased`
- `Vertices`

The decoder now maps the native `DiffuseColor` and `AntiAliased`
property IDs instead of leaving them in `unknown_properties`. It decodes
DiffuseColor's three float channels plus the alpha byte carried in the
property wrapper, and decodes AntiAliased from its boolean wrapper word. The
renderer applies per-sprite RGB tint, diffuse alpha, inherited opacity, and
the native bitmap-filtering flag. Target scenes do not serialize explicit
DiffuseMap or BlendMode overrides in the inspected sprite records, so the
default texture/blend path remains in use pending contrary scene evidence.

## Android text renderer change

`HtcM10CanvasRenderer.drawPerspectiveTextLabels()` now:

1. resolves each label through the complete parent hierarchy;
2. applies inherited position, pivot, scale, quaternion rotation, visibility,
   and opacity;
3. maps its local text bounds through the recovered HTC device camera;
4. clips the label quad against all six homogeneous frustum planes;
5. draws the glyphs through one projective homography so perspective is not
   replaced by an affine per-triangle approximation.

This removes the earlier XY-only label placement. The labels are still drawn
after the texture pass, and their native style flags, alignment, line layout,
and shadow settings are not yet fully ported. FontID family and numeric size
are now decoded and applied; style wrapper bits and exact native font metrics
remain compatibility gaps.

## Next steps

1. Decode `Text::FontID`, `Size`, alignment, line height and color values
   from the original serialized wrappers.
2. Recover the font resources and native font metrics/line layout.
3. Merge text and sprite drawables into a common layer/depth render queue so
   text is not unconditionally overlaid after all sprites.
4. Port shadow, multiline, ellipsis, background, and fade behavior only where
   the target clock/weather scenes actually use them.
