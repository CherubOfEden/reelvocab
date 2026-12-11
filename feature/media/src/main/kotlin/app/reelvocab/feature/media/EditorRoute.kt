package app.reelvocab.feature.media

import kotlinx.serialization.Serializable

@Serializable
data class EditorRoute(
    val uri: String,
    val title: String,
    val kind: String
)