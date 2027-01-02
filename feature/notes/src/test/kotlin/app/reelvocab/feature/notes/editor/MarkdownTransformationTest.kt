package app.reelvocab.feature.notes.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.system.measureTimeMillis

class MarkdownTransformationTest {

    private val theme = MarkdownTheme(
        text = Color.Black,
        secondary = Color.Gray,
        marker = Color.Red,
        accent = Color.Blue,
        codeBackground = Color.LightGray,
        highlightBackground = Color.Yellow
    )

    @Test
    fun testFilterHidesMarkersAndStyles() {
        val input = "# Hi"
        val transformation = MarkdownTransformation(theme)
        val transformed = transformation.filter(AnnotatedString(input))
        assertEquals("Hi", transformed.text.text)
        val styles = transformed.text.spanStyles
        val fontStyle = styles.find { it.item.fontSize == 28.sp }
        assertEquals(0, fontStyle?.start)
        assertEquals(2, fontStyle?.end)
    }

    @Test
    fun testOffsetMapping() {
        val transformation = MarkdownTransformation(theme)
        val mapping = transformation.filter(AnnotatedString("# Hi")).offsetMapping
        // # is hidden, so original 0-2 maps to transformed 0, original 3 ('H') maps to 0, 4 ('i') maps to 1
        assertEquals(0, mapping.originalToTransformed(0))
        assertEquals(0, mapping.originalToTransformed(2))
        assertEquals(1, mapping.originalToTransformed(3))
        assertEquals(2, mapping.originalToTransformed(4))
        
        assertEquals(0, mapping.transformedToOriginal(0))
        assertEquals(3, mapping.transformedToOriginal(1))
        assertEquals(4, mapping.transformedToOriginal(2))
    }

    @Test
    fun testCachingReturnsSameInstance() {
        val transformation = MarkdownTransformation(theme)
        val input = AnnotatedString("# Hi")
        val r1 = transformation.filter(input)
        val r2 = transformation.filter(input)
        assertSame(r1, r2)
    }

    @Test
    fun testPerformanceLargeText() {
        val large = "word ".repeat(50000) // 250,000 chars
        val transformation = MarkdownTransformation(theme)
        val annotated = AnnotatedString(large)
        val ms = measureTimeMillis {
            transformation.filter(annotated)
        }
        org.junit.Assert.assertTrue("Took $ms ms, expected < 1000ms", ms < 1000)
    }

    @Test
    fun testMixedSizesHiddenTags() {
        val transformation = MarkdownTransformation(theme)
        val transformed = transformation.filter(AnnotatedString("A {size:24}big{/size} {size:12}small{/size} Z"))
        assertEquals("A big small Z", transformed.text.text)
        val styles = transformed.text.spanStyles
        val big = styles.find { it.item.fontSize == 24.sp }
        val small = styles.find { it.item.fontSize == 12.sp }
        assertEquals(2, big?.start)
        assertEquals(5, big?.end)
        assertEquals(6, small?.start)
        assertEquals(11, small?.end)
    }

    @Test
    fun testSizeTagOffsetMapping() {
        val transformation = MarkdownTransformation(theme)
        val input = "{size:24}hi{/size}"
        val filtered = transformation.filter(AnnotatedString(input))
        assertEquals("hi", filtered.text.text)
        val mapping = filtered.offsetMapping
        assertEquals(0, mapping.originalToTransformed(0))
        assertEquals(0, mapping.originalToTransformed(9))
        assertEquals(1, mapping.originalToTransformed(10))
        assertEquals(2, mapping.originalToTransformed(11))
        assertEquals(2, mapping.originalToTransformed(18))
        assertEquals(0, mapping.transformedToOriginal(0))
        assertEquals(10, mapping.transformedToOriginal(1))
        assertEquals(11, mapping.transformedToOriginal(2))
    }

    @Test
    fun testColorTagsHiddenAndStyled() {
        val fgArgb = 0xFFE53935L
        val bgArgb = 0xFF1E88E5L
        val transformation = MarkdownTransformation(theme)
        val foreground = transformation.filter(AnnotatedString("A {color:#E53935}hi{/color} B"))
        assertEquals("A hi B", foreground.text.text)
        val fgStyle = foreground.text.spanStyles.find { it.item.color == Color(fgArgb) }
        assertEquals(2, fgStyle?.start)
        assertEquals(4, fgStyle?.end)

        val background = transformation.filter(AnnotatedString("A {bg:#1E88E5}hi{/bg} B"))
        assertEquals("A hi B", background.text.text)
        val bgStyle = background.text.spanStyles.find { it.item.background == Color(bgArgb) }
        assertEquals(2, bgStyle?.start)
        assertEquals(4, bgStyle?.end)

        val mapping = transformation.filter(AnnotatedString("{color:#E53935}hi{/color}")).offsetMapping
        assertEquals(0, mapping.originalToTransformed(0))
        assertEquals(0, mapping.originalToTransformed(15))
        assertEquals(1, mapping.originalToTransformed(16))
        assertEquals(2, mapping.originalToTransformed(17))
        assertEquals(2, mapping.originalToTransformed(25))
    }

    @Test
    fun testDeletingAroundHiddenSizeTags() {
        val transformation = MarkdownTransformation(theme)
        val before = "{size:24}hi{/size}"
        val mapping = transformation.filter(AnnotatedString(before)).offsetMapping
        val deleteSecond = before.removeRange(mapping.transformedToOriginal(2) - 1, mapping.transformedToOriginal(2))
        assertEquals("{size:24}h{/size}", deleteSecond)
        val afterSecond = transformation.filter(AnnotatedString(deleteSecond))
        assertEquals("h", afterSecond.text.text)
        assertEquals(24.sp, afterSecond.text.spanStyles.first { it.item.fontSize != null }.item.fontSize)

        val deleteFirst = before.removeRange(mapping.transformedToOriginal(1) - 1, mapping.transformedToOriginal(1))
        assertEquals("{size:24}i{/size}", deleteFirst)
        val afterFirst = transformation.filter(AnnotatedString(deleteFirst))
        assertEquals("i", afterFirst.text.text)
        assertEquals(24.sp, afterFirst.text.spanStyles.first { it.item.fontSize != null }.item.fontSize)
    }
}
