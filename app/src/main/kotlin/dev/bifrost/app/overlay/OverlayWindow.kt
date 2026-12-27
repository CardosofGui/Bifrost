package dev.bifrost.app.overlay

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.IntSize
import dev.bifrost.app.platform.Selection
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
import kotlin.math.ceil

private const val GAP = 8

fun placeNear(anchor: Rectangle, size: Dimension, screen: Rectangle): Point {
    val below = anchor.y + anchor.height + GAP
    val above = anchor.y - size.height - GAP
    val y = if (below + size.height <= screen.y + screen.height) below else above
    return Point(
        anchor.x.coerceIn(screen.x, maxOf(screen.x, screen.x + screen.width - size.width)),
        y.coerceIn(screen.y, maxOf(screen.y, screen.y + screen.height - size.height)),
    )
}

fun usableScreenAt(point: Point): Rectangle {
    val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val configuration = environment.screenDevices.map { it.defaultConfiguration }.firstOrNull { it.bounds.contains(point) }
        ?: environment.defaultScreenDevice.defaultConfiguration
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration)
    val bounds = configuration.bounds
    return Rectangle(
        bounds.x + insets.left,
        bounds.y + insets.top,
        bounds.width - insets.left - insets.right,
        bounds.height - insets.top - insets.bottom,
    )
}

class OverlayWindow {
    val window = ComposeWindow().apply {
        type = Window.Type.POPUP
        isUndecorated = true
        isTransparent = true
        isAlwaysOnTop = true
        isResizable = false
        focusableWindowState = false
        isAutoRequestFocus = false
        setSize(460, 60)
    }
    private var anchor = Rectangle(-10_000, -10_000, 0, 0)

    fun preload() {
        window.setLocation(-10_000, -10_000)
        window.isVisible = true
    }

    fun showAt(selection: Selection) {
        anchor = Rectangle(selection.x.toInt(), selection.y.toInt(), selection.width.toInt(), selection.height.toInt())
        reposition()
        window.isVisible = true
    }

    fun fit(content: IntSize) {
        val scale = window.graphicsConfiguration.defaultTransform.scaleX
        window.setSize(ceil(content.width / scale).toInt(), ceil(content.height / scale).toInt())
        reposition()
    }

    fun hide() {
        window.isVisible = false
    }

    private fun reposition() {
        window.location = placeNear(anchor, window.size, usableScreenAt(anchor.location))
    }
}
