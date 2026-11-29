package app.reelvocab.feature.capture

import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

data class CaptureWord(
    val text: String,
    val line: String,
    val bounds: RectF? = null,
)

data class CaptureLine(
    val text: String,
    val words: List<CaptureWord>,
    val bounds: RectF? = null,
    val allWords: List<CaptureWord> = words,
)

data class OcrResult(
    val lines: List<CaptureLine>,
) {
    val isEmpty: Boolean get() = lines.isEmpty()
}

interface OcrEngine {
    suspend fun recognize(bitmap: Bitmap): OcrResult
}

@Singleton
class MlKitOcrEngine @Inject constructor() : OcrEngine {

    override suspend fun recognize(bitmap: Bitmap): OcrResult =
        suspendCancellableCoroutine { continuation ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    continuation.resume(text.toResult(bitmap.width, bitmap.height))
                }
                .addOnFailureListener { error ->
                    continuation.resumeWithException(error)
                }
        }
}

private fun com.google.mlkit.vision.text.Text.toResult(
    bitmapWidth: Int,
    bitmapHeight: Int,
): OcrResult {
    val lines = textBlocks
        .flatMap { block -> block.lines }
        .mapNotNull { line ->
            val lineText = line.text.trim()
            if (lineText.isEmpty()) return@mapNotNull null
            val lineBounds = line.boundingBox?.normalized(bitmapWidth, bitmapHeight)
            val allWords = line.elements.mapNotNull { element ->
                val word = element.text.trim()
                if (word.isEmpty() || word.none(Char::isLetter)) {
                    null
                } else {
                    CaptureWord(
                        text = word,
                        line = lineText,
                        bounds = (element.boundingBox ?: line.boundingBox)
                            ?.normalized(bitmapWidth, bitmapHeight),
                    )
                }
            }
            val words = allWords
                .filter { word -> word.text.length >= 3 && word.text.any(Char::isLetter) }
                .distinctBy { word -> word.text.lowercase() }
            if (allWords.isEmpty()) null else CaptureLine(
                text = lineText,
                words = words,
                bounds = lineBounds,
                allWords = allWords,
            )
        }
    return OcrResult(lines = lines)
}

private fun android.graphics.Rect.normalized(width: Int, height: Int): RectF? {
    if (width <= 0 || height <= 0) return null
    return RectF(
        left.toFloat() / width,
        top.toFloat() / height,
        right.toFloat() / width,
        bottom.toFloat() / height,
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CaptureModule {

    @Binds
    @Singleton
    abstract fun bindOcrEngine(impl: MlKitOcrEngine): OcrEngine
}
