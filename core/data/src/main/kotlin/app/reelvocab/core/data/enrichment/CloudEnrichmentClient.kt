package app.reelvocab.core.data.enrichment

import android.util.Log
import app.reelvocab.core.common.AppDispatchers
import app.reelvocab.core.common.DEFAULT_SERVER_URL
import app.reelvocab.core.domain.model.DictionaryAiException
import app.reelvocab.core.data.translation.TargetLang
import app.reelvocab.core.data.translation.TranslationClient
import app.reelvocab.core.data.translation.NotUnderstoodException
import app.reelvocab.core.data.translation.TranslationResult
import app.reelvocab.core.data.translation.buildTranslateJson
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class AiDictionaryDefinition(
    val meaning: String,
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
) {
    val example: String? get() = examples.firstOrNull()
}

data class AiTranslation(
    val translation: String,
    val sourceLanguage: String? = null,
)

@Singleton
class CloudEnrichmentClient @Inject constructor(
    private val config: CloudConfigStore,
    private val dispatchers: AppDispatchers,
) : TranslationClient {
    suspend fun definePhrase(
        phrase: String,
        serverUrl: String,
    ): AiDictionaryDefinition? = withContext(dispatchers.io) {
        val term = phrase.trim()
        if (term.isEmpty() || !config.enabled) return@withContext null
        try {
            requestDefinition(term, serverUrl)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw DictionaryAiException(cause = error)
        }
    }

    suspend fun translatePhrase(
        phrase: String,
        serverUrl: String,
        sourceLanguage: String,
        targetLanguage: String,
    ): AiTranslation? = withContext(dispatchers.io) {
        val term = phrase.trim()
        if (term.isEmpty() || !config.enabled) return@withContext null
        try {
            val body = post(
                payload = JSONObject()
                    .put("query", term)
                    .put("type", TYPE_TRANSLATE)
                    .put("sourceLang", sourceLanguage)
                    .put("targetLang", targetLanguage),
                serverUrl = serverUrl,
            )
            parseTranslation(body)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            null
        }
    }

    override suspend fun translate(query: String, target: TargetLang): Result<TranslationResult> = withContext(dispatchers.io) {
        val term = query.trim()
        if (term.isEmpty() || !config.enabled) {
            return@withContext Result.failure(IOException("Client disabled or query empty"))
        }
        try {
            val jsonString = buildTranslateJson(term, target)
            Log.d("TRANSLATE_DEBUG", "Sending payload: $jsonString")
            val body = post(JSONObject(jsonString), DEFAULT_SERVER_URL)
            Log.d("TRANSLATE_DEBUG", "Response body: $body")
            val root = JSONObject(body)
            val translation = firstNonBlank(
                root.optString("translation"),
                root.optString("translatedText")
            ) ?: throw IOException("AI server response did not contain a translation")
            val sourceLanguage = firstNonBlank(root.optString("sourceLanguage")) ?: "unknown"
            val targetLanguage = firstNonBlank(root.optString("targetLanguage")) ?: when (target) {
                is TargetLang.Listed -> target.englishName
                is TargetLang.Custom -> target.text
            }
            val provider = root.optString("provider")
            val model = root.optString("model")
            if (provider.isNotBlank() || model.isNotBlank()) {
                Log.d("TRANSLATION", "Response metadata - provider: $provider, model: $model")
            }
            Log.d("TRANSLATE_DEBUG", "Translation result - translation: '$translation', sourceLanguage: '$sourceLanguage', targetLanguage: '$targetLanguage'")
            Log.d("TRANSLATION_DEBUG", "Parsed translation: '$translation', source: '$sourceLanguage', target: '$targetLanguage'")
            Result.success(TranslationResult(translation, sourceLanguage, targetLanguage))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: IOException) {
            Log.d("TRANSLATE_DEBUG", "IOException caught: ${e.message}")
            if (e.message?.contains("HTTP 422") == true) {
                Result.failure(NotUnderstoodException())
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Log.d("TRANSLATE_DEBUG", "Exception caught: ${e.message}")
            Result.failure(RuntimeException("Translation error: ${e.message}"))
        }
    }

    private fun requestDefinition(
        query: String,
        serverUrl: String,
    ): AiDictionaryDefinition {
        val body = post(
            payload = JSONObject()
                .put("query", query)
                .put("type", TYPE_DEFINITION),
            serverUrl = serverUrl,
        )
        return parseDefinition(body)
            ?: throw IOException("AI server response did not contain a definition")
    }


    private fun post(payload: JSONObject, serverUrl: String): String {
        if (serverUrl.isBlank()) throw IOException("Missing AI server URL")
        val connection = (URL(serverUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.outputStream.use { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
            
            // Parse JSON error messages for non-200 responses
            if (code !in 200..299) {
                val errorMsg = runCatching { JSONObject(body ?: "") }
                    .getOrNull()
                    ?.optString("error")
                    ?.takeIf { it.isNotBlank() }
                    ?: "AI server returned HTTP $code"
                throw IOException(errorMsg)
            }
            
            if (body.isNullOrBlank()) {
                throw IOException("AI server returned an empty response")
            }
            body
        } finally {
            connection.disconnect()
        }
    }

    private fun parseDefinition(body: String): AiDictionaryDefinition? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        // Check for error field
        val errorMsg = root.optString("error").takeIf { it.isNotBlank() }
        if (errorMsg != null) {
            Log.d("TRANSLATE_DEBUG", "Definition error from server: $errorMsg")
            return null
        }
        val meaning = firstNonBlank(
            root.optString("definition"),
            root.optString("meaning"),
        ) ?: return null
        val examples = linkedSetOf<String>()
        root.optJSONArray("examples")?.let { array ->
            for (index in 0 until array.length()) {
                bareString(array.optString(index))?.let(examples::add)
            }
        }
        firstNonBlank(root.optString("example"))?.let(examples::add)
        return AiDictionaryDefinition(
            meaning = meaning,
            synonyms = readRelations(root, "synonyms"),
            antonyms = readRelations(root, "antonyms"),
            examples = examples.toList(),
        )
    }

    private fun parseTranslation(body: String): AiTranslation? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        // Check for error field
        val errorMsg = root.optString("error").takeIf { it.isNotBlank() }
        if (errorMsg != null) {
            Log.d("TRANSLATE_DEBUG", "Translation error from server: $errorMsg")
            return null
        }
        val translation = firstNonBlank(
            root.optString("translation"),
            root.optString("translatedText"),
        ) ?: return null
        val provider = root.optString("provider")
        val model = root.optString("model")
        if (provider.isNotBlank() || model.isNotBlank()) {
            Log.d("TRANSLATION", "Response metadata - provider: $provider, model: $model")
        }
        return AiTranslation(
            translation = translation,
            sourceLanguage = firstNonBlank(root.optString("sourceLanguage"))
                ?.takeUnless { it.equals("unknown", ignoreCase = true) },
        )
    }

    private fun readRelations(root: JSONObject, key: String): List<String> {
        val values = linkedSetOf<String>()
        val array = root.optJSONArray(key)
        if (array != null) {
            for (index in 0 until array.length()) {
                bareString(array.optString(index))?.let(values::add)
            }
        } else {
            root.optString(key)
                .split(',')
                .mapNotNull { value -> bareString(value) }
                .forEach(values::add)
        }
        return values.take(8)
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull {
            !it.isNullOrBlank() && !it.equals("null", ignoreCase = true)
        }?.trim()

    private fun bareString(value: String): String? =
        value.trim().trim('"', '\'').takeIf {
            it.isNotEmpty() && !it.equals("null", ignoreCase = true)
        }

    private companion object {
        const val TYPE_DEFINITION = "definition"
        const val TYPE_TRANSLATE = "translate"
    }
}
