package dev.bifrost.app

import dev.bifrost.core.isWindows
import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage

fun installTray(onClick: (Int) -> Unit) {
    val icon = TrayIcon(rainbowImage(), "Bifrost")
    icon.isImageAutoSize = isWindows
    icon.addMouseListener(object : MouseAdapter() {
        override fun mousePressed(event: MouseEvent) = onClick(event.xOnScreen)
    })
    SystemTray.getSystemTray().add(icon)
}

private fun rainbowImage() = BufferedImage(36, 36, BufferedImage.TYPE_INT_ARGB).apply {
    createGraphics().run {
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        color = Color(0xBEAEFF)
        stroke = BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        listOf(4, 9, 14).forEach { inset ->
            val width = 36 - inset * 2
            drawArc(inset, inset + 3, width, width, 0, 180)
            drawLine(inset, 21, inset, 29)
            drawLine(36 - inset, 21, 36 - inset, 29)
        }
        dispose()
    }
}
