> **УСТАРЕЛО: блокер снят.** Для M10 v14 восстановлен tag-first формат записей, рекурсивное дерево и частично пакеты свойств/трансформации. Актуальные результаты: `analysis/HTC-M10-V14-RECORD-TREE-RECOVERY.md` и `analysis/HTC-M10-V14-PROPERTY-BAG-RECOVERY.md`. Этот документ оставлен как историческая запись первоначального тупика; его выводы не описывают текущее состояние.

# HTC M10 v14 format: decoder compatibility finding

## Result of applying the current decoder to the original APK assets

The current structural/keyframe decoder was applied in GitHub Actions to the original extracted HTC assets:

- `clock_weather_half.m10` (392,932 bytes)
- `clock_weather_small.m10`
- `weather_scene.m10` (156,104 bytes)
- `weather_full.m10`

The run stopped before keyframe extraction. This is a useful compatibility finding, not a successful decode.

## Exact incompatibility

The current parser in `tools/decode_m10_transform_properties.py` expects the legacy header:

- magic `!01m`
- version `2`
- root payload length in the following word, matching `file_size - 16`

The original APK assets instead begin:

```text
21 30 31 6d  0e 00 00 00  01 00 00 00  01 ed 5f 00
```

For `clock_weather_half.m10` this is:

- magic: `!01m`
- version field: `14`
- next 32-bit field: `1`
- next 32-bit field: `0x005fed01`

The weather scene has the same first three fields and a different fourth field (`0x00261b41`). Therefore the parser's version-2/root-length assumption is not valid for these production assets.

## Consequence

No keyframe values, coordinates, or animation curves from these four original assets are claimed as decoded yet. The earlier parser tests only validated the legacy record dialect and synthetic keyframe payloads; they did not establish compatibility with this v14 production dialect.

## Next reverse-engineering task

Implement a separate v14 reader rather than weakening the v2 validation:

1. Map the v14 top-level header and root container.
2. Identify the v14 node/property record boundaries and nesting.
3. Reuse the existing property-name/hash and keyframe decoders only after extracting byte-exact property payloads.
4. Validate against all four original scenes and check that nested record boundaries consume each parent exactly.
5. Decode actual flip timelines and produce a per-control animation report.

The original bytes remain unchanged. The adapter and the phone's current configuration are untouched.
