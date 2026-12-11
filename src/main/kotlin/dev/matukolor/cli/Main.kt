package dev.matukolor.cli

import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

private const val FALLBACK_COLOR = "#6750a4"
private const val DEFAULT_CONFIG = "~/.config/matugen/config.toml"

private sealed interface Source {
    data class ColorInput(val color: Color) : Source
    data class ImageInput(val path: Path) : Source
}

private data class CliOptions(
    val source: Source,
    val style: PaletteStyle,
    val specVersion: ColorSpec.SpecVersion,
    val mode: String,
    val contrastLevel: Double,
    val configPath: Path,
    val configPathExplicit: Boolean,
    val prefix: Path?,
    val fallbackColor: Color,
    val outputJson: Boolean,
    val dryRun: Boolean,
    val isAmoled: Boolean,
)

private class CliException(message: String) : IllegalArgumentException(message)

fun main(args: Array<String>) {
    if (args.isEmpty() || args.any { it == "--help" || it == "-h" }) {
        printUsage()
        return
    }

    try {
        run(parseOptions(args))
    } catch (error: CliException) {
        System.err.println("matukolor: ${error.message}")
        exitProcess(2)
    } catch (error: IllegalArgumentException) {
        System.err.println("matukolor: ${error.message}")
        exitProcess(2)
    }
}

private fun run(options: CliOptions) {
    val source = when (val input = options.source) {
        is Source.ColorInput -> input.color
        is Source.ImageInput -> imageSeedColor(input.path, options.fallbackColor)
    }
    val imagePath = (options.source as? Source.ImageInput)?.path?.toAbsolutePath()?.toString()
    val context = createTemplateContext(
        PaletteRequest(
            seedColor = source,
            style = options.style,
            specVersion = options.specVersion,
            defaultMode = options.mode,
            contrastLevel = options.contrastLevel,
            imagePath = imagePath,
            isAmoled = options.isAmoled,
        ),
    )

    if (options.outputJson) {
        println(Json { prettyPrint = true }.encodeToString(JsonElement.serializer(), context.toJson()))
        return
    }

    if (options.configPathExplicit && !Files.isRegularFile(options.configPath)) {
        throw CliException("Config file does not exist: ${options.configPath}")
    }
    val templates = if (Files.isRegularFile(options.configPath)) {
        loadTemplates(options.configPath)
    } else {
        emptyList()
    }
    if (templates.isEmpty()) {
        println(Json { prettyPrint = true }.encodeToString(JsonElement.serializer(), context.toJson()))
        return
    }

    val destinations = templates.map { template ->
        template to (options.prefix?.let { prefixedOutput(it, template.outputPath) } ?: template.outputPath)
    }
    if (options.dryRun) {
        destinations.forEach { (template, output) ->
            println("${template.name}: ${template.inputPath} -> $output")
        }
        return
    }

    destinations.forEach { (template, output) ->
        require(Files.isRegularFile(template.inputPath)) {
            "Template '${template.name}' does not exist: ${template.inputPath}"
        }
        val rendered = TemplateEngine.render(
            source = Files.readString(template.inputPath),
            context = context,
            sourceName = template.inputPath.toString(),
        )
        output.parent?.let { Files.createDirectories(it) }
        Files.writeString(output, rendered)
    }
    println("Rendered ${destinations.size} templates using ${options.style.name} (${options.specVersion.name}).")
}

private fun prefixedOutput(prefix: Path, output: Path): Path {
    val relative = if (output.isAbsolute) output.root.relativize(output) else output
    return prefix.resolve(relative).normalize()
}

