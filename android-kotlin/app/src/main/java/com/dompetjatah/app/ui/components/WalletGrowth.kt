package com.dompetjatah.app.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.dompetjatah.app.ui.theme.Motion
import com.dompetjatah.app.ui.theme.Radius

/**
 * The middle wallet card growing into the head of that wallet's page, and shrinking back.
 *
 * [openId] is the wallet whose page is open. [active] is off when there is no card to grow
 * from or shrink to: with reduce motion, and once another tab is chosen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Stable
class WalletGrowth(val shared: SharedTransitionScope, val openId: State<String?>, val active: State<Boolean>)

val LocalWalletGrowth = staticCompositionLocalOf<WalletGrowth?> { null }

/** The card never leaves the slider, so its own coming and going is told here. */
private class CardVisibility(override val transition: Transition<EnterExitState>) : AnimatedVisibilityScope

/** What a card puts on its [face], and on the text [inside] it. */
class CardGrowth(val face: Modifier = Modifier, val inside: Modifier = Modifier)

/**
 * For the card in the middle only; its neighbours move and fade with the slider.
 *
 * The face stays solid under the head that fades over it: two half-clear faces would show the
 * page behind. The words take turns, so the old and the new balance are never on top of each other.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun cardGrowth(id: String, middle: Boolean): CardGrowth {
    val growth = LocalWalletGrowth.current
    if (growth == null || !middle || !growth.active.value) return CardGrowth()
    val transition = updateTransition(if (growth.openId.value == id) EnterExitState.PostExit else EnterExitState.Visible, "kartu")
    val visibility = remember(transition) { CardVisibility(transition) }
    val words = transition.animateFloat({ if (targetState == EnterExitState.Visible) wordsIn else wordsOut }, "tulisan") {
        if (it == EnterExitState.Visible) 1f else 0f
    }
    return CardGrowth(
        face = growth.bounds(id, visibility, EnterTransition.None, ExitTransition.None, layer = 0f),
        inside = growth.steady().graphicsLayer { alpha = words.value },
    )
}

/** On the head of the page, inside the visibility of that page. */
@Composable
fun Modifier.grownFromCard(id: String, page: AnimatedVisibilityScope): Modifier {
    val growth = LocalWalletGrowth.current
    if (growth == null || !growth.active.value) return this
    return then(growth.bounds(id, page, fadeIn(wordsIn), fadeOut(wordsOut), layer = 1f))
}

private val wordsOut = tween<Float>(Motion.press)
private val wordsIn = tween<Float>(Motion.fast, delayMillis = Motion.press / 2)

/** Lays the inside of the head out once, at its final size. */
@Composable
fun Modifier.steadyWhileGrowing(): Modifier = LocalWalletGrowth.current?.let { then(it.steady()) } ?: this

@OptIn(ExperimentalSharedTransitionApi::class)
private fun WalletGrowth.steady(): Modifier = with(shared) { Modifier.skipToLookaheadSize() }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun WalletGrowth.bounds(
    id: String,
    visibility: AnimatedVisibilityScope,
    enter: EnterTransition,
    exit: ExitTransition,
    layer: Float,
): Modifier = with(shared) {
    Modifier.sharedBounds(
        sharedContentState = rememberSharedContentState("wallet-$id"),
        animatedVisibilityScope = visibility,
        enter = enter,
        exit = exit,
        boundsTransform = { _, _ -> Motion.grow },
        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        zIndexInOverlay = layer,
        clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(Radius.group)),
    )
}
