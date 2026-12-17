# Backdrop (vendored)

Liquid glass effects for Jetpack Compose, by Kyant. Apache License 2.0.

| Directory | Upstream | Tag | Commit |
|-----------|----------|-----|--------|
| `backdrop/` | https://github.com/Kyant0/AndroidLiquidGlass (`backdrop/src/main`) | `1.0.6` | `896a94a3ade1cc1a940b92365f942a34971fecda` |
| `shapes/` | https://github.com/Kyant0/Shapes (`shapes/src/commonMain`) | `1.2.0` | `acf86616d1f3e911e95e2e624cd86438c1426a17` |

Sources are copied unmodified. Soong builds them as `SettingsBackdrop`, which SystemUI uses too.
`-Xcontext-parameters` is required by `LayerRecorder.kt`.
