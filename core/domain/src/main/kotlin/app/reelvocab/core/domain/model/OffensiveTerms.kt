package app.reelvocab.core.domain.model

object OffensiveTerms {
    val words: Set<String> = setOf(
        "abuse",
        "ass",
        "bitch",
        "bloody",
        "bollocks",
        "bastard",
        "crap",
        "cunt",
        "damn",
        "dick",
        "dyke",
        "fag",
        "faggot",
        "hell",
        "horseshit",
        "jackass",
        "jerk",
        "kike",
        "motherfucker",
        "nigga",
        "nigger",
        "piss",
        "prick",
        "pussy",
        "shit",
        "slut",
        "twat",
        "whore",
        "wop",
        "zog",
    )

    fun isBlocked(term: String): Boolean = term.trim().lowercase() in words

    fun filter(terms: List<String>): List<String> = terms.filterNot { isBlocked(it) }
}
