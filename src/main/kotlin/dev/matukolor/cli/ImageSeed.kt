package dev.matukolor.cli

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.max
import kotlin.math.roundToInt

fun imageSeedColor(path: Path, fallbackColor: Color): Color {
    require(Files.isRegularFile(path)) { "Image file does not exist: $path" }
    val source = ImageIO.read(path.toFile())
        ?: throw IllegalArgumentException("Unsupported or unreadable image: $path")
    val scale = minOf(1.0, 256.0 / max(source.width, source.height))
    val width = (source.width * scale).roundToInt().coerceAtLeast(1)
    val height = (source.height * scale).roundToInt().coerceAtLeast(1)
    val sampled = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val graphics: Graphics2D = sampled.createGraphics()
    try {
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        graphics.drawImage(source, 0, 0, width, height, null)
    } finally {
        graphics.dispose()
    }

    val quantized = QuantizerCelebi.quantize(
        sampled.getRGB(0, 0, width, height, null, 0, width),
        128,
    )
    val seed = Score.score(
        colorsToPopulation = quantized,
        desired = 1,
        fallbackColorArgb = fallbackColor.toArgb(),
        filter = true,
    ).first()
    return Color(seed)
}
