package com.example.ui.components

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Only the drawn content moves. Leave layout, touch targets, ripples and clicks to Compose. */
internal fun Modifier.tapMotion(enabled: Boolean = true): Modifier =
    if (enabled) then(TapElement) else this

private data object TapElement : ModifierNodeElement<TapNode>() {
    override fun create() = TapNode()
    override fun update(node: TapNode) = Unit
}

private class TapNode : Modifier.Node(), PointerInputModifierNode, DrawModifierNode {
    private var pulse: Job? = null
    private var factor by androidx.compose.runtime.mutableFloatStateOf(1f)

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Final ||
            pointerEvent.changes.none { it.changedToDownIgnoreConsumed() && it.isConsumed }) return
        if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return
        pulse?.cancel()
        pulse = coroutineScope.launch {
            val press = Animatable(factor)
            press.animateTo(0.96f, tween(65)) { factor = value }
            press.animateTo(1f, tween(115)) { factor = value }
        }
    }

    override fun ContentDrawScope.draw() {
        if (factor == 1f) drawContent() else scale(factor) { this@draw.drawContent() }
    }

    override fun onCancelPointerInput() = reset()
    override fun onDetach() = reset()

    private fun reset() {
        pulse?.cancel()
        pulse = null
        factor = 1f
    }
}
