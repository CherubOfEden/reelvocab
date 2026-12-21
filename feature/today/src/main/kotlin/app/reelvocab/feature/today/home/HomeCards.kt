package app.reelvocab.feature.today.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelSpeakButton
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.today.R
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
private fun HomeCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = ReelTheme.spacing.l,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.input)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(ReelTheme.spacing.hairline, colors.strokeSubtle, shape)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun OfflineChipCard(modifier: Modifier = Modifier) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.chip)
    Text(
        text = "Offline mode",
        style = ReelTheme.type.label,
        color = colors.textSecondary,
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(ReelTheme.spacing.hairline, colors.strokeSubtle, shape)
            .padding(horizontal = ReelTheme.spacing.s, vertical = ReelTheme.spacing.xs),
    )
}

@Composable
fun GreetingCard(
    dateLabel: String,
    streak: Int,
    reviewedToday: Boolean,
    onCaptureClick: () -> Unit = {},
    onAlarmClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = dateLabel,
                style = ReelTheme.type.caption,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xxs)) {
                IconButton(
                    onClick = onCaptureClick,
                    modifier = Modifier.size(ReelTheme.spacing.minTouchTarget),
                ) {
                    Icon(
                        imageVector = ReelIcons.ScanText,
                        contentDescription = "Capture",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onAlarmClick,
                    modifier = Modifier.size(ReelTheme.spacing.minTouchTarget),
                ) {
                    Icon(
                        imageVector = ReelIcons.AlarmClock,
                        contentDescription = "Alarm",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.size(ReelTheme.spacing.minTouchTarget),
                ) {
                    Icon(
                        imageVector = ReelIcons.Settings2,
                        contentDescription = "Settings",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(ReelTheme.spacing.xxs))
        Text(
            text = "Today",
            style = ReelTheme.type.displayM,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(ReelTheme.spacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (streak > 0) "$streak-day streak" else "New here",
                style = ReelTheme.type.sectionTitle,
                color = colors.textSecondary,
            )
            if (reviewedToday) {
                Spacer(Modifier.width(ReelTheme.spacing.xs))
                Icon(
                    imageVector = ReelIcons.Check,
                    contentDescription = "Reviewed today",
                    tint = colors.success,
                    modifier = Modifier.size(ReelTheme.spacing.l),
                )
            }
        }
    }
}

@Composable
fun OnboardingCard(modifier: Modifier = Modifier) {
    HomeCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
            OnboardingStep(ReelIcons.Clapperboard, "Open a video")
            OnboardingStep(ReelIcons.Bookmark, "Tap the bubble")
            OnboardingStep(ReelIcons.Check, "Capture a word")
        }
    }
}

@Composable
private fun OnboardingStep(icon: ImageVector, text: String) {
    val colors = ReelTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.gold,
            modifier = Modifier.size(ReelTheme.spacing.l),
        )
        Spacer(Modifier.width(ReelTheme.spacing.s))
        Text(
            text = text,
            style = ReelTheme.type.bodyM,
            color = colors.textPrimary,
        )
    }
}

@Composable
fun RestoreCard(
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.input)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ReelTheme.spacing.minTouchTarget)
            .clip(shape)
            .background(colors.surface)
            .border(ReelTheme.spacing.hairline, colors.strokeSubtle, shape)
            .clickable(onClick = onRestore)
            .padding(horizontal = ReelTheme.spacing.l, vertical = ReelTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Already have a backup? Restore",
            style = ReelTheme.type.label,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(ReelTheme.spacing.xs))
        Icon(
            imageVector = ReelIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(ReelTheme.spacing.l),
        )
    }
}

@Composable
fun StreakAtRiskCard(
    streak: Int,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.input)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(ReelTheme.spacing.hairline, colors.gold, shape)
            .padding(horizontal = ReelTheme.spacing.l, vertical = ReelTheme.spacing.s),
    ) {
        Text(
            text = "Streak at risk \u00B7 $streak days",
            style = ReelTheme.type.sectionTitle,
            color = colors.gold,
        )
    }
}

