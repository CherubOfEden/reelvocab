package app.reelvocab.ui

import app.reelvocab.core.designsystem.icon.ReelIcons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.reelvocab.R
import app.reelvocab.core.designsystem.component.AudioBarState
import app.reelvocab.core.designsystem.component.AuroraBackground
import app.reelvocab.core.designsystem.component.AudioPlayerBar
import app.reelvocab.core.designsystem.component.BubbleOrb
import app.reelvocab.core.designsystem.component.ConfirmDestructive
import app.reelvocab.core.designsystem.component.CountUpText
import app.reelvocab.core.designsystem.component.FlipCard
import app.reelvocab.core.designsystem.component.GoalRing
import app.reelvocab.core.designsystem.component.EmptyState
import app.reelvocab.core.designsystem.component.ErrorState
import app.reelvocab.core.designsystem.component.GradeBar
import app.reelvocab.core.designsystem.component.GradeLabels
import app.reelvocab.core.designsystem.component.GradeTone
import app.reelvocab.core.designsystem.component.InlineError
import app.reelvocab.core.designsystem.component.ListRow
import app.reelvocab.core.designsystem.component.LoadingState
import app.reelvocab.core.designsystem.component.OfflineBanner
import app.reelvocab.core.designsystem.component.OrbState
import app.reelvocab.core.designsystem.component.PermissionSheet
import app.reelvocab.core.designsystem.component.Reeli
import app.reelvocab.core.designsystem.component.ReeliMood
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelChip
import app.reelvocab.core.designsystem.component.ReelSheet
import app.reelvocab.core.designsystem.component.ReelSwitch
import app.reelvocab.core.designsystem.component.ReviewProgressDots
import app.reelvocab.core.designsystem.component.SectionHeader
import app.reelvocab.core.designsystem.component.SettingsGroup
import app.reelvocab.core.designsystem.component.SettingsGroupItem
import app.reelvocab.core.designsystem.component.Skeleton
import app.reelvocab.core.designsystem.component.SkeletonList
import app.reelvocab.core.designsystem.component.StatTile
import app.reelvocab.core.designsystem.component.StreakRing
import app.reelvocab.core.designsystem.component.WaveformMini
import app.reelvocab.core.designsystem.component.WordCard
import app.reelvocab.core.designsystem.component.WordCardLabels
import app.reelvocab.core.designsystem.component.WordCardModel
import app.reelvocab.core.designsystem.icon.ReelIcon
import app.reelvocab.core.designsystem.illustration.ReelIllustration
import app.reelvocab.core.designsystem.illustration.ReelIllustrationArt
import app.reelvocab.core.designsystem.theme.ReelBrushes
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.theme.reelSurface
import kotlinx.serialization.Serializable

@Serializable
data object DesignSystemRoute

