package dev.matukolor.cli

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.MaterialKolors
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.ktx.toDynamicScheme
import com.materialkolor.ktx.toneColor
import java.util.Locale

data class PaletteRequest(
    val seedColor: Color,
    val style: PaletteStyle,
    val specVersion: ColorSpec.SpecVersion,
    val defaultMode: String,
    val contrastLevel: Double,
    val imagePath: String?,
    val isAmoled: Boolean = false,
)

fun createTemplateContext(request: PaletteRequest): Map<String, Any?> {
    val dark = createScheme(request, isDark = true)
    val light = createScheme(request, isDark = false)
    val darkRoles = roleColors(dark, request.isAmoled)
    val lightRoles = roleColors(light, request.isAmoled)
    val selectedRoles = if (request.defaultMode == "light") lightRoles else darkRoles
    val darkPalettes = paletteColors(dark)
    val lightPalettes = paletteColors(light)
    val selectedPalettes = if (request.defaultMode == "light") lightPalettes else darkPalettes
    val colors = darkRoles.keys.associateWith { name ->
        mapOf(
            "dark" to colorFormats(darkRoles.getValue(name)),
            "light" to colorFormats(lightRoles.getValue(name)),
            "default" to colorFormats(selectedRoles.getValue(name)),
        )
    } + (
        "source_color" to mapOf(
            "dark" to colorFormats(request.seedColor),
            "light" to colorFormats(request.seedColor),
            "default" to colorFormats(request.seedColor),
        )
    )
    val palettes = darkPalettes.keys.associateWith { name ->
        mapOf(
            "dark" to darkPalettes.getValue(name),
            "light" to lightPalettes.getValue(name),
            "default" to selectedPalettes.getValue(name),
        )
    }

    return mapOf(
        "colors" to colors,
        "palettes" to palettes,
        "source_color" to mapOf(
            "dark" to colorFormats(request.seedColor),
            "light" to colorFormats(request.seedColor),
            "default" to colorFormats(request.seedColor),
        ),
        "is_dark_mode" to (request.defaultMode == "dark"),
        "mode" to if (request.defaultMode == "dark") "Dark" else "Light",
        "scheme" to "Scheme${request.style.name}",
        "image" to (request.imagePath ?: ""),
        "spec_version" to request.specVersion.name.removePrefix("SPEC_"),
        "effective_spec_version" to dark.specVersion.name.removePrefix("SPEC_"),
    )
}

private fun createScheme(request: PaletteRequest, isDark: Boolean): DynamicScheme =
    request.seedColor.toDynamicScheme(
        isDark = isDark,
        style = request.style,
        contrastLevel = request.contrastLevel,
        specVersion = request.specVersion,
    )

private fun roleColors(scheme: DynamicScheme, isAmoled: Boolean): Map<String, Color> {
    val colors = MaterialKolors(scheme, isAmoled = isAmoled)
    return linkedMapOf(
        "background" to colors.background(),
        "error" to colors.error(),
        "error_container" to colors.errorContainer(),
        "inverse_on_surface" to colors.inverseOnSurface(),
        "inverse_primary" to colors.inversePrimary(),
        "inverse_surface" to colors.inverseSurface(),
        "on_background" to colors.onBackground(),
        "on_error" to colors.onError(),
        "on_error_container" to colors.onErrorContainer(),
        "on_primary" to colors.onPrimary(),
        "on_primary_container" to colors.onPrimaryContainer(),
        "on_primary_fixed" to colors.onPrimaryFixed(),
        "on_primary_fixed_variant" to colors.onPrimaryFixedVariant(),
        "on_secondary" to colors.onSecondary(),
        "on_secondary_container" to colors.onSecondaryContainer(),
        "on_secondary_fixed" to colors.onSecondaryFixed(),
        "on_secondary_fixed_variant" to colors.onSecondaryFixedVariant(),
        "on_surface" to colors.onSurface(),
        "on_surface_variant" to colors.onSurfaceVariant(),
        "on_tertiary" to colors.onTertiary(),
        "on_tertiary_container" to colors.onTertiaryContainer(),
        "on_tertiary_fixed" to colors.onTertiaryFixed(),
        "on_tertiary_fixed_variant" to colors.onTertiaryFixedVariant(),
        "outline" to colors.outline(),
        "outline_variant" to colors.outlineVariant(),
        "primary" to colors.primary(),
        "primary_container" to colors.primaryContainer(),
        "primary_fixed" to colors.primaryFixed(),
        "primary_fixed_dim" to colors.primaryFixedDim(),
        "scrim" to colors.scrim(),
        "secondary" to colors.secondary(),
        "secondary_container" to colors.secondaryContainer(),
        "secondary_fixed" to colors.secondaryFixed(),
        "secondary_fixed_dim" to colors.secondaryFixedDim(),
        "shadow" to colors.shadow(),
        "surface" to colors.surface(),
        "surface_bright" to colors.surfaceBright(),
        "surface_container" to colors.surfaceContainer(),
        "surface_container_high" to colors.surfaceContainerHigh(),
        "surface_container_highest" to colors.surfaceContainerHighest(),
        "surface_container_low" to colors.surfaceContainerLow(),
        "surface_container_lowest" to colors.surfaceContainerLowest(),
        "surface_dim" to colors.surfaceDim(),
        "surface_tint" to colors.surfaceTint(),
        "surface_variant" to colors.surfaceVariant(),
        "tertiary" to colors.tertiary(),
        "tertiary_container" to colors.tertiaryContainer(),
        "tertiary_fixed" to colors.tertiaryFixed(),
        "tertiary_fixed_dim" to colors.tertiaryFixedDim(),
    )
}

