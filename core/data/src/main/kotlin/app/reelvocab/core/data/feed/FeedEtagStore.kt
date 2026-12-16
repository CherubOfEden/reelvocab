package app.reelvocab.core.data.feed

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FeedEtagStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs = context.getSharedPreferences("feed_etag", Context.MODE_PRIVATE)

    fun read(): String? = prefs.getString("etag", null)

    fun write(etag: String?) {
        if (etag == null) prefs.edit().remove("etag").apply()
        else prefs.edit().putString("etag", etag).apply()
    }
}
