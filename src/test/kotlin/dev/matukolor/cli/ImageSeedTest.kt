package dev.matukolor.cli

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertNotEquals

class ImageSeedTest {
    @Test
    fun extractsSeedThroughMaterialKolorImageHelper() {
        val image = BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until image.height) {
            for (x in 0 until image.width) image.setRGB(x, y, 0xFFE53935.toInt())
        }
        val path = Files.createTempFile("matukolor-seed", ".png")
        try {
            ImageIO.write(image, "png", path.toFile())
            val seed = imageSeedColor(path, Color.Black)
            assertNotEquals(Color.Black.toArgb(), seed.toArgb())
        } finally {
            Files.deleteIfExists(path)
        }
    }
}