private fun parseOptions(args: Array<String>): CliOptions {
    var index = 0
    val source: Source = when (args[index++].lowercase()) {
        "color" -> {
            if (index < args.size && args[index].equals("hex", ignoreCase = true)) index++
            if (index >= args.size || args[index].startsWith("--")) {
                throw CliException("color expects a hex value")
            }
            Source.ColorInput(parseColor(args[index++]))
        }
        "image" -> {
            if (index >= args.size || args[index].startsWith("--")) {
                throw CliException("image expects a file path")
            }
            Source.ImageInput(expandPath(args[index++].removeSurrounding("\"", "\"")))
        }
        else -> throw CliException("expected 'image' or 'color' command")
    }

    var style: PaletteStyle = PaletteStyle.TonalSpot
    var specVersion = ColorSpec.SpecVersion.SPEC_2025
    var mode = "dark"
    var contrast = 0.0
    var configPath = expandPath(DEFAULT_CONFIG)
    var configPathExplicit = false
    var prefix: Path? = null
    var fallbackColor = parseColor(FALLBACK_COLOR)
    var outputJson = false
    var dryRun = false
    var isAmoled = false

    while (index < args.size) {
        val option = args[index++]
        when (option) {
            "--type", "--style" -> style = parseStyle(readValue(option, args, index).also { index++ })
            "--spec-version" -> specVersion = parseSpecVersion(readValue(option, args, index).also { index++ })
            "--mode" -> mode = parseMode(readValue(option, args, index).also { index++ })
            "--contrast" -> {
                contrast = readValue(option, args, index).also { index++ }.toDoubleOrNull()
                    ?: throw CliException("--contrast expects a number from -1 to 1")
                if (contrast !in -1.0..1.0) throw CliException("--contrast must be between -1 and 1")
            }
            "--config" -> {
                configPath = expandPath(readValue(option, args, index).also { index++ })
                configPathExplicit = true
            }
            "--prefix" -> prefix = expandPath(readValue(option, args, index).also { index++ })
            "--fallback-color" -> fallbackColor = parseColor(readValue(option, args, index).also { index++ })
            "--json", "-j" -> outputJson = true
            "--dry-run" -> dryRun = true
            "--amoled" -> isAmoled = true
            else -> throw CliException("unknown option '$option'")
        }
    }

    return CliOptions(
        source = source,
        style = style,
        specVersion = specVersion,
        mode = mode,
        contrastLevel = contrast,
        configPath = configPath,
        configPathExplicit = configPathExplicit,
        prefix = prefix,
        fallbackColor = fallbackColor,
        outputJson = outputJson,
        dryRun = dryRun,
        isAmoled = isAmoled,
    )
}

private fun parseStyle(input: String): PaletteStyle {
    val requested = input.removePrefix("scheme-").filter(Char::isLetterOrDigit)
    return PaletteStyle.KnownStyles.firstOrNull { style ->
        style.name.filter(Char::isLetterOrDigit).equals(requested, ignoreCase = true)
    } ?: throw CliException(
        "unknown style '$input'; available styles: ${PaletteStyle.KnownStyles.joinToString { it.name }}",
    )
}

private fun parseSpecVersion(input: String): ColorSpec.SpecVersion =
    when (input.removePrefix("SPEC_").removePrefix("spec-").removePrefix("spec")) {
        "2021" -> ColorSpec.SpecVersion.SPEC_2021
        "2025" -> ColorSpec.SpecVersion.SPEC_2025
        "2026" -> ColorSpec.SpecVersion.SPEC_2026
        else -> throw CliException("--spec-version must be 2021, 2025, or 2026")
    }

private fun parseMode(input: String): String =
    when (input.lowercase()) {
        "dark" -> "dark"
        "light" -> "light"
        "smart" -> "dark"
        else -> throw CliException("--mode must be dark, light, or smart")
    }

private fun readValue(option: String, args: Array<String>, index: Int): String {
    if (index >= args.size || args[index].startsWith("--")) {
        throw CliException("$option expects a value")
    }
    return args[index].removeSurrounding("\"", "\"")
}

private fun Map<String, Any?>.toJson(): JsonObject =
    JsonObject(mapValues { (_, value) -> value.toJsonElement() })

private fun Any?.toJsonElement(): JsonElement =
    when (this) {
        null -> JsonNull
        is Map<*, *> -> JsonObject(
            entries.associate { (key, value) -> key.toString() to value.toJsonElement() },
        )
        is Iterable<*> -> JsonArray(map { it.toJsonElement() })
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        else -> JsonPrimitive(toString())
    }

private fun printUsage() {
    println(
        """
        Usage:
          matukolor image <PATH> [OPTIONS]
          matukolor color [hex] <COLOR> [OPTIONS]

        Options:
          --type, --style <NAME>     MaterialKolor style (all PaletteStyle.KnownStyles)
          --spec-version <YEAR>      2021, 2025, or 2026 (default: 2025)
          --mode <dark|light|smart>  Default color mode (default: dark)
          --contrast <VALUE>        Contrast from -1 to 1 (default: 0)
          --config <PATH>            Matugen TOML config (default: ~/.config/matugen/config.toml)
          --prefix <PATH>            Prefix output paths; useful for safe template testing
          --fallback-color <COLOR>   Fallback image seed (default: $FALLBACK_COLOR)
          --amoled                   Use pure black dark surfaces
          --json                     Write the generated context as JSON to stdout
          --dry-run                  List template outputs without writing files
          -h, --help                 Show this help
        """.trimIndent(),
    )
}