private enum class GallerySheet { None, Cards, Permission, Confirm }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignSystemGallery(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val haptics = ReelTheme.haptics
    var lastGrade by remember { mutableStateOf<GradeTone?>(null) }
    var playing by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(GallerySheet.None) }
    var selectedChip by remember { mutableStateOf(0) }
    var switchOn by remember { mutableStateOf(true) }
    var motionTab by remember { mutableIntStateOf(0) }
    var screenPushed by remember { mutableStateOf(false) }
    var countValue by remember { mutableIntStateOf(12) }
    var showSkeleton by remember { mutableStateOf(true) }
    var flipDemo by remember { mutableStateOf(false) }
    var goalFireToken by remember { mutableIntStateOf(0) }
    var orbState by remember { mutableStateOf(OrbState.Idle) }
    var orbLevel by remember { mutableFloatStateOf(0.5f) }
    var showThemeLab by remember { mutableStateOf(false) }

    if (showThemeLab) {
        ThemeLabScreen(onBack = { showThemeLab = false })
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.base)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.s, vertical = spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = ReelIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.common_back),
                    tint = colors.textSecondary,
                )
            }
            Text(
                text = stringResource(R.string.gallery_title),
                style = ReelTheme.type.titleL,
                color = colors.textPrimary,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenH)
                .padding(bottom = spacing.huge),
            verticalArrangement = Arrangement.spacedBy(spacing.xxl),
        ) {
            GallerySection(title = stringResource(R.string.gallery_section_theme_lab)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    Text(
                        text = stringResource(R.string.gallery_theme_lab_body),
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_open_theme_lab),
                        onClick = { showThemeLab = true },
                        fillWidth = false,
                        style = ReelButtonStyle.Secondary,
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_color)) {
                val swatches = listOf(
                    stringResource(R.string.gallery_color_base) to colors.base,
                    stringResource(R.string.gallery_color_surface) to colors.surface,
                    stringResource(R.string.gallery_color_elevated) to colors.elevated,
                    stringResource(R.string.gallery_color_stroke) to colors.strokeSubtle,
                    stringResource(R.string.gallery_color_text_primary) to colors.textPrimary,
                    stringResource(R.string.gallery_color_text_secondary) to colors.textSecondary,
                    stringResource(R.string.gallery_color_text_tertiary) to colors.textTertiary,
                    stringResource(R.string.gallery_color_gold) to colors.accent,
                    stringResource(R.string.gallery_color_gold_dim) to colors.accentMuted,
                    stringResource(R.string.gallery_color_teal) to colors.secondary,
                    stringResource(R.string.gallery_color_rose) to colors.error,
                    stringResource(R.string.gallery_color_green) to colors.success,
                    stringResource(R.string.gallery_color_surface_high) to colors.surfaceHigh,
                    stringResource(R.string.gallery_color_aura_gold) to colors.auraGold,
                    stringResource(R.string.gallery_color_aura_rose) to colors.auraRose,
                    stringResource(R.string.gallery_color_aura_violet) to colors.auraViolet,
                    stringResource(R.string.gallery_color_aura_teal) to colors.auraTeal,
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    swatches.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.s),
                        ) {
                            row.forEach { (label, color) ->
                                Swatch(label = label, color = color, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_radii)) {
                RadiusSamples()
            }

            GallerySection(title = stringResource(R.string.gallery_section_surfaces)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    listOf(
                        stringResource(R.string.gallery_surface_0) to 0,
                        stringResource(R.string.gallery_surface_1) to 1,
                        stringResource(R.string.gallery_surface_2) to 2,
                        stringResource(R.string.gallery_surface_3) to 3,
                    ).forEach { (label, level) ->
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            Text(
                                text = label,
                                style = ReelTheme.type.label,
                                color = colors.textSecondary,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .reelSurface(
                                        level = level,
                                        shape = RoundedCornerShape(ReelTheme.radius.card),
                                    ),
                            )
                        }
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_gradients)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    GradientSwatch(
                        label = stringResource(R.string.gallery_gradient_accent),
                        modifier = Modifier.background(
                            brush = ReelBrushes.accent,
                            shape = RoundedCornerShape(ReelTheme.radius.card),
                        ),
                    )
                    GradientSwatch(
                        label = stringResource(R.string.gallery_gradient_aura),
                        modifier = Modifier.background(
                            brush = ReelBrushes.aura,
                            shape = RoundedCornerShape(ReelTheme.radius.card),
                        ),
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_aurora)) {
                val reduceMotion = ReelTheme.motion.standardMs == 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.m),
                ) {
                    AuroraPreview(
                        dark = true,
                        label = stringResource(R.string.gallery_orb_dark),
                        animate = !reduceMotion,
                        modifier = Modifier.weight(1f),
                    )
                    AuroraPreview(
                        dark = false,
                        label = stringResource(R.string.gallery_orb_light),
                        animate = !reduceMotion,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_type)) {
                TypeSamples()
            }

            GallerySection(title = stringResource(R.string.gallery_section_buttons)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    ReelButton(
                        text = stringResource(R.string.gallery_btn_primary),
                        onClick = {},
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_btn_secondary),
                        onClick = {},
                        style = ReelButtonStyle.Secondary,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_btn_ghost),
                        onClick = {},
                        style = ReelButtonStyle.Ghost,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_btn_destructive),
                        onClick = {},
                        style = ReelButtonStyle.Destructive,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_btn_loading),
                        onClick = {},
                        loading = true,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_btn_disabled),
                        onClick = {},
                        enabled = false,
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_chips)) {
                val chipLabels = listOf(
                    R.string.gallery_chip_all,
                    R.string.gallery_chip_due,
                    R.string.gallery_chip_words,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                        chipLabels.forEachIndexed { index, label ->
                            ReelChip(
                                text = stringResource(label),
                                selected = selectedChip == index,
                                onClick = { selectedChip = index },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                        ReelChip(
                            text = stringResource(R.string.gallery_btn_disabled),
                            selected = false,
                            onClick = {},
                            enabled = false,
                        )
                        ReelChip(
                            text = stringResource(R.string.gallery_btn_primary),
                            selected = true,
                            onClick = {},
                            enabled = false,
                        )
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_components)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.cardGap)) {
                    SectionHeader(text = stringResource(R.string.gallery_section_header_label))
                    ListRow(
                        title = stringResource(R.string.gallery_list_row_title),
                        subtitle = stringResource(R.string.gallery_list_row_subtitle),
                        icon = {
                            ReelIcon(
                                imageVector = ReelIcons.Clapperboard,
                                contentDescription = null,
                                modifier = Modifier.size(spacing.iconM),
                            )
                        },
                        trailing = {
                            Text(
                                text = stringResource(R.string.gallery_list_row_trailing),
                                style = ReelTheme.type.bodyM,
                                color = colors.textSecondary,
                            )
                        },
                        onClick = {},
                    )
                    SettingsGroup(
                        rows = listOf(
                            SettingsGroupItem(
                                title = stringResource(R.string.gallery_settings_row_one),
                                value = stringResource(R.string.gallery_settings_value_on),
                            ),
                            SettingsGroupItem(
                                title = stringResource(R.string.gallery_settings_row_two),
                                onClick = {},
                            ),
                        ),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_switch_label),
                            style = ReelTheme.type.bodyM,
                            color = colors.textPrimary,
                        )
                        ReelSwitch(
                            checked = switchOn,
                            onCheckedChange = { switchOn = it },
                        )
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_cards)) {
                val model = WordCardModel(
                    headword = stringResource(R.string.gallery_word),
                    ipa = stringResource(R.string.gallery_ipa),
                    partOfSpeech = stringResource(R.string.gallery_pos),
                    meaning = stringResource(R.string.gallery_meaning),
                    sentence = stringResource(R.string.gallery_sentence),
                    target = stringResource(R.string.gallery_word),
                    sourceTitle = stringResource(R.string.gallery_film),
                    sourceTimestampMs = 5_046_000L,
                    sourceTint = colors.secondary,
                    isAiContext = true,
                    hasAudio = true,
                    difficulty = 3,
                    synonyms = listOf(
                        stringResource(R.string.gallery_syn_1),
                        stringResource(R.string.gallery_syn_2),
                        stringResource(R.string.gallery_syn_3),
                    ),
                    antonyms = listOf(stringResource(R.string.gallery_ant_1)),
                )
                val labels = WordCardLabels(
                    ai = stringResource(R.string.gallery_ai),
                    playPronunciation = stringResource(R.string.gallery_play_pronunciation),
                    tag = stringResource(R.string.gallery_tag),
                    more = stringResource(R.string.gallery_more),
                    synonyms = stringResource(R.string.card_synonyms),
                    antonyms = stringResource(R.string.card_antonyms),
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    WordCard(
                        model = model,
                        labels = labels,
                        onClick = {},
                        onTag = {},
                        onMore = {},
                    )
                    WordCard(
                        model = model,
                        labels = labels,
                        onClick = {},
                        onTag = {},
                        onMore = {},
                        compact = true,
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_grading)) {
                val gradeLabels = GradeLabels(
                    again = stringResource(R.string.gallery_grade_again),
                    hard = stringResource(R.string.gallery_grade_hard),
                    good = stringResource(R.string.gallery_grade_good),
                    easy = stringResource(R.string.gallery_grade_easy),
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    GradeBar(
                        labels = gradeLabels,
                        onGrade = { tone ->
                            lastGrade = tone
                        },
                    )
                    val grade = lastGrade
                    if (grade != null) {
                        Text(
                            text = stringResource(
                                R.string.gallery_last_grade,
                                gradeText(grade, gradeLabels),
                            ),
                            style = ReelTheme.type.label,
                            color = colors.textTertiary,
                        )
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_progress)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xl),
                    ) {
                        StreakRing(
                            current = 4,
                            label = stringResource(R.string.gallery_streak_label),
                        )
                        ReviewProgressDots(total = 5, current = 2)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                        StatTile(
                            label = stringResource(R.string.gallery_stat_words),
                            value = stringResource(R.string.gallery_stat_words_value),
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = stringResource(R.string.gallery_stat_films),
                            value = stringResource(R.string.gallery_stat_films_value),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    StatTile(
                        label = stringResource(R.string.gallery_stat_accuracy),
                        value = stringResource(R.string.gallery_stat_accuracy_value),
                        delta = stringResource(R.string.gallery_stat_delta),
                        accent = colors.secondary,
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_audio)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    WaveformMini(
                        amplitudes = listOf(0.3f, 0.6f, 0.9f, 0.5f, 0.75f, 0.4f, 1f, 0.55f, 0.2f),
                        active = playing,
                    )
                    AudioPlayerBar(
                        state = AudioBarState(
                            available = true,
                            playing = playing,
                            progress = 0.35f,
                            label = stringResource(R.string.gallery_audio_label),
                            kept = false,
                        ),
                        playLabel = stringResource(R.string.gallery_audio_play),
                        pauseLabel = stringResource(R.string.gallery_audio_pause),
                        keepLabel = stringResource(R.string.gallery_audio_keep),
                        keptLabel = stringResource(R.string.gallery_audio_kept),
                        unavailableLabel = stringResource(R.string.gallery_audio_unavailable),
                        onPlayPause = { playing = !playing },
                        onKeep = {},
                    )
                    AudioPlayerBar(
                        state = AudioBarState(
                            available = false,
                            playing = false,
                            progress = 0f,
                            label = stringResource(R.string.gallery_audio_label),
                            kept = false,
                        ),
                        playLabel = stringResource(R.string.gallery_audio_play),
                        pauseLabel = stringResource(R.string.gallery_audio_pause),
                        keepLabel = stringResource(R.string.gallery_audio_keep),
                        keptLabel = stringResource(R.string.gallery_audio_kept),
                        unavailableLabel = stringResource(R.string.gallery_audio_unavailable),
                        onPlayPause = {},
                        onKeep = null,
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_motion)) {
                val motion = ReelTheme.motion
                Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    ReelButton(
                        text = stringResource(R.string.gallery_motion_press),
                        onClick = { haptics.tick() },
                        style = ReelButtonStyle.Secondary,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_motion_tab),
                        onClick = { motionTab = if (motionTab == 0) 1 else 0 },
                        style = ReelButtonStyle.Secondary,
                    )
                    AnimatedContent(
                        targetState = motionTab,
                        transitionSpec = {
                            if (motion.tabMs == 0) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (
                                    fadeIn(tween(motion.tabMs, easing = motion.standardEasing)) +
                                        slideInVertically(
                                            animationSpec = tween(
                                                motion.tabMs,
                                                easing = motion.standardEasing,
                                            ),
                                            initialOffsetY = { it },
                                        )
                                    ).togetherWith(
                                    fadeOut(tween(motion.tabMs, easing = motion.standardEasing)) +
                                        slideOutVertically(
                                            animationSpec = tween(
                                                motion.tabMs,
                                                easing = motion.standardEasing,
                                            ),
                                            targetOffsetY = { -it },
                                        ),
                                )
                            }
                        },
                        label = "galleryTabTransition",
                    ) { tab ->
                        Text(
                            text = stringResource(
                                if (tab == 0) {
                                    R.string.gallery_motion_tab_a
                                } else {
                                    R.string.gallery_motion_tab_b
                                },
                            ),
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    ) {
                        ReelButton(
                            text = stringResource(R.string.gallery_motion_push),
                            onClick = { screenPushed = true },
                            style = ReelButtonStyle.Secondary,
                            fillWidth = false,
                            modifier = Modifier.weight(1f),
                        )
                        ReelButton(
                            text = stringResource(R.string.gallery_motion_pop),
                            onClick = { screenPushed = false },
                            style = ReelButtonStyle.Secondary,
                            fillWidth = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AnimatedContent(
                        targetState = screenPushed,
                        transitionSpec = {
                            if (motion.pushEnterMs == 0) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (
                                    fadeIn(
                                        tween(
                                            motion.pushEnterMs,
                                            easing = motion.standardEasing,
                                        ),
                                    ) + scaleIn(
                                        animationSpec = tween(
                                            motion.pushEnterMs,
                                            easing = motion.standardEasing,
                                        ),
                                        initialScale = motion.pushScaleFrom,
                                    )
                                    ).togetherWith(
                                    fadeOut(
                                        tween(
                                            motion.pushExitMs,
                                            easing = motion.standardEasing,
                                        ),
                                    ),
                                )
                            }
                        },
                        label = "galleryPushPop",
                    ) { pushed ->
                        Text(
                            text = stringResource(
                                if (pushed) {
                                    R.string.gallery_motion_screen_b
                                } else {
                                    R.string.gallery_motion_screen_a
                                },
                            ),
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.m),
                    ) {
                        CountUpText(
                            value = countValue,
                            style = ReelTheme.type.sectionTitle,
                            color = colors.textPrimary,
                        )
                        ReelButton(
                            text = stringResource(R.string.gallery_motion_count),
                            onClick = { countValue = if (countValue == 12) 48 else 12 },
                            style = ReelButtonStyle.Secondary,
                            fillWidth = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ReelButton(
                        text = stringResource(R.string.gallery_motion_skeleton),
                        onClick = { showSkeleton = !showSkeleton },
                        style = ReelButtonStyle.Secondary,
                    )
                    if (showSkeleton) {
                        SkeletonList(rows = 2, rowHeight = 56.dp)
                    } else {
                        Skeleton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                        )
                    }
                    ReelButton(
                        text = stringResource(R.string.gallery_motion_flip),
                        onClick = { flipDemo = !flipDemo },
                        style = ReelButtonStyle.Secondary,
                    )
                    FlipCard(
                        flipped = flipDemo,
                        front = {
                            MotionDemoFace(
                                text = stringResource(R.string.gallery_motion_front),
                            )
                        },
                        back = {
                            MotionDemoFace(
                                text = stringResource(R.string.gallery_motion_back),
                            )
                        },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.l),
                    ) {
                        GoalRing(
                            reviewedToday = 10,
                            goal = 10,
                            celebrationToken = goalFireToken,
                        )
                        ReelButton(
                            text = stringResource(R.string.gallery_motion_goal),
                            onClick = { goalFireToken += 1 },
                            style = ReelButtonStyle.Secondary,
                            fillWidth = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_orb)) {
                val currentTheme = stringResource(
                    if (colors.isDark) {
                        R.string.gallery_orb_dark
                    } else {
                        R.string.gallery_orb_light
                    },
                )
                val oppositeTheme = stringResource(
                    if (colors.isDark) {
                        R.string.gallery_orb_light
                    } else {
                        R.string.gallery_orb_dark
                    },
                )
                val reduceMotion = ReelTheme.motion.standardMs == 0
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.m),
                    ) {
                        OrbThemePreview(
                            label = stringResource(
                                R.string.gallery_orb_preview_label,
                                currentTheme,
                                96,
                            ),
                            state = orbState,
                            level = orbLevel,
                            orbSize = 96.dp,
                            modifier = Modifier.weight(1f),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            ReelTheme(
                                darkTheme = !colors.isDark,
                                reduceMotion = reduceMotion,
                            ) {
                                OrbThemePreview(
                                    label = stringResource(
                                        R.string.gallery_orb_preview_label,
                                        oppositeTheme,
                                        96,
                                    ),
                                    state = orbState,
                                    level = orbLevel,
                                    orbSize = 96.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.m),
                    ) {
                        OrbThemePreview(
                            label = stringResource(
                                R.string.gallery_orb_preview_label,
                                currentTheme,
                                160,
                            ),
                            state = orbState,
                            level = orbLevel,
                            orbSize = 160.dp,
                            modifier = Modifier.width(172.dp),
                        )
                        ReelTheme(
                            darkTheme = !colors.isDark,
                            reduceMotion = reduceMotion,
                        ) {
                            OrbThemePreview(
                                label = stringResource(
                                    R.string.gallery_orb_preview_label,
                                    oppositeTheme,
                                    160,
                                ),
                                state = orbState,
                                level = orbLevel,
                                orbSize = 160.dp,
                                modifier = Modifier.width(172.dp),
                            )
                        }
                    }
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        OrbState.entries.forEachIndexed { index, entry ->
                            SegmentedButton(
                                selected = orbState == entry,
                                onClick = { orbState = entry },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = OrbState.entries.size,
                                ),
                            ) {
                                Text(
                                    text = stringResource(entry.labelRes()),
                                    style = ReelTheme.type.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.m),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.gallery_orb_level,
                                (orbLevel * 100f).toInt(),
                            ),
                            style = ReelTheme.type.label,
                            color = colors.textSecondary,
                        )
                        Slider(
                            value = orbLevel,
                            onValueChange = { orbLevel = it },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_reeli)) {
                val currentTheme = stringResource(
                    if (colors.isDark) R.string.gallery_orb_dark else R.string.gallery_orb_light,
                )
                val oppositeTheme = stringResource(
                    if (colors.isDark) R.string.gallery_orb_light else R.string.gallery_orb_dark,
                )
                val reduceMotion = ReelTheme.motion.standardMs == 0
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    ReeliThemeRow(label = currentTheme)
                    ReelTheme(
                        darkTheme = !colors.isDark,
                        reduceMotion = reduceMotion,
                    ) {
                        ReeliThemeRow(label = oppositeTheme)
                    }
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_states)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    LoadingState(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface),
                        message = stringResource(R.string.gallery_loading_message),
                    )
                    OfflineBanner(
                        message = stringResource(R.string.gallery_offline),
                        retryLabel = stringResource(R.string.gallery_offline_retry),
                        onRetry = {},
                    )
                    InlineError(text = stringResource(R.string.gallery_inline_error))
                    EmptyState(
                        title = stringResource(R.string.gallery_empty_title),
                        body = stringResource(R.string.gallery_empty_body),
                        ctaLabel = stringResource(R.string.gallery_empty_cta),
                        onCta = {},
                        illustration = ReelIllustration.EmptyDeck,
                    )
                    ErrorState(
                        title = stringResource(R.string.gallery_error_title),
                        body = stringResource(R.string.gallery_error_body),
                        retryLabel = stringResource(R.string.gallery_error_retry),
                        onRetry = {},
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_sheets)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    ReelButton(
                        text = stringResource(R.string.gallery_open_sheet),
                        onClick = { sheet = GallerySheet.Cards },
                        style = ReelButtonStyle.Secondary,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_open_permission),
                        onClick = { sheet = GallerySheet.Permission },
                        style = ReelButtonStyle.Secondary,
                    )
                    ReelButton(
                        text = stringResource(R.string.gallery_open_confirm),
                        onClick = { sheet = GallerySheet.Confirm },
                        style = ReelButtonStyle.Secondary,
                    )
                }
            }

            GallerySection(title = stringResource(R.string.gallery_section_illustrations)) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    listOf(
                        ReelIllustration.Poster,
                        ReelIllustration.EmptyDeck,
                        ReelIllustration.Ticket,
                        ReelIllustration.Projector,
                    ).chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.m),
                        ) {
                            row.forEach { illustration ->
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ReelIllustrationArt(illustration = illustration)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    when (sheet) {
        GallerySheet.None -> Unit

        GallerySheet.Cards -> ReelSheet(
            onDismiss = { sheet = GallerySheet.None },
            title = stringResource(R.string.gallery_sheet_title),
        ) {
            Text(
                text = stringResource(R.string.gallery_sheet_body),
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(ReelTheme.spacing.xxl))
            ReelButton(
                text = stringResource(R.string.common_close),
                onClick = { sheet = GallerySheet.None },
            )
        }

        GallerySheet.Permission -> PermissionSheet(
            icon = ReelIcons.ScanText,
            title = stringResource(R.string.gallery_permission_title),
            body = stringResource(R.string.gallery_permission_body),
            why = stringResource(R.string.gallery_permission_why),
            confirmLabel = stringResource(R.string.gallery_permission_confirm),
            onConfirm = { sheet = GallerySheet.None },
            onDismiss = { sheet = GallerySheet.None },
        )

        GallerySheet.Confirm -> ConfirmDestructive(
            title = stringResource(R.string.gallery_confirm_title),
            body = stringResource(R.string.gallery_confirm_body),
            confirmLabel = stringResource(R.string.gallery_confirm_yes),
            dismissLabel = stringResource(R.string.gallery_confirm_no),
            onConfirm = { sheet = GallerySheet.None },
            onDismiss = { sheet = GallerySheet.None },
        )
    }
}

private fun OrbState.labelRes(): Int = when (this) {
    OrbState.Idle -> R.string.gallery_orb_idle
    OrbState.Listening -> R.string.gallery_orb_listening
    OrbState.Thinking -> R.string.gallery_orb_thinking
    OrbState.Sleeping -> R.string.gallery_orb_sleeping
    OrbState.Success -> R.string.gallery_orb_success
}

@Composable
private fun MotionDemoFace(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .reelSurface(
                level = 1,
                shape = RoundedCornerShape(ReelTheme.radius.card),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ReelTheme.type.titleM,
            color = ReelTheme.colors.textPrimary,
        )
    }
}


