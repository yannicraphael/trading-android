package ch.privat.chartcraft.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

private const val OPEN_MILLIS = 300
private const val CLOSE_MILLIS = 250
private const val TAB_OUT_MILLIS = 60
private const val TAB_IN_MILLIS = 90

/** Die untere Seite bewegt sich nur um diesen Teil der Breite mit. */
private const val LOWER_PAGE_SHARE = 4
private const val LOWER_PAGE_ALPHA = 0.5f
private val EaseOut = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Die neue Seite schiebt sich von rechts über die alte. */
internal fun openPage(): ContentTransform =
    slideInHorizontally(tween(OPEN_MILLIS, easing = EaseOut)) { it } togetherWith
        slideOutHorizontally(tween(OPEN_MILLIS, easing = EaseOut)) { -it / LOWER_PAGE_SHARE } +
        fadeOut(tween(OPEN_MILLIS), targetAlpha = LOWER_PAGE_ALPHA)

/** Die Seite gleitet weg, die vorherige liegt darunter. */
internal fun closePage(): ContentTransform = closePage(tween(CLOSE_MILLIS, easing = EaseOut), toRight = true)

/** Wie [closePage], aber im Takt des Fingers. Vom rechten Rand her gleitet die Seite nach links. */
internal fun dragPageAway(toRight: Boolean): ContentTransform =
    closePage(tween(CLOSE_MILLIS, easing = LinearEasing), toRight)

/** Tabs liegen nebeneinander, darum kein Vor und Zurück. Nacheinander, damit sich nie zwei Texte überdecken. */
internal fun switchTab(): ContentTransform =
    fadeIn(tween(TAB_IN_MILLIS, delayMillis = TAB_OUT_MILLIS, easing = LinearEasing)) togetherWith
        fadeOut(tween(TAB_OUT_MILLIS, easing = LinearEasing))

private fun closePage(slide: FiniteAnimationSpec<IntOffset>, toRight: Boolean): ContentTransform {
    val side = if (toRight) 1 else -1
    return slideInHorizontally(slide) { -side * it / LOWER_PAGE_SHARE } +
        fadeIn(tween(CLOSE_MILLIS, easing = LinearEasing), initialAlpha = LOWER_PAGE_ALPHA) togetherWith
        slideOutHorizontally(slide) { side * it }
}
