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

The clock-scene FontID payloads include `Roboto18`, `Roboto20`,
`Roboto22`, `Roboto22B`, `Roboto26`, `Roboto40`, and `Roboto50`;
the weather scene also uses `HelveticaNeueLT Pro 35 Th140` and
`HelveticaNeueLT Pro 35 Th190`. The native
`FontLibrary::FindFont(FontIdAttributes const&)` compares a float font-size
field at `FontIdAttributes + 0x14`, alongside family and style flags. The
adapter resolves family and numeric size suffixes and now recognizes trailing
`B`/`I` style suffixes (including `Roboto22B`) when creating the Android
typeface. Android's `sans-serif` family is used for Roboto, and the HTC
`HelveticaNeueLT Pro 35 Th` family is mapped to `sans-serif-thin` as a
fallback: no TTF/OTF font files were found in the original clock/weather APKs
or the inspected HTC resource APK. This is a visual substitute, not the
original Helvetica font. The native FontIdAttributes style bits are still not
fully mapped.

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

This removes the earlier XY-only label placement. Text labels are now
interleaved with textured sprites at their authored M10 layer values: sprite
ranges are rendered up to each text layer, the labels at that layer are drawn,
and rendering continues with higher sprite layers. The original clock scene's
layer-500 information label therefore appears below layer-601 weather labels
and icons instead of being forced above every sprite. Same-layer text/sprite
depth ordering is still not a shared native depth-sort queue. FontID family,
numeric size, and explicit B/I suffixes are decoded and applied; native
FontIdAttributes style bits, exact font resources/metrics, alignment, and
line layout remain compatibility gaps.

The Android property model now also preserves each raw M10 `wrapper_word`
and `value_tag`, including for animated properties. This retains scalar and
enum-like text fields such as `HorzAlignment`, `VertAlignment`,
`LineHeight`, `Ellipsis`, and shadow settings even where their semantics
have not yet been decoded. No alignment behavior is inferred from those raw
values yet. JVM tests cover layer ordering (including the clock scene's
500/601 text layers) and hiding labels through visibility overrides.

The native `Text::GetPositionAdjustment` path confirms that vertical
positioning is derived from cached vertical-alignment state, the first-line
font metric, the layout height, and the `Ellipsis`/label-height modes. The
adapter now reads the serialized `VertAlignment` wrapper value and applies a
coarse top/center/bottom baseline offset (0/1/2) using Android font metrics.
This is a useful single-line approximation, not an exact port of the native
formula; Ellipsis, LabelHeightMode, and multiline layout still need to be
ported together.

## Next steps

1. Decode text `Size`, alignment, line height and color values from the
   original serialized wrappers, and map the remaining native style flags.
2. Recover the original font resources and native font metrics/line layout.
3. Extend the current layer-level interleaving into a shared depth-sort queue
   for text and sprites that occupy the same native layer.
4. Port shadow, multiline, ellipsis, background, and fade behavior only where
   the target clock/weather scenes actually use them.


## Conservative baseline correction fix (2026-12-31)

The Android adapter previously derived the native `fontCorrection` input to
`Text::GetPositionAdjustment` from `ShadowDistance != 0`. These are unrelated
properties: shadow displacement is not evidence that native font correction
is enabled. That coupling has been removed. Until the actual native state or
serialized flag is recovered, the adapter passes `false` and avoids an
unsupported baseline shift. A JVM regression test covers the conservative
center-alignment path. This is an accuracy fix, not a claim that the native
font-correction rule is fully ported.


## Typed FxTextLabel.Size extent recovery (2026-12-31)

The target clock scenes serialize the text-area horizontal extent in the last four bytes of the eight-byte raw Size property payload. The leading four bytes are the native type marker; the separate wrapper_word is not the extent. For example, 22474a0e00809043 decodes as little-endian IEEE-754 289.0, matching the 289-unit information-label extent in clock_weather_half.m10. 22474a0e0080a643 decodes as 333.0; 22474a0e00000000 is a zero extent and is retained as an unbounded/unknown case until native zero-width semantics are confirmed.

