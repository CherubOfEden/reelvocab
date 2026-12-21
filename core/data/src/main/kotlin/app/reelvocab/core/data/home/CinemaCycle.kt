package app.reelvocab.core.data.home

import java.time.LocalDate

data class CinemaDayState(
    val studyDay: LocalDate,
    val cycleUsed: Int = 0,
    val shownIds: List<String> = emptyList(),
)

data class CinemaSelection(
    val pickedId: String?,
    val state: CinemaDayState,
    val releasedIds: Set<String> = emptySet(),
)

object CinemaCycle {
    const val CARDS_PER_DAY = 4
    const val MAX_CYCLES = CARDS_PER_DAY - 1

    fun canShowAnother(cycleUsed: Int): Boolean = cycleUsed < MAX_CYCLES

    fun restore(
        poolIds: List<String>,
        studyDay: LocalDate,
        savedState: CinemaDayState?,
        seenRecords: List<SeenRecord>,
        nowMs: Long,
        seed: Long = 0L,
    ): CinemaSelection {
        if (savedState != null && savedState.studyDay == studyDay && savedState.shownIds.isNotEmpty()) {
            val cycle = savedState.cycleUsed.coerceIn(0, MAX_CYCLES)
            val index = cycle.coerceAtMost(savedState.shownIds.lastIndex)
            val currentId = savedState.shownIds[index]
            if (currentId in poolIds) {
                return CinemaSelection(
                    pickedId = currentId,
                    state = savedState.copy(
                        cycleUsed = cycle,
                        shownIds = savedState.shownIds.take(index + 1),
                    ),
                )
            }
        }

        val pick = DailyPick.pickDaily(poolIds, studyDay, seed, seenRecords, nowMs)
        val pickedId = pick.pickedId
            ?: return CinemaSelection(null, CinemaDayState(studyDay = studyDay), pick.releasedIds)
        return CinemaSelection(
            pickedId = pickedId,
            state = CinemaDayState(
                studyDay = studyDay,
                cycleUsed = 0,
                shownIds = listOf(pickedId),
            ),
            releasedIds = pick.releasedIds,
        )
    }

    fun another(
        poolIds: List<String>,
        studyDay: LocalDate,
        state: CinemaDayState,
        seenRecords: List<SeenRecord>,
        nowMs: Long,
        seed: Long = 0L,
    ): CinemaSelection {
        val currentId = state.shownIds.lastOrNull()
        if (state.cycleUsed >= MAX_CYCLES) {
            return CinemaSelection(currentId, state)
        }
        val nextCycle = state.cycleUsed + 1
        val pick = DailyPick.pickDaily(poolIds, studyDay, seed + nextCycle, seenRecords, nowMs)
        val pickedId = pick.pickedId
            ?: return CinemaSelection(
                pickedId = currentId,
                state = state.copy(cycleUsed = nextCycle),
                releasedIds = pick.releasedIds,
            )
        return CinemaSelection(
            pickedId = pickedId,
            state = state.copy(
                cycleUsed = nextCycle,
                shownIds = state.shownIds + pickedId,
            ),
            releasedIds = pick.releasedIds,
        )
    }
}
