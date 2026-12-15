package app.reelvocab.core.data.stats

import app.reelvocab.core.data.dictionary.DictionaryAsset
import javax.inject.Inject
import javax.inject.Singleton

import android.content.Context
import app.reelvocab.core.data.dictionary.DictionaryAsset
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalDictionarySource @Inject constructor(
    private val dictionaryAsset: DictionaryAsset,
    @ApplicationContext private val context: Context,
) {
    suspend fun candidates(limit: Int = 5000): List<DictionaryCandidate> {
        return dictionaryAsset.read { db ->
            val list = mutableListOf<DictionaryCandidate>()
            db.rawQuery(
                """
                SELECT w.lemma, w.pos, w.ipa, w.freq_rank, w.difficulty,
                       (SELECT COUNT(*) FROM senses s WHERE s.word_id = w.id AND s.example IS NOT NULL AND TRIM(s.example) != '') as has_ex
                FROM words w
                LIMIT ?
                """.trimIndent(),
                arrayOf(limit.toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val lemma = cursor.getString(0) ?: continue
                    val pos = cursor.getString(1)
                    val ipa = cursor.getString(2)
                    val freq = if (cursor.isNull(3)) null else cursor.getInt(3)
                    val diff = if (cursor.isNull(4)) null else cursor.getInt(4)
                    val hasEx = cursor.getInt(5) > 0

                    list.add(
                        DictionaryCandidate(
                            word = lemma,
                            pos = pos,
                            ipa = ipa,
                            freqRank = freq,
                            difficulty = diff,
                            hasExample = hasEx,
                            isIdiomOrPhrase = lemma.contains(' '),
                            isOffensive = false,
                        ),
                    )
                }
            }
            list
        }
    }

    suspend fun loadBlocklist(): Set<String> {
        return try {
            context.assets.open("blocklist.txt").bufferedReader().use { reader ->
                reader.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .map { it.lowercase() }
                    .toSet()
            }
        } catch (e: Exception) {
            emptySet()
        }
    }
}
