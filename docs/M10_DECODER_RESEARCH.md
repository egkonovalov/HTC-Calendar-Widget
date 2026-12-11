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
