package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

enum class MotionPreference(val label: String) {
    SYSTEM("System"),
    FULL("Full"),
    REDUCED("Reduced")
}

val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Calibrated studio motion tokens:
 * - Short durations (150–260ms) for micro-interactions
 * - Crisp ease-out (no sluggish overshoot) for view transitions
 * - Always resolves to snap()/None when reduced motion is active
 */
object NexaMotion {
    val CrispOut = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val MICRO_MS = 180
    const val VIEW_MS = 280

    fun <T> microSpring(reduced: Boolean): FiniteAnimationSpec<T> =
        if (reduced) snap()
        else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)

    fun <T> microTween(reduced: Boolean, durationMs: Int = MICRO_MS): FiniteAnimationSpec<T> =
        if (reduced) snap()
        else tween(durationMillis = durationMs, easing = CrispOut)

    fun routeEnter(reduced: Boolean): EnterTransition =
        if (reduced) EnterTransition.None
        else fadeIn(tween(VIEW_MS, easing = CrispOut)) +
            slideInHorizontally(tween(VIEW_MS, easing = CrispOut)) { (it * 0.05f).toInt() }

    fun routeExit(reduced: Boolean): ExitTransition =
        if (reduced) ExitTransition.None
        else fadeOut(tween(180, easing = CrispOut))

    fun routePopEnter(reduced: Boolean): EnterTransition =
        if (reduced) EnterTransition.None
        else fadeIn(tween(VIEW_MS, easing = CrispOut)) +
            slideInHorizontally(tween(VIEW_MS, easing = CrispOut)) { -(it * 0.05f).toInt() }

    fun routePopExit(reduced: Boolean): ExitTransition =
        if (reduced) ExitTransition.None
        else fadeOut(tween(180, easing = CrispOut)) +
            slideOutHorizontally(tween(180, easing = CrispOut)) { (it * 0.04f).toInt() }

    fun <S> tabTransition(reduced: Boolean): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        if (reduced) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            (fadeIn(tween(200, easing = CrispOut)))
                .togetherWith(fadeOut(tween(140, easing = CrispOut)))
        }
    }
}

@Composable
fun rememberShouldReduceMotion(preference: MotionPreference): Boolean {
    val context = LocalContext.current
    val systemPrefersReduced = remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }
    return when (preference) {
        MotionPreference.SYSTEM -> systemPrefersReduced
        MotionPreference.REDUCED -> true
        MotionPreference.FULL -> false
    }
}
