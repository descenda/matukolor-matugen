package dev.matukolor.cli

import org.tomlj.Toml
import java.nio.file.Files
import java.nio.file.Path

data class TemplateOutput(
    val name: String,
    val inputPath: Path,
    val outputPath: Path,
)

fun loadTemplates(configPath: Path): List<TemplateOutput> {
    require(Files.isRegularFile(configPath)) { "Config file does not exist: $configPath" }
    val parsed = Toml.parse(Files.readString(configPath))
    if (parsed.hasErrors()) {
        throw IllegalArgumentException(
            "Invalid TOML in $configPath:\n${parsed.errors().joinToString("\n")}",
        )
    }

    val templates = parsed.getTable("templates") ?: return emptyList()
    return templates.keySet().sorted().mapNotNull { name ->
        val table = templates.getTable(name)
            ?: throw IllegalArgumentException("Template '$name' in $configPath must be a table")
        if (table.getString("pre_hook") != null || table.getString("post_hook") != null) {
            throw IllegalArgumentException("Template hooks are not supported (template '$name')")
        }
        val input = table.getString("input_path")
            ?: throw IllegalArgumentException("Template '$name' has no input_path")
        val output = table.getString("output_path") ?: return@mapNotNull null
        TemplateOutput(name, expandPath(input), expandPath(output))
    }
}

fun expandPath(value: String): Path {
    val home = System.getProperty("user.home")
    val expanded = when {
        value == "~" -> home
        value.startsWith("~/") -> "$home/${value.drop(2)}"
        value.startsWith("\$HOME/") -> "$home/${value.drop(6)}"
        else -> value
    }
    return Path.of(expanded).normalize()
}
