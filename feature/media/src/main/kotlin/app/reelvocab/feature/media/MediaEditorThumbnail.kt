package app.reelvocab.feature.media

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThumbnailCache {
    private val cache = LruCache<String, Bitmap>(20)

    suspend fun getThumbnail(uri: String, timeMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$uri-$timeMs"
        cache.get(key)?.let { return@withContext it }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(uri)
            val bitmap = retriever.getFrameAtTime(timeMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            bitmap?.let { cache.put(key, it) }
            bitmap
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}
