package app.reelvocab.core.data.guide

const val REMINDERS_AVAILABLE = false

enum class GuideStep {
    Bubble,
    Alarm,
    Bell,
    Reminders,
    Final,
}

fun guideSteps(remindersAvailable: Boolean = REMINDERS_AVAILABLE): List<GuideStep> =
    GuideStep.entries.filter { step ->
        step != GuideStep.Reminders || remindersAvailable
    }

data class GuideState(
    val currentStep: GuideStep = GuideStep.Bubble,
    val completed: Boolean = false,
    val skipped: Boolean = false,
) {
    val isFinished: Boolean get() = completed || skipped

    fun advance(remindersAvailable: Boolean = REMINDERS_AVAILABLE): GuideState {
        if (isFinished) return this
        val steps = guideSteps(remindersAvailable)
        val currentIndex = steps.indexOf(currentStep)
        return when {
            currentIndex == -1 -> copy(currentStep = steps.first())
            currentIndex == steps.lastIndex -> copy(completed = true)
            else -> copy(currentStep = steps[currentIndex + 1])
        }
    }

    fun skip(): GuideState = if (isFinished) this else copy(skipped = true)

    fun replay(): GuideState = GuideState()

    companion object {
        fun fromPersisted(
            step: String?,
            completed: Boolean,
            skipped: Boolean,
            remindersAvailable: Boolean = REMINDERS_AVAILABLE,
        ): GuideState = GuideState(
            currentStep = resumeStep(step, remindersAvailable),
            completed = completed,
            skipped = skipped,
        )

        private fun resumeStep(step: String?, remindersAvailable: Boolean): GuideStep {
            val steps = guideSteps(remindersAvailable)
            val persisted = GuideStep.entries.firstOrNull { it.name == step } ?: return steps.first()
            if (persisted in steps) return persisted
            val persistedIndex = GuideStep.entries.indexOf(persisted)
            return steps.firstOrNull { GuideStep.entries.indexOf(it) > persistedIndex }
                ?: steps.first()
        }
    }
}

fun isNewUserForGuide(deckCount: Int, vaultCount: Int): Boolean =
    deckCount == 0 && vaultCount == 0
