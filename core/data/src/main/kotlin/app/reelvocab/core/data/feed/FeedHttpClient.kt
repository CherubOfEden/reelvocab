package app.reelvocab.core.data.feed

import app.reelvocab.core.common.AppDispatchers
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

sealed class FetchResult {
    data class Fetched(val body: String, val newEtag: String?) : FetchResult()
    object NotModified : FetchResult()
    object NoUrl : FetchResult()
    data class Failed(val reason: String) : FetchResult()
}

@Singleton
class FeedHttpClient @Inject constructor(
    private val feedUrlProvider: FeedUrlProvider,
    private val dispatchers: AppDispatchers,
) {
    suspend fun fetch(ifNoneMatch: String?): FetchResult = withContext(dispatchers.io) {
        val url = feedUrlProvider.url
        if (url.isBlank()) return@withContext FetchResult.NoUrl
        var conn: HttpURLConnection? = null
        try {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                if (!ifNoneMatch.isNullOrBlank()) setRequestProperty("If-None-Match", ifNoneMatch)
            }
            conn = connection
            val code = connection.responseCode
            when {
                FeedFetchDecision.isHttpNotModified(code) -> FetchResult.NotModified
                FeedFetchDecision.isHttpSuccess(code) -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val etag = connection.getHeaderField("ETag")
                    FetchResult.Fetched(body, etag)
                }
                else -> FetchResult.Failed("HTTP $code")
            }
        } catch (e: Exception) {
            FetchResult.Failed("network: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }
}
