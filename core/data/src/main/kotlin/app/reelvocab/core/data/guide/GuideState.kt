package app.reelvocab.core.data.guide

enum class GuideStep {
    Menu,
    Bubble,
    Alarm,
    Bell,
    FirstCapture,
}

data class GuideState(
    val currentStep: GuideStep = GuideStep.Menu,
    val completed: Boolean = false,
    val skipped: Boolean = false,
) {
    val isFinished: Boolean get() = completed || skipped

    fun advance(): GuideState = when {
        isFinished -> this
        currentStep == GuideStep.entries.last() -> copy(completed = true)
        else -> copy(currentStep = GuideStep.entries[currentStep.ordinal + 1])
    }

    fun skip(): GuideState = if (isFinished) this else copy(skipped = true)

    fun replay(): GuideState = GuideState()

    companion object {
        fun fromPersisted(
            step: String?,
            completed: Boolean,
            skipped: Boolean,
        ): GuideState = GuideState(
            currentStep = GuideStep.entries.firstOrNull { it.name == step } ?: GuideStep.Menu,
            completed = completed,
            skipped = skipped,
        )
    }
}

fun isNewUserForGuide(deckCount: Int, vaultCount: Int): Boolean =
    deckCount == 0 && vaultCount == 0
