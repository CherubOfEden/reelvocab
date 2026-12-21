package app.reelvocab.core.data.stats

import android.content.Context
import app.reelvocab.core.data.dictionary.DictionaryAsset
import app.reelvocab.core.domain.model.WordClass
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalDictionarySource @Inject constructor(
    private val dictionaryAsset: DictionaryAsset,
    @ApplicationContext private val context: Context,
) {
    suspend fun candidates(limit: Int = 5000): List<DictionaryCandidate> {
        return dictionaryAsset.read { db ->
            val baseWhere = """
                w.difficulty >= ${WotdQuality.HIGH_DIFFICULTY_MIN}
                AND w.freq_rank IS NOT NULL
                AND w.freq_rank BETWEEN ${WotdQuality.RANK_MIN} AND ${WotdQuality.RANK_MAX}
                AND w.ipa IS NOT NULL
            """.trimIndent()
            val hasExampleWhere = """
                EXISTS (
                    SELECT 1 FROM senses s
                    WHERE s.word_id = w.id
                    AND s.example IS NOT NULL
                    AND TRIM(s.example) != ''
                )
            """.trimIndent()
            val qualifiedCount = db.rawQuery(
                "SELECT COUNT(*) FROM words w WHERE $baseWhere AND $hasExampleWhere",
                null,
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
            val requireExample = WotdQuality.requireExample(qualifiedCount)
            val whereClause = if (requireExample) {
                "$baseWhere AND $hasExampleWhere"
            } else {
                baseWhere
            }
            val orderClause = "w.freq_rank ASC, w.lemma ASC"

            val list = mutableListOf<DictionaryCandidate>()
            db.rawQuery(
                """
                SELECT w.lemma, w.pos, w.ipa, w.freq_rank, w.difficulty,
                       (SELECT COUNT(*) FROM senses s WHERE s.word_id = w.id AND s.example IS NOT NULL AND TRIM(s.example) != '') as has_ex
                FROM words w
                WHERE $whereClause
                ORDER BY $orderClause
                LIMIT ?
                """.trimIndent(),
                arrayOf(limit.toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val lemma = cursor.getString(0) ?: continue
                    val pos = cursor.getString(1)
                    val ipa = cursor.getString(2)?.trim()?.takeIf { it.isNotEmpty() }?.let { "/$it/" }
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

    suspend fun sensesFor(lemma: String): List<WotdSenseCandidate> {
        return dictionaryAsset.read { db ->
            val rows = mutableListOf<WotdSenseCandidate>()
            db.rawQuery(
                """
                SELECT w.pos, s.sense_order, s.definition, s.example
                FROM words w
                JOIN senses s ON s.word_id = w.id
                WHERE w.lemma = ?
                ORDER BY s.sense_order ASC, s.id ASC, w.pos ASC
                """.trimIndent(),
                arrayOf(lemma.trim().lowercase()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val definition = cursor.getString(2) ?: continue
                    rows.add(
                        WotdSenseCandidate(
                            wordClass = WordClass.fromStorage(cursor.getString(0)),
                            senseOrder = cursor.getInt(1),
                            definition = definition,
                            example = if (cursor.isNull(3)) null else cursor.getString(3),
                        ),
                    )
                }
            }
            rows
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
