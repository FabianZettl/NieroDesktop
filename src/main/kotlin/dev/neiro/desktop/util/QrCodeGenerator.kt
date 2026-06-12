package dev.neiro.desktop.util

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import qrcode.QRCode
import java.awt.image.BufferedImage

fun generateQrBitmap(content: String, size: Int = 300): ImageBitmap {
    val qrBytes = QRCode.ofSquares()
        .withSize(10)
        .build(content)
        .renderToBytes()

    // qrcode-kotlin returns PNG bytes — decode to BufferedImage
    val inputStream = qrBytes.inputStream()
    val buffered = javax.imageio.ImageIO.read(inputStream)

    // Scale to desired size
    val scaled = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = scaled.createGraphics()
    g.drawImage(buffered, 0, 0, size, size, null)
    g.dispose()

    return scaled.toComposeImageBitmap()
}