@Composable
private fun OrbThemePreview(
    label: String,
    state: OrbState,
    level: Float,
    orbSize: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val reduceMotion = ReelTheme.motion.standardMs == 0
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(ReelTheme.radius.cardSmall))
                .background(colors.surface)
                .padding(vertical = spacing.m, horizontal = spacing.xs),
            contentAlignment = Alignment.Center,
        ) {
            BubbleOrb(
                state = state,
                level = level,
                size = orbSize,
                animate = !reduceMotion,
            )
        }
        Text(
            text = label,
            style = ReelTheme.type.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun ReeliThemeRow(label: String) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = label,
            style = ReelTheme.type.label,
            color = colors.textSecondary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            ReeliMood.entries.forEach { mood ->
                ReeliThemePreview(mood = mood)
            }
        }
    }
}

@Composable
private fun AuroraPreview(
    dark: Boolean,
    label: String,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    ReelTheme(darkTheme = dark) {
        val colors = ReelTheme.colors
        val spacing = ReelTheme.spacing
        Box(
            modifier = modifier
                .height(180.dp)
                .clip(RoundedCornerShape(ReelTheme.radius.card)),
        ) {
            AuroraBackground(
                dark = dark,
                modifier = Modifier.fillMaxSize(),
                animate = animate,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(spacing.m),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = label,
                        style = ReelTheme.type.label,
                        color = colors.textSecondary,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .reelSurface(
                                level = 1,
                                shape = RoundedCornerShape(ReelTheme.radius.cardSmall),
                            )
                            .padding(spacing.m),
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_aurora_card),
                            style = ReelTheme.type.titleM,
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReeliThemePreview(mood: ReeliMood) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val reduceMotion = ReelTheme.motion.standardMs == 0
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(ReelTheme.radius.cardSmall))
                .background(colors.surface)
                .padding(spacing.s),
            contentAlignment = Alignment.Center,
        ) {
            Reeli(
                mood = mood,
                animate = !reduceMotion,
                modifier = Modifier.size(96.dp),
            )
        }
        Text(
            text = stringResource(mood.labelRes()),
            style = ReelTheme.type.caption,
            color = colors.textSecondary,
        )
    }
}