@Composable
fun DueWordsCard(
    dueCount: Int,
    next24Hours: Int,
    onStartReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Text(
            text = "$dueCount words due now",
            style = ReelTheme.type.displayM,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(ReelTheme.spacing.xxs))
        Text(
            text = "Next 24 hours: $next24Hours",
            style = ReelTheme.type.bodyM,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(ReelTheme.spacing.m))
        ReelButton(
            text = "Start review",
            onClick = onStartReview,
            style = ReelButtonStyle.Primary,
        )
    }
}

@Composable
fun DailyGoalCard(
    reviewedToday: Int,
    goal: Int,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Text(
            text = "Today: $reviewedToday / $goal",
            style = ReelTheme.type.sectionTitle,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(ReelTheme.spacing.s))
        LinearProgressIndicator(
            progress = {
                (reviewedToday.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
            },
            modifier = Modifier.fillMaxWidth(),
            color = colors.gold,
            trackColor = colors.strokeSubtle,
        )
    }
}

@Composable
fun AllCaughtUpCard(
    nextDueAtMs: Long?,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Text(
            text = "Nothing due yet",
            style = ReelTheme.type.titleL,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(ReelTheme.spacing.xs))
        Text(
            text = if (nextDueAtMs != null) {
                "Next review: ${formatNextReview(nextDueAtMs)}"
            } else {
                "Capture a word to get started"
            },
            style = ReelTheme.type.bodyM,
            color = colors.textSecondary,
        )
    }
}

@Composable
fun WordOfTheDayCard(
    word: String,
    level: String?,
    ipa: String?,
    shortDefinition: String?,
    isSaved: Boolean,
    onSave: () -> Unit,
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
    example: String? = null,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = word,
                style = ReelTheme.type.displayM,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            ReelSpeakButton(
                text = word,
                languageName = null,
                contentDescription = "Speak word",
            )
        }
        if (level != null) {
            Spacer(Modifier.height(ReelTheme.spacing.xxs))
            LevelPill(text = level)
        }
        if (ipa != null) {
            Spacer(Modifier.height(ReelTheme.spacing.xxs))
            Text(
                text = ipa,
                style = ReelTheme.type.ipa,
                color = colors.textSecondary,
            )
        }
        if (shortDefinition != null) {
            Spacer(Modifier.height(ReelTheme.spacing.xs))
            Text(
                text = shortDefinition,
                style = ReelTheme.type.bodyM,
                color = colors.textPrimary,
            )
        }
        val exampleText = example?.trim()?.takeIf { it.isNotEmpty() }
        if (exampleText != null) {
            Spacer(Modifier.height(ReelTheme.spacing.s))
            Text(
                text = "\u201C$exampleText\u201D",
                style = ReelTheme.type.quote,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(ReelTheme.spacing.m))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
        ) {
            ReelButton(
                text = if (isSaved) "Saved" else "Save to deck",
                onClick = onSave,
                style = if (isSaved) ReelButtonStyle.Ghost else ReelButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
            ReelButton(
                text = stringResource(R.string.today_word_explore),
                onClick = onExplore,
                style = ReelButtonStyle.Ghost,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LevelPill(text: String) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.chip)
    Text(
        text = text,
        style = ReelTheme.type.sectionLabel,
        color = colors.gold,
        modifier = Modifier
            .clip(shape)
            .border(ReelTheme.spacing.hairline, colors.gold, shape)
            .padding(horizontal = ReelTheme.spacing.xs, vertical = ReelTheme.spacing.xxs),
    )
}

@Composable
fun CinemaCard(
    kind: CinemaCardKind,
    title: String,
    subtitle: String,
    body: String,
    listeningPill: String?,
    onAnother: () -> Unit,
    showAnother: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        when (kind) {
            CinemaCardKind.Fact -> {
                Text(
                    text = "Cinema fact",
                    style = ReelTheme.type.sectionLabel,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                Text(
                    text = body,
                    style = ReelTheme.type.bodyM,
                    color = colors.textPrimary,
                )
            }
            CinemaCardKind.Recommendation -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = ReelTheme.type.titleL,
                            color = colors.textPrimary,
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = ReelTheme.type.caption,
                                color = colors.textTertiary,
                            )
                        }
                    }
                    if (listeningPill != null) {
                        Spacer(Modifier.width(ReelTheme.spacing.xs))
                        ListeningPill(text = listeningPill)
                    }
                }
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                Text(
                    text = body,
                    style = ReelTheme.type.bodyM,
                    color = colors.textPrimary,
                )
            }
        }
        Spacer(Modifier.height(ReelTheme.spacing.s))
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (showAnother) {
                ReelButton(
                    text = stringResource(R.string.today_cinema_another),
                    onClick = onAnother,
                    style = ReelButtonStyle.Ghost,
                    fillWidth = false,
                    singleLine = true,
                )
            } else {
                Text(
                    text = stringResource(R.string.today_cinema_done),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun ListeningPill(text: String) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.chip)
    Text(
        text = text,
        style = ReelTheme.type.sectionLabel,
        color = colors.gold,
        modifier = Modifier
            .clip(shape)
            .background(colors.accent.copy(alpha = 0.12f))
            .padding(horizontal = ReelTheme.spacing.xs, vertical = ReelTheme.spacing.xxs),
    )
}

