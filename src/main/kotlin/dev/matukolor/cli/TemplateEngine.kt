package dev.matukolor.cli

import androidx.compose.ui.graphics.Color
import com.materialkolor.ktx.blend
import java.util.Locale

class TemplateException(message: String) : IllegalArgumentException(message)

object TemplateEngine {
    private val expression = Regex("\\{\\{(.*?)}}", setOf(RegexOption.DOT_MATCHES_ALL))

    fun render(source: String, context: Map<String, Any?>, sourceName: String): String {
        val result = StringBuilder(source.length)
        var cursor = 0
        for (match in expression.findAll(source)) {
            result.append(source, cursor, match.range.first)
            val rendered = try {
                evaluate(match.groupValues[1].trim(), context)
            } catch (error: IllegalArgumentException) {
                throw TemplateException("$sourceName: ${error.message}")
            }
            result.append(stringify(rendered))
            cursor = match.range.last + 1
        }
        if (source.indexOf("{{", cursor) >= 0) {
            throw TemplateException("$sourceName: unterminated template expression")
        }
        result.append(source, cursor, source.length)
        return result.toString()
    }

    private fun evaluate(expression: String, context: Map<String, Any?>): Any? {
        val stages = splitOutsideQuotes(expression, '|')
        var value: Any? = resolve(stages.first().trim(), context)
        for (stage in stages.drop(1)) {
            val filter = stage.trim()
            val separator = filter.indexOf(':')
            val name = (if (separator < 0) filter else filter.substring(0, separator)).trim()
            val arguments = if (separator < 0) {
                emptyList()
            } else {
                splitOutsideQuotes(filter.substring(separator + 1), ',').map(::parseArgument)
            }
            value = applyFilter(name, value, arguments)
        }
        return value
    }

    private fun resolve(path: String, context: Map<String, Any?>): Any? {
        var current: Any? = context
        for (part in path.split('.')) {
            current = (current as? Map<*, *>)?.get(part)
                ?: throw IllegalArgumentException("unknown template variable '$path'")
        }
        return current
    }

    private fun applyFilter(name: String, input: Any?, arguments: List<Any?>): Any? =
        when (name) {
            "to_color" -> {
                require(arguments.isEmpty()) { "to_color takes no arguments" }
                asColor(input)
            }
            "blend" -> {
                require(arguments.size == 2) { "blend expects a color and a proportion" }
                val proportion = (arguments[1] as? Number)?.toFloat()
                    ?: throw IllegalArgumentException("blend proportion must be a number")
                require(proportion in 0f..1f) { "blend proportion must be between 0 and 1" }
                asColor(input).blend(asColor(arguments[0]), proportion)
            }
            "lightness" -> {
                require(arguments.size == 1) { "lightness expects a value between 0 and 1" }
                val lightness = (arguments[0] as? Number)?.toDouble()
                    ?: throw IllegalArgumentException("lightness value must be a number")
                require(lightness in 0.0..1.0) { "lightness value must be between 0 and 1" }
                setHslLightness(asColor(input), lightness)
            }
            "auto_lightness" -> {
                require(arguments.size == 1) { "auto_lightness expects a signed percentage" }
                val adjustment = (arguments[0] as? Number)?.toDouble()
                    ?: throw IllegalArgumentException("auto_lightness value must be a number")
                val hsl = toHsl(asColor(input))
                setHslLightness(asColor(input), (hsl.third + adjustment / 100.0).coerceIn(0.0, 1.0))
            }
            else -> throw IllegalArgumentException("unsupported template filter '$name'")
        }

    private fun asColor(value: Any?): Color =
        when (value) {
            is Color -> value
            is String -> parseColor(value)
            else -> throw IllegalArgumentException("expected a color, got '$value'")
        }

    private fun parseArgument(argument: String): Any {
        val trimmed = argument.trim()
        if (trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"') {
            return trimmed.substring(1, trimmed.length - 1)
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }
        return trimmed.toDoubleOrNull()
            ?: throw IllegalArgumentException("invalid filter argument '$trimmed'")
    }

    private fun splitOutsideQuotes(value: String, separator: Char): List<String> {
        val pieces = mutableListOf<String>()
        var quoted = false
        var escaped = false
        var start = 0
        for (index in value.indices) {
            val character = value[index]
            if (escaped) {
                escaped = false
            } else if (character == '\\' && quoted) {
                escaped = true
            } else if (character == '"') {
                quoted = !quoted
            } else if (character == separator && !quoted) {
                pieces += value.substring(start, index)
                start = index + 1
            }
        }
        if (quoted) throw IllegalArgumentException("unterminated quoted filter argument")
        pieces += value.substring(start)
        return pieces
    }

    private fun stringify(value: Any?): String =
        when (value) {
            null -> ""
            is Color -> colorFormats(value).getValue("hex").toString()
            is Double -> "%.4f".format(Locale.ROOT, value).trimEnd('0').trimEnd('.')
            else -> value.toString()
        }

    private fun setHslLightness(color: Color, lightness: Double): Color {
        val (hue, saturation, _) = toHsl(color)
        val chroma = (1.0 - kotlin.math.abs(2.0 * lightness - 1.0)) * saturation
        val section = hue / 60.0
        val secondary = chroma * (1.0 - kotlin.math.abs(section % 2.0 - 1.0))
        val (red, green, blue) = when (section.toInt()) {
            0 -> Triple(chroma, secondary, 0.0)
            1 -> Triple(secondary, chroma, 0.0)
            2 -> Triple(0.0, chroma, secondary)
            3 -> Triple(0.0, secondary, chroma)
            4 -> Triple(secondary, 0.0, chroma)
            else -> Triple(chroma, 0.0, secondary)
        }
        val match = lightness - chroma / 2.0
        return Color(
            red = (red + match).toFloat(),
            green = (green + match).toFloat(),
            blue = (blue + match).toFloat(),
            alpha = color.alpha,
        )
    }

    private fun toHsl(color: Color): Triple<Double, Double, Double> {
        val red = color.red.toDouble()
        val green = color.green.toDouble()
        val blue = color.blue.toDouble()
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
}
