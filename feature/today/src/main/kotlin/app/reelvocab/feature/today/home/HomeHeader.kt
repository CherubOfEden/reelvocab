package app.reelvocab.feature.today.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reelvocab.core.designsystem.component.rememberCountUpValue
import app.reelvocab.core.designsystem.guide.GuideTargetId
import app.reelvocab.core.designsystem.guide.GuideTargetShape
import app.reelvocab.core.designsystem.guide.guideTarget
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.today.R

@Composable
fun HomeHeader(
    deckWordCount: Int,
    streak: Int,
    dateLabel: String,
    pipActive: Boolean,
    unreadCount: Int,
    onOpenMenu: () -> Unit,
    onTogglePip: () -> Unit,
    onOpenAlarm: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val shownDeckCount = rememberCountUpValue(deckWordCount)
    val shownStreak = rememberCountUpValue(streak)
    val statusText = if (deckWordCount == 0) {
        stringResource(R.string.today_status_welcome)
    } else {
        val words = pluralStringResource(
            R.plurals.today_words_in_deck,
            deckWordCount,
            shownDeckCount,
        )
        val streakLabel = pluralStringResource(
            R.plurals.today_day_streak,
            streak,
            shownStreak,
        )
        stringResource(R.string.today_status_line, words, streakLabel)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.base),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ReelTheme.spacing.l,
                    top = ReelTheme.spacing.m,
                    end = ReelTheme.spacing.l,
                    bottom = ReelTheme.spacing.s,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xxs),
            ) {
                HeaderActionButton(
                    icon = ReelIcons.Grid2x2,
                    contentDescription = stringResource(R.string.today_menu),
                    onClick = onOpenMenu,
                    modifier = Modifier,
                )
                Text(
                    text = stringResource(R.string.today_wordmark),
                    style = ReelTheme.type.titleL.copy(
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                    ),
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = ReelTheme.spacing.xxs),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderActionButton(
                        icon = ReelIcons.PictureInPicture2,
                        contentDescription = stringResource(
                            if (pipActive) R.string.today_pip_on else R.string.today_pip_off,
                        ),
                        onClick = onTogglePip,
                        active = pipActive,
                        modifier = Modifier.guideTarget(GuideTargetId.BUBBLE, GuideTargetShape.Circle),
                    )
                    HeaderActionButton(
                        icon = ReelIcons.AlarmClock,
                        contentDescription = stringResource(R.string.today_label_alarm),
                        onClick = onOpenAlarm,
                        modifier = Modifier.guideTarget(GuideTargetId.ALARM, GuideTargetShape.Circle),
                    )
                    Box(
                        modifier = Modifier
                            .guideTarget(GuideTargetId.BELL, GuideTargetShape.Circle)
                            .size(ReelTheme.spacing.minTouchTarget),
                    ) {
                        HeaderActionButton(
                            icon = ReelIcons.Bell,
                            contentDescription = stringResource(R.string.today_label_notifications),
                            onClick = onOpenNotifications,
                            modifier = Modifier.matchParentSize(),
                        )
                        if (unreadCount > 0) {
                            Text(
                                text = if (unreadCount > 99) {
                                    stringResource(R.string.today_unread_overflow)
                                } else {
                                    unreadCount.toString()
                                },
                                style = ReelTheme.type.sectionLabel.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                ),
                                color = colors.onAccent,
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(colors.gold)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
            if (dateLabel.isNotBlank()) {
                Text(
                    text = dateLabel,
                    style = ReelTheme.type.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.padding(top = ReelTheme.spacing.s),
                )
            }
            Text(
                text = statusText,
                style = ReelTheme.type.sectionTitle,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = ReelTheme.spacing.xxs),
            )
        }
    }
}

@Composable
private fun HeaderActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val colors = ReelTheme.colors
    IconButton(
        onClick = onClick,
        modifier = modifier.size(ReelTheme.spacing.minTouchTarget),
    ) {
        Box(
            modifier = Modifier
                .size(ReelTheme.spacing.xxxl)
                .clip(CircleShape)
                .background(colors.elevated)
                .border(
                    width = ReelTheme.spacing.hairline,
                    color = if (active) colors.gold else colors.strokeSubtle,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) colors.gold else colors.textSecondary,
                modifier = Modifier.size(ReelTheme.spacing.iconM),
            )
        }
    }
}