@Composable
fun RecentCapturesCard(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.input)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(ReelTheme.spacing.hairline, colors.strokeSubtle, shape)
            .clickable(onClick = onClick)
            .padding(ReelTheme.spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Recent captures",
                style = ReelTheme.type.sectionTitle,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(ReelTheme.spacing.xxs))
            Text(
                text = "$count from the last 3 days",
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
        }
        Icon(
            imageVector = ReelIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(ReelTheme.spacing.l),
        )
    }
}

@Composable
fun ReminderPromptCard(
    onEnable: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = "Never miss a review",
                style = ReelTheme.type.titleL,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = ReelIcons.X,
                    contentDescription = "Dismiss",
                    tint = colors.textTertiary,
                )
            }
        }
        Spacer(Modifier.height(ReelTheme.spacing.s))
        ReelButton(
            text = "Turn on reminders",
            onClick = onEnable,
            style = ReelButtonStyle.Primary,
        )
    }
}

@Composable
fun BackupNudgeCard(
    lastBackupAtMs: Long?,
    onBackup: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Back up your words",
                    style = ReelTheme.type.titleL,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(ReelTheme.spacing.xxs))
                Text(
                    text = if (lastBackupAtMs == null) {
                        "Never backed up"
                    } else {
                        "Last backup: ${formatRelativeTime(lastBackupAtMs)}"
                    },
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = ReelIcons.X,
                    contentDescription = "Dismiss",
                    tint = colors.textTertiary,
                )
            }
        }
        Spacer(Modifier.height(ReelTheme.spacing.s))
        ReelButton(
            text = "Back up now",
            onClick = onBackup,
            style = ReelButtonStyle.Secondary,
        )
    }
}