The Android renderer now extracts this typed extent from the raw payload and uses it as the local horizontal clip quad, while leaving glyph size and font metrics independent. This means overlong text is clipped to the authored area rather than scaling glyphs to fit. Tests cover a 289-unit payload and the zero-width case. This is only the text-area geometry step: native horizontal-alignment enum values, multiline wrapping, line-height, maximum line count, and ellipsis behavior are not yet implemented.


## Bounded multiline layout pass (2026-12-31)

The Canvas adapter now has a conservative bounded multiline path. It enables wrapping when the serialized Multiline scalar is non-zero, limits output using MaxLineCount, wraps at whitespace where possible, preserves explicit newlines, and hard-splits only an overlong token. When content exceeds the line cap, the final visible line is shortened with an end ellipsis. The projected clipping quad now uses the complete multi-line layout height rather than a one-line font box.

This remains an Android approximation: line advance currently comes from Android FontMetrics, not HTC's native LineHeight/LineHeightMode implementation. The exact semantics of the native Ellipsis selector, horizontal alignment values, and Multiline scalar are still not fully recovered. Tests cover bounded wrapping, line cap/ellipsis, and disabled multiline behavior. This pass should not be described as exact native layout parity.


## Unicode-safe wrapping correction (2026-12-31)

The bounded line wrapper now treats Android Paint's break count as UTF-16 code units and adjusts boundaries so a surrogate pair is never split across rendered lines. If the available width is narrower than one supplementary Unicode character, that complete code point is kept on the line rather than producing an empty-loop or malformed surrogate. A regression test covers a narrow-width emoji case. This is a renderer robustness correction; it does not resolve HTC's native line-height or alignment semantics.


## Correct typed-width byte order and test isolation (2026-12-31)

A CI run caught two issues in the first multiline implementation. First, the final four bytes of `FxTextLabel.Size` are serialized little-endian, so the decoder must reverse their byte order before interpreting the IEEE-754 float; the regression value `22474a0e00809043` now correctly resolves to 289. Second, Android `Paint`/`TextUtils` methods are not available in the plain JVM unit-test runtime. The line-layout algorithm is now separated behind a small text-metrics interface: production uses Android Paint, while tests use deterministic metrics without calling Android framework stubs. End ellipsis is produced by the same pure layout core. These changes fix decoding and testability; they do not claim native HTC line-height/alignment parity.


## Original M10 LineHeight recovery (2026-12-31)

The freshly uploaded CI forensic artifact contains the original `clock_weather_half.m10` and decoded property inventory. Across its clock/weather `FxTextLabel` controls, `LineHeight` is serialized in the wrapper word rather than in the `raw_hex` payload: `0x00000041` is integer 65. The same value is present in both landscape and portrait weather labels; several forecast labels explicitly carry zero. Native `Text::RegisterProperties()` places `LineHeight` at object offset `0x368`, immediately before `Ellipsis` at `0x370`. The adapter now decodes this integer through `propertyInt` and uses a positive authored value as the multiline baseline advance; zero falls back to font metrics. A regression test asserts the original 65-unit value. `LineHeightMode` values (1, 3, 4, 5) are retained separately and are not yet interpreted; the native layout engine combines line-height and mode during layout, so this is a measured partial port rather than full native parity. Horizontal alignment remains unresolved: original wrapper values decode as floats such as 0, 20, 26, 50 and must not be mapped to left/center/right without tracing the native layout consumer.


## Native vertical-position branch verified from libmode10.so (2026-12-31)

The disassembly of `fusion::mode10::Text::GetPositionAdjustment()` confirms the ellipsis contribution exactly: `Ellipsis == 1` uses factor 0.5, `Ellipsis == 2` uses factor 1.0, and all other values use factor 0.0; the final adjustment is `ceil(-layoutHeight * factor + firstLineAdjustment * (1-factor))`. The font-correction addition is guarded by an internal layout flag at object offset `0x45c` and the text object's font-correction state byte at `0x39c`; it is not guarded by `VertAlignment`. The adapter previously added an unnecessary `verticalAlignment == 1` condition. That condition has been removed; the existing `fontCorrection` flag remains false until native style/font-correction state is recovered. This makes the approximation follow the native branch structure without inventing a font-correction state. `LineHeightMode` is present in original M10 labels with wrapper values 1, 3, 4 and 5; its exact layout-worker semantics remain under investigation, so the adapter does not yet pretend those values are equivalent.
