# Matukolor

A Kotlin/JVM wallpaper and color palette CLI powered by the MaterialKolor library.

## Requirements

- JDK 17+
- Gradle 8.14.3+

## Build and run

```sh
./gradlew installDist
build/install/matukolor/bin/matukolor --help
```

By default, Matukolor reads `~/.config/matugen/config.toml` and renders its configured templates.
This intentionally lets an existing Matugen setup be used as a compatibility check.

```sh
matukolor image ~/Pictures/wallpaper.jpg \
  --type scheme-expressive \
  --spec-version 2026 \
  --mode dark

matukolor color hex '#6750a4' \
  --type scheme-tonal-spot \
  --spec-version 2021 \
  --json
```

`--type` accepts every style exposed by `PaletteStyle.KnownStyles` in MaterialKolor:
`tonal-spot`, `neutral`, `vibrant`, `expressive`, `rainbow`, `fruit-salad`,
`monochrome`, `fidelity`, `content`, and `cmf`. `cmf` follows MaterialKolor's
2026-only behavior.

The CLI accepts Matugen's `--spec-version` values `2021`, `2025`, and `2026`.
The generated template context includes light, dark, and selected default role colors,
palette tones, `mode`, `is_dark_mode`, `scheme`, and `image`.
`spec_version` is the requested version; `effective_spec_version` reports the
version MaterialKolor actually applied (some styles have spec-specific behavior).

`--mode smart` currently selects dark as the default; both light and dark colors
are still included in the template context. Use `--mode light` or `--mode dark`
to select the default explicitly.

The supported template expressions and filters cover the templates in the current
`~/.config/matugen/config.toml`: `{{ ... }}`, `to_color`, `blend`, `lightness`,
and `auto_lightness`. Unsupported filters and missing variables fail with a
template-specific error instead of being silently left in the output.
