package app.reelvocab.core.designsystem.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
class ReelMotion(
    val fastMs: Int,
    val standardMs: Int,
    val emphasizedMs: Int,
    val sheetStiffness: Float,
    val sheetDampingRatio: Float,
    val captureScaleFrom: Float,
    val pulseMs: Int,
    val standardEasing: Easing,
    val tabMs: Int = 180,
    val tabSlide: Dp = 8.dp,
    val pushExitMs: Int = 90,
    val pushEnterMs: Int = 210,
    val pushScaleFrom: Float = 0.96f,
    val countUpMs: Int = 400,
    val countUpEasing: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f),
    val flipMs: Int = 320,
    val celebrationMs: Int = 700,
    val skeletonMs: Int = 1200,
    val pressScale: Float = 0.97f,
    val pressStiffness: Float = 900f,
    val pressDampingRatio: Float = 0.72f,
) {
    val fastSpec: FiniteAnimationSpec<Float>
        get() = tween(durationMillis = fastMs, easing = standardEasing)

    val standardSpec: FiniteAnimationSpec<Float>
        get() = tween(durationMillis = standardMs, easing = standardEasing)

    val emphasizedSpec: FiniteAnimationSpec<Float>
        get() = tween(durationMillis = emphasizedMs, easing = standardEasing)

    val sheetSpec: FiniteAnimationSpec<Float>
        get() = spring(
            dampingRatio = sheetDampingRatio,
            stiffness = sheetStiffness,
        )

    val pressSpec: FiniteAnimationSpec<Float>
        get() = spring(
            dampingRatio = pressDampingRatio,
            stiffness = pressStiffness,
        )

    companion object {
        val Standard = ReelMotion(
            fastMs = 150,
            standardMs = 220,
            emphasizedMs = 250,
            sheetStiffness = 380f,
            sheetDampingRatio = 0.85f,
            captureScaleFrom = 0.96f,
            pulseMs = 200,
            standardEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f),
            tabMs = 180,
            tabSlide = 8.dp,
            pushExitMs = 90,
            pushEnterMs = 210,
            pushScaleFrom = 0.96f,
            countUpMs = 400,
            countUpEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f),
            flipMs = 320,
            celebrationMs = 700,
            skeletonMs = 1200,
            pressScale = 0.97f,
            pressStiffness = 900f,
            pressDampingRatio = 0.72f,
        )

        val Reduced = ReelMotion(
            fastMs = 0,
            standardMs = 0,
            emphasizedMs = 0,
            sheetStiffness = 380f,
            sheetDampingRatio = 1f,
            captureScaleFrom = 1f,
            pulseMs = 0,
            standardEasing = LinearEasing,
            tabMs = 0,
            tabSlide = 0.dp,
            pushExitMs = 0,
            pushEnterMs = 0,
            pushScaleFrom = 1f,
            countUpMs = 0,
            countUpEasing = LinearEasing,
            flipMs = 0,
            celebrationMs = 0,
            skeletonMs = 0,
            pressScale = 1f,
            pressStiffness = 900f,
            pressDampingRatio = 1f,
        )
    }
}

class ReelHaptics internal constructor(
    private val view: View?,
    private val enabled: Boolean = view != null,
) {
    fun tick() {
        perform(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun confirm() {
        perform(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun save() = confirm()

    fun success() {
        perform(confirmOrLongPress())
    }

    fun error() {
        perform(rejectOrLongPress())
    }

    fun doubleTap() {
        if (!enabled) return
        val target = view ?: return
        target.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        target.postDelayed(
            { target.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) },
            DOUBLE_TAP_DELAY_MS,
        )
    }

    fun goalReached() {
        success()
        doubleTap()
    }

    private fun perform(constant: Int) {
        if (!enabled) return
        view?.performHapticFeedback(constant)
    }

    private fun confirmOrLongPress(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }

    private fun rejectOrLongPress(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }

    private companion object {
        const val DOUBLE_TAP_DELAY_MS = 90L
    }
}
