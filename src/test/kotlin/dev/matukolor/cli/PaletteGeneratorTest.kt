package dev.matukolor.cli

import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PaletteGeneratorTest {
    @Test
    fun everyMaterialKolorStyleWorksWithAllRequestedSpecs() {
        val specs = listOf(
            ColorSpec.SpecVersion.SPEC_2021,
            ColorSpec.SpecVersion.SPEC_2025,
            ColorSpec.SpecVersion.SPEC_2026,
        )
        val styles = PaletteStyle.KnownStyles

        assertTrue(styles.size >= 10)
        for (style in styles) {
            for (spec in specs) {
                val context = createTemplateContext(
                    PaletteRequest(
                        seedColor = parseColor("#6750a4"),
                        style = style,
                        specVersion = spec,
                        defaultMode = "dark",
                        contrastLevel = 0.0,
                        imagePath = null,
                    ),
                )
                val colors = context["colors"] as Map<*, *>
                assertEquals(50, colors.size)
                assertNotNull(colors["primary"])
                assertEquals(spec.name.removePrefix("SPEC_"), context["spec_version"])
                assertNotNull(context["effective_spec_version"])
            }
        }
    }

    @Test
    fun matugenTemplateExpressionsResolveAndUseMaterialKolorBlend() {
        val context = mapOf(
            "colors" to mapOf(
                "primary" to mapOf(
                    "default" to mapOf("hex" to "#6750a4"),
                ),
            ),
        )

        val rendered = TemplateEngine.render(
            """{{ colors.primary.default.hex | to_color | blend: "#ff0000", 0.5 }}""",
            context,
            "sample",
        )

        assertTrue(rendered.matches(Regex("#[0-9a-f]{6}")))
    }
}