private fun paletteColors(scheme: DynamicScheme): Map<String, Map<String, Any?>> =
    linkedMapOf(
        "primary" to scheme.primaryPalette,
        "secondary" to scheme.secondaryPalette,
        "tertiary" to scheme.tertiaryPalette,
        "neutral" to scheme.neutralPalette,
        "neutral_variant" to scheme.neutralVariantPalette,
        "error" to scheme.errorPalette,
    ).mapValues { (_, palette) ->
        (0..100 step 10).associate { tone ->
            "_$tone" to colorFormats(palette.toneColor(tone))
        }
    }

fun colorFormats(color: Color): Map<String, Any> {
    val argb = color.toArgb()
    val alpha = (argb ushr 24) and 0xFF
    val red = (argb ushr 16) and 0xFF
    val green = (argb ushr 8) and 0xFF
    val blue = argb and 0xFF
    val hex = "#%02x%02x%02x".format(Locale.ROOT, red, green, blue)
    val rgbaHex = "$hex%02x".format(Locale.ROOT, alpha)
    val hsl = rgbToHsl(red / 255.0, green / 255.0, blue / 255.0)

    return mapOf(
        "hex" to hex,
        "hex_stripped" to hex.drop(1),
        "hex_alpha" to rgbaHex,
        "hex_alpha_stripped" to rgbaHex.drop(1),
        "alpha_hex" to "#%08x".format(Locale.ROOT, argb.toLong() and 0xFFFFFFFFL),
        "alpha_hex_stripped" to "%08x".format(Locale.ROOT, argb.toLong() and 0xFFFFFFFFL),
        "red" to red,
        "green" to green,
        "blue" to blue,
        "alpha" to alpha / 255.0,
        "rgb" to "rgb($red, $green, $blue)",
        "rgba" to "rgba($red, $green, $blue, ${formatDecimal(alpha / 255.0)})",
        "hue" to formatDecimal(hsl.first),
        "saturation" to "${formatDecimal(hsl.second * 100)}%",
        "lightness" to "${formatDecimal(hsl.third * 100)}%",
        "hsl" to "hsl(${formatDecimal(hsl.first)}, ${formatDecimal(hsl.second * 100)}%, ${formatDecimal(hsl.third * 100)}%)",
    )
}

fun parseColor(value: String): Color {
    val digits = value.trim().removePrefix("#")
    val argb = when (digits.length) {
        3 -> {
            val expanded = digits.map { "$it$it" }.joinToString("")
            0xFF000000.toInt() or expanded.toInt(16)
        }
        6 -> 0xFF000000.toInt() or digits.toInt(16)
        8 -> digits.toLong(16).toInt()
        else -> throw IllegalArgumentException("Expected a #RGB, #RRGGBB, or #AARRGGBB color: $value")
    }
    return Color(argb)
}

private fun rgbToHsl(red: Double, green: Double, blue: Double): Triple<Double, Double, Double> {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val delta = max - min
    val lightness = (max + min) / 2.0
    if (delta == 0.0) return Triple(0.0, 0.0, lightness)

    val saturation = delta / (1.0 - kotlin.math.abs(2.0 * lightness - 1.0))
    val hue = when (max) {
        red -> ((green - blue) / delta) % 6.0
        green -> (blue - red) / delta + 2.0
        else -> (red - green) / delta + 4.0
    }.let { ((it * 60.0) + 360.0) % 360.0 }
    return Triple(hue, saturation, lightness)
}

private fun formatDecimal(value: Double): String =
    "%.1f".format(Locale.ROOT, value).trimEnd('0').trimEnd('.')
