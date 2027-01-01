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
}
