package app.reelvocab.core.data.home

import java.time.LocalDate

fun goalReached(reviewedToday: Int, goal: Int): Boolean =
    goal > 0 && reviewedToday >= goal

fun shouldCelebrateGoal(
    reviewedToday: Int,
    goal: Int,
    studyDay: LocalDate,
    celebratedForStudyDay: LocalDate?,
): Boolean = goalReached(reviewedToday, goal) && celebratedForStudyDay != studyDay