private fun ReeliMood.labelRes(): Int = when (this) {
    ReeliMood.Idle -> R.string.gallery_reeli_idle
    ReeliMood.Listening -> R.string.gallery_reeli_listening
    ReeliMood.Thinking -> R.string.gallery_reeli_thinking
    ReeliMood.Happy -> R.string.gallery_reeli_happy
    ReeliMood.Sleep -> R.string.gallery_reeli_sleep
}

@Composable
private fun GallerySection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = ReelTheme.type.label,
            color = ReelTheme.colors.textTertiary,
            modifier = Modifier.padding(bottom = ReelTheme.spacing.m),
        )
        content()
    }
}

@Composable
private fun Swatch(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ReelTheme.radius.tile)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(shape)
                .background(color)
                .border(ReelTheme.spacing.hairline, ReelTheme.colors.strokeSubtle, shape),
        )
        Spacer(Modifier.height(ReelTheme.spacing.xxs))
        Text(
            text = label,
            style = ReelTheme.type.label,
            color = ReelTheme.colors.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RadiusSamples() {
    val radius = ReelTheme.radius
    val spacing = ReelTheme.spacing
    val colors = ReelTheme.colors
    val samples = listOf(
        stringResource(R.string.gallery_radius_card) to radius.card,
        stringResource(R.string.gallery_radius_card_small) to radius.cardSmall,
        stringResource(R.string.gallery_radius_chip) to radius.chip,
        stringResource(R.string.gallery_radius_input) to radius.input,
        stringResource(R.string.gallery_radius_button) to radius.button,
        stringResource(R.string.gallery_radius_sheet) to radius.sheet,
        stringResource(R.string.gallery_radius_sheet_top) to radius.sheetTop,
        stringResource(R.string.gallery_radius_tile) to radius.tile,
    )
    Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
        samples.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                row.forEach { (label, corner) ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .reelSurface(
                                    level = 1,
                                    shape = RoundedCornerShape(corner),
                                ),
                        )
                        Spacer(Modifier.height(spacing.xxs))
                        Text(
                            text = label,
                            style = ReelTheme.type.label,
                            color = colors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradientSwatch(
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs)) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(56.dp),
        )
        Text(
            text = label,
            style = ReelTheme.type.label,
            color = ReelTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun TypeSamples() {
    val type = ReelTheme.type
    val colors = ReelTheme.colors
    val samples = listOf(
        stringResource(R.string.gallery_word) to R.string.gallery_type_hero,
        stringResource(R.string.gallery_film) to R.string.gallery_type_display_l,
        stringResource(R.string.gallery_word) to R.string.gallery_type_display_m,
        stringResource(R.string.gallery_film) to R.string.gallery_type_title_l,
        stringResource(R.string.gallery_sentence) to R.string.gallery_type_body_l,
        stringResource(R.string.gallery_meaning) to R.string.gallery_type_body_m,
        stringResource(R.string.gallery_pos) to R.string.gallery_type_label,
        stringResource(R.string.gallery_ipa) to R.string.gallery_type_ipa,
        stringResource(R.string.gallery_audio_label) to R.string.gallery_type_mono,
    )
    val styles = listOf(
        type.hero,
        type.displayL,
        type.displayM,
        type.titleL,
        type.bodyL,
        type.bodyM,
        type.label,
        type.ipa,
        type.mono,
    )
    Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m)) {
        samples.forEachIndexed { index, (sample, labelRes) ->
            Column {
                Text(
                    text = sample,
                    style = styles[index],
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(labelRes),
                    style = type.label,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

private fun gradeText(tone: GradeTone, labels: GradeLabels): String = when (tone) {
    GradeTone.Again -> labels.again
    GradeTone.Hard -> labels.hard
    GradeTone.Good -> labels.good
    GradeTone.Easy -> labels.easy
}
