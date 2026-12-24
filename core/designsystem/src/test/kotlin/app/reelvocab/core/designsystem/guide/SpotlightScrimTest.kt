package app.reelvocab.core.designsystem.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightScrimTest {

    @Test
    fun `panels tile the area outside the cutout`() {
        val root = ScrimRect(0f, 0f, 1080f, 2400f)
        val hole = ScrimRect(400f, 1000f, 680f, 1280f)

        val rects = computeScrimRects(root, hole)

        assertEquals(root.area - hole.area, rects.totalArea(), 0.01f)
        assertEquals(0f, rects.overlapArea(), 0.01f)
        assertFalse(rects.covers(500f, 1100f))
        assertTrue(rects.covers(100f, 1100f))
        assertTrue(rects.covers(500f, 500f))
        assertTrue(rects.covers(500f, 1500f))
    }

    @Test
    fun `cutout at the top edge leaves no top panel`() {
        val root = ScrimRect(0f, 0f, 1080f, 2400f)
        val hole = ScrimRect(400f, -20f, 680f, 140f)

        val rects = computeScrimRects(root, hole)

        assertTrue(rects.top.isEmpty)
        assertEquals(0f, rects.top.height, 0.01f)
        assertFalse(rects.covers(500f, 60f))
        assertTrue(rects.covers(500f, 200f))
        assertTrue(rects.covers(200f, 60f))
    }

    @Test
    fun `cutout at the bottom edge and side edge leaves the matching panel empty`() {
        val root = ScrimRect(0f, 0f, 1080f, 2400f)
        val bottomHole = ScrimRect(300f, 2280f, 700f, 2420f)
        val bottomRects = computeScrimRects(root, bottomHole)
        assertTrue(bottomRects.bottom.isEmpty)
        assertTrue(bottomRects.top.height > 0f)
        assertTrue(bottomRects.left.width > 0f)
        assertTrue(bottomRects.right.width > 0f)

        val leftHole = ScrimRect(-20f, 600f, 120f, 900f)
        val leftRects = computeScrimRects(root, leftHole)
        assertTrue(leftRects.left.isEmpty)
        assertTrue(leftRects.right.width > 0f)
        assertTrue(leftRects.top.height > 0f)
        assertTrue(leftRects.bottom.height > 0f)
    }

    @Test
    fun `cutout at a corner leaves two zero sized panels and covers the rest`() {
        val root = ScrimRect(0f, 0f, 1080f, 2400f)
        val topLeftHole = ScrimRect(-8f, -8f, 120f, 120f)
        val topLeft = computeScrimRects(root, topLeftHole)

        assertTrue(topLeft.top.isEmpty)
        assertTrue(topLeft.left.isEmpty)
        assertEquals(root.area - ScrimRect(0f, 0f, 120f, 120f).area, topLeft.totalArea(), 0.01f)
        assertFalse(topLeft.covers(20f, 20f))
        assertTrue(topLeft.covers(150f, 20f))
        assertTrue(topLeft.covers(20f, 150f))

        val bottomRightHole = ScrimRect(960f, 2280f, 1088f, 2408f)
        val bottomRight = computeScrimRects(root, bottomRightHole)

        assertTrue(bottomRight.bottom.isEmpty)
        assertTrue(bottomRight.right.isEmpty)
        assertEquals(root.area - ScrimRect(960f, 2280f, 1080f, 2400f).area, bottomRight.totalArea(), 0.01f)
        assertFalse(bottomRight.covers(1050f, 2350f))
        assertTrue(bottomRight.covers(900f, 2350f))
        assertTrue(bottomRight.covers(1050f, 2200f))
    }

    @Test
    fun `font scale target and padding keep the panels around the cutout`() {
        val root = ScrimRect(0f, 0f, 1080f, 2400f)
        val scaledTarget = ScrimRect(900f, 90f, 1050f, 250f)
        val hole = scaledTarget.inflate(8f)

        val rects = computeScrimRects(root, hole)

        assertEquals(root.area - ScrimRect(892f, 82f, 1058f, 258f).area, rects.totalArea(), 0.01f)
        assertEquals(0f, rects.overlapArea(), 0.01f)
        assertFalse(rects.covers(975f, 170f))
        assertTrue(rects.covers(870f, 170f))
        assertTrue(rects.covers(975f, 60f))
    }

    @Test
    fun `landscape root keeps all four panels separate and closed`() {
        val root = ScrimRect(0f, 0f, 2400f, 1080f)
        val hole = ScrimRect(1200f, 200f, 1500f, 420f)

        val rects = computeScrimRects(root, hole)

        assertEquals(root.area - hole.area, rects.totalArea(), 0.01f)
        assertEquals(0f, rects.overlapArea(), 0.01f)
        assertTrue(rects.top.width > 0f && rects.bottom.width > 0f)
        assertTrue(rects.left.height > 0f && rects.right.height > 0f)
        assertFalse(rects.covers(1300f, 300f))
        assertTrue(rects.covers(1300f, 100f))
        assertTrue(rects.covers(1000f, 300f))
    }


    @Test
    fun `circle cutout uses the larger target side plus the extra radius`() {
        val target = ScrimRect(100f, 120f, 148f, 160f)

        val hole = cutoutBounds(
            target = target,
            shape = GuideTargetShape.Circle,
            roundedPadding = 8f,
            circleExtraRadius = 6f,
        )

        assertEquals(60f, hole.width, 0.01f)
        assertEquals(60f, hole.height, 0.01f)
        assertEquals(124f, hole.centerX, 0.01f)
        assertEquals(140f, hole.centerY, 0.01f)
        assertEquals(94f, hole.left, 0.01f)
        assertEquals(154f, hole.right, 0.01f)
        assertEquals(110f, hole.top, 0.01f)
        assertEquals(170f, hole.bottom, 0.01f)
    }

    @Test
    fun `rounded rectangle cutout adds padding on every side`() {
        val target = ScrimRect(100f, 120f, 148f, 168f)
        val hole = cutoutBounds(
            target = target,
            shape = GuideTargetShape.RoundedRect,
            roundedPadding = 8f,
            circleExtraRadius = 6f,
        )

        assertEquals(ScrimRect(92f, 112f, 156f, 176f), hole)
    }

    @Test
    fun `circle cutout scrim panels open the target area`() {
        val root = ScrimRect(0f, 0f, 1080f, 2400f)
        val target = ScrimRect(400f, 80f, 448f, 128f)

        val rects = computeScrimRects(
            root = root,
            target = target,
            shape = GuideTargetShape.Circle,
            roundedPadding = 8f,
            circleExtraRadius = 6f,
        )

        assertFalse(rects.covers(424f, 104f))
        assertTrue(rects.covers(390f, 104f))
        assertTrue(rects.covers(424f, 70f))
        assertEquals(0f, rects.overlapArea(), 0.01f)
    }

    private fun ScrimRects.totalArea(): Float = top.area + bottom.area + left.area + right.area

    private fun ScrimRects.overlapArea(): Float {
        val list = listOf(top, bottom, left, right).filterNot { it.isEmpty }
        var overlap = 0f
        for (i in list.indices) {
            for (j in i + 1 until list.size) {
                overlap += intersectionArea(list[i], list[j])
            }
        }
        return overlap
    }

    private fun intersectionArea(a: ScrimRect, b: ScrimRect): Float {
        val left = maxOf(a.left, b.left)
        val top = maxOf(a.top, b.top)
        val right = minOf(a.right, b.right)
        val bottom = minOf(a.bottom, b.bottom)
        return maxOf(0f, right - left) * maxOf(0f, bottom - top)
    }

    private fun ScrimRects.covers(x: Float, y: Float): Boolean =
        listOf(top, bottom, left, right).any { rect ->
            !rect.isEmpty && x > rect.left && x < rect.right && y > rect.top && y < rect.bottom
        }
}