@Composable
fun AnnouncementCard(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    HomeCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .width(ReelTheme.spacing.hairline * 2f)
                    .height(ReelTheme.spacing.xl)
                    .background(colors.gold),
            )
            Spacer(Modifier.width(ReelTheme.spacing.s))
            Text(
                text = text,
                style = ReelTheme.type.bodyM,
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
fun GamesMenuCard(modifier: Modifier = Modifier) {
    HomeCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                GameTile("Riddles", Modifier.weight(1f))
                GameTile("Sentence Construction", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                GameTile("General Knowledge", Modifier.weight(1f))
                GameTile("Idioms", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GameTile(title: String, modifier: Modifier = Modifier) {
    val colors = ReelTheme.colors
    Column(
        modifier = modifier
            .alpha(0.38f)
            .clip(RoundedCornerShape(ReelTheme.radius.chip))
            .background(colors.elevated)
            .padding(ReelTheme.spacing.s),
    ) {
        Text(
            text = title,
            style = ReelTheme.type.label,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(ReelTheme.spacing.xxs))
        Text(
            text = "Coming soon",
            style = ReelTheme.type.caption,
            color = colors.textTertiary,
        )
    }
}

private fun formatRelativeTime(ms: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - ms
    return when {
        diff < 60_000L -> "just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
            .format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate())
    }
}

private fun formatNextReview(ms: Long): String {
    val zone = ZoneId.systemDefault()
    val target = Instant.ofEpochMilli(ms).atZone(zone)
    val now = ZonedDateTime.now(zone)
    val time = target.format(DateTimeFormatter.ofPattern("H:mm", Locale.getDefault()))
    val day = when (target.toLocalDate()) {
        now.toLocalDate() -> "today"
        now.toLocalDate().plusDays(1) -> "tomorrow"
        else -> target.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
    }
    return "$day $time"
}

enum class CinemaCardKind { Fact, Recommendation }

@Preview(showBackground = true)
@Composable
private fun OfflineChipCardPreview() {
    ReelTheme { OfflineChipCard() }
}

@Preview(showBackground = true)
@Composable
private fun GreetingCardPreview() {
    ReelTheme {
        GreetingCard(
            dateLabel = "Wednesday, December 16, 2026",
            streak = 5,
            reviewedToday = true,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingCardPreview() {
    ReelTheme { OnboardingCard() }
}

@Preview(showBackground = true)
@Composable
private fun RestoreCardPreview() {
    ReelTheme { RestoreCard(onRestore = {}) }
}

@Preview(showBackground = true)
@Composable
private fun StreakAtRiskCardPreview() {
    ReelTheme { StreakAtRiskCard(streak = 5) }
}

@Preview(showBackground = true)
@Composable
private fun DueWordsCardPreview() {
    ReelTheme { DueWordsCard(dueCount = 12, next24Hours = 8, onStartReview = {}) }
}

@Preview(showBackground = true)
@Composable
private fun DailyGoalCardPreview() {
    ReelTheme { DailyGoalCard(reviewedToday = 6, goal = 10) }
}

@Preview(showBackground = true)
@Composable
private fun AllCaughtUpCardPreview() {
    ReelTheme { AllCaughtUpCard(nextDueAtMs = null) }
}

@Preview(showBackground = true)
@Composable
private fun WordOfTheDayCardPreview() {
    ReelTheme {
        WordOfTheDayCard(
            word = "ephemeral",
            level = "B1",
            ipa = "/\u026A\u02C8fem.\u0259r.\u0259l/",
            shortDefinition = "Lasting for a very short time.",
            example = "Fame in the age of social media is often ephemeral.",
            isSaved = false,
            onSave = {},
            onExplore = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CinemaCardPreview() {
    ReelTheme {
        CinemaCard(
            kind = CinemaCardKind.Recommendation,
            title = "The Grand Budapest Hotel",
            subtitle = "2014",
            body = "A concierge and his lobby boy chase a stolen painting.",
            listeningPill = "medium",
            onAnother = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RecentCapturesCardPreview() {
    ReelTheme { RecentCapturesCard(count = 4, onClick = {}) }
}

@Preview(showBackground = true)
@Composable
private fun ReminderPromptCardPreview() {
    ReelTheme { ReminderPromptCard(onEnable = {}, onDismiss = {}) }
}

@Preview(showBackground = true)
@Composable
private fun BackupNudgeCardPreview() {
    ReelTheme { BackupNudgeCard(lastBackupAtMs = null, onBackup = {}, onDismiss = {}) }
}

@Preview(showBackground = true)
@Composable
private fun AnnouncementCardPreview() {
    ReelTheme { AnnouncementCard(text = "New feature: daily home picks are here.") }
}

@Preview(showBackground = true)
@Composable
private fun GamesMenuCardPreview() {
    ReelTheme { GamesMenuCard() }
}
