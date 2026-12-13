package app.reelvocab.feature.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThumbnailCache {
    private const val CACHE_SIZE = 20
    private val cache = LruCache<String, Bitmap>(CACHE_SIZE)
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    suspend fun getThumbnail(uri: String, timeMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$uri-$timeMs"
        cache.get(key)?.let { return@withContext it }

        val context = appContext ?: return@withContext null
        val parsedUri = Uri.parse(uri)
        
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, parsedUri)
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
