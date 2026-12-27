package dev.bifrost.app

import dev.bifrost.app.overlay.placeNear
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

class PlacementTest {
    private val screen = Rectangle(0, 30, 1000, 700)
    private val size = Dimension(400, 200)

    @Test
    fun prefersBelowAndFlipsAboveNearTheBottom() {
        assertEquals(Point(100, 128), placeNear(Rectangle(100, 100, 50, 20), size, screen))
        assertEquals(Point(100, 442), placeNear(Rectangle(100, 650, 50, 20), size, screen))
    }

    @Test
    fun staysInsideTheScreen() {
        assertEquals(Point(600, 128), placeNear(Rectangle(950, 100, 50, 20), size, screen))
        assertEquals(Point(0, 30), placeNear(Rectangle(-50, 40, 5, 600), Dimension(1200, 900), screen))
    }
}
