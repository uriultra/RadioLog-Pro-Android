package com.example.ui.components.liquid

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastCoerceIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Non-consuming gesture observer used by [LiquidInteractiveHighlight] so press/drag
 * specular glows never interfere with clickables or parent vertical scroll containers.
 */
internal suspend fun PointerInputScope.observePressAndDragGestures(
    onPressStart: (down: PointerInputChange) -> Unit = {},
    onPressEnd: () -> Unit = {},
    onPressCancel: () -> Unit = {},
    onMove: (change: PointerInputChange, dragAmount: Offset) -> Unit = { _, _ -> }
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onPressStart(down)
        val pointerId = down.id
        var cancelled = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (change.changedToUpIgnoreConsumed()) {
                    break
                }
                if (change.isConsumed) {
                    cancelled = true
                    break
                }
                val delta = change.positionChange()
                if (delta != Offset.Zero) {
                    onMove(change, delta)
                }
            }
        } finally {
            if (cancelled) onPressCancel() else onPressEnd()
        }
    }
}

/**
 * Active drag gesture detector used by draggable Liquid Glass controls (switches, sliders,
 * bottom dock pill, segmented controls).
 */
internal suspend fun PointerInputScope.inspectDragGestures(
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onDragStart(down)
        val pointerId = down.id
        var cancelled = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (change.changedToUpIgnoreConsumed()) {
                    break
                }
                val delta = change.positionChange()
                if (delta != Offset.Zero) {
                    onDrag(change, delta)
                }
            }
        } catch (_: Throwable) {
            cancelled = true
        } finally {
            if (cancelled) onDragCancel() else onDragEnd()
        }
    }
}

/**
 * Interactive specular highlight + press progress adapted from Kyant0's AndroidLiquidGlass.
 * Uses AGSL RuntimeShader on Android 13+ for a smooth radial specular sheen under the finger.
 */
class LiquidInteractiveHighlight(
    val animationScope: CoroutineScope,
    val animationsEnabled: Boolean = true,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset }
) {
    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero
    val pressProgress: Float get() = pressProgressAnimation.value
    val offset: Offset get() = positionAnimation.value - startPosition

    private val shader =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && canUseHardwareBackdrop) {
            try {
                RuntimeShader(
                    """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""
                )
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }

    val modifier: Modifier = Modifier.drawWithContent {
        val progress = pressProgressAnimation.value
        if (progress > 0f && size.width > 0f && size.height > 0f) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
                drawRect(
                    Color.White.copy(alpha = 0.08f * progress),
                    blendMode = BlendMode.Plus
                )
                shader.apply {
                    val pos = position(size, positionAnimation.value)
                    setFloatUniform("size", size.width, size.height)
                    setColorUniform("color", Color.White.copy(alpha = 0.16f * progress).toArgb())
                    setFloatUniform("radius", (size.minDimension * 1.5f).coerceAtLeast(1f))
                    setFloatUniform(
                        "position",
                        pos.x.fastCoerceIn(0f, size.width),
                        pos.y.fastCoerceIn(0f, size.height)
                    )
                }
                drawRect(
                    ShaderBrush(shader),
                    blendMode = BlendMode.Plus
                )
            } else {
                drawRect(
                    Color.White.copy(alpha = 0.20f * progress),
                    blendMode = BlendMode.Plus
                )
            }
        }
        drawContent()
    }

    val gestureModifier: Modifier = Modifier.pointerInput(animationScope, animationsEnabled) {
        observePressAndDragGestures(
            onPressStart = { down ->
                startPosition = down.position
                animationScope.launch {
                    if (animationsEnabled) {
                        launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                    } else {
                        launch { pressProgressAnimation.snapTo(1f) }
                    }
                    launch { positionAnimation.snapTo(startPosition) }
                }
            },
            onPressEnd = {
                animationScope.launch {
                    if (animationsEnabled) {
                        launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                        launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                    } else {
                        launch { pressProgressAnimation.snapTo(0f) }
                        launch { positionAnimation.snapTo(startPosition) }
                    }
                }
            },
            onPressCancel = {
                animationScope.launch {
                    if (animationsEnabled) {
                        launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                        launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                    } else {
                        launch { pressProgressAnimation.snapTo(0f) }
                        launch { positionAnimation.snapTo(startPosition) }
                    }
                }
            },
            onMove = { change, _ ->
                animationScope.launch { positionAnimation.snapTo(change.position) }
            }
        )
    }
}

/**
 * Spring-damped drag physics adapted from Kyant0's AndroidLiquidGlass for switches, sliders,
 * floating docks, and segmented controls.
 */
class LiquidDampedDragAnimation(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    val valueRange: ClosedFloatingPointRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float,
    val animationsEnabled: Boolean = true,
    val onDragStarted: LiquidDampedDragAnimation.(position: Offset) -> Unit,
    val onDragStopped: LiquidDampedDragAnimation.() -> Unit,
    val onDrag: LiquidDampedDragAnimation.(size: IntSize, dragAmount: Offset) -> Unit,
) {
    private val valueAnimationSpec = spring(1f, 1000f, visibilityThreshold)
    private val velocityAnimationSpec = spring(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = spring(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = spring(0.7f, 250f, 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimation.value
    val progress: Float
        get() {
            val span = valueRange.endInclusive - valueRange.start
            return if (span == 0f) 0f else ((value - valueRange.start) / span).fastCoerceIn(0f, 1f)
        }
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    val modifier: Modifier = Modifier.pointerInput(animationScope, valueRange) {
        inspectDragGestures(
            onDragStart = { down ->
                onDragStarted(down.position)
                press()
            },
            onDragEnd = {
                onDragStopped()
                release()
            },
            onDragCancel = {
                onDragStopped()
                release()
            }
        ) { change, dragAmount ->
            change.consume()
            onDrag(size, dragAmount)
        }
    }

    fun press() {
        velocityTracker.resetTracking()
        animationScope.launch {
            if (animationsEnabled) {
                launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
                launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
            } else {
                launch { pressProgressAnimation.snapTo(1f) }
                launch { scaleXAnimation.snapTo(initialScale) }
                launch { scaleYAnimation.snapTo(initialScale) }
            }
        }
    }

    fun release() {
        animationScope.launch {
            if (animationsEnabled) {
                awaitFrame()
                if (value != targetValue) {
                    val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                    snapshotFlow { valueAnimation.value }
                        .filter { abs(it - valueAnimation.targetValue) < threshold.coerceAtLeast(0.001f) }
                        .first()
                }
                launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
                launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
            } else {
                launch { pressProgressAnimation.snapTo(0f) }
                launch { scaleXAnimation.snapTo(initialScale) }
                launch { scaleYAnimation.snapTo(initialScale) }
            }
        }
    }

    fun updateValue(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        animationScope.launch {
            if (animationsEnabled) {
                launch { valueAnimation.animateTo(target, valueAnimationSpec) { updateVelocity() } }
            } else {
                launch { valueAnimation.snapTo(target) }
            }
        }
    }

    fun animateToValue(newValue: Float) {
        animationScope.launch {
            mutatorMutex.mutate {
                val target = newValue.coerceIn(valueRange)
                if (animationsEnabled) {
                    press()
                    launch { valueAnimation.animateTo(target, valueAnimationSpec) }
                    if (velocity != 0f) {
                        launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
                    }
                    release()
                } else {
                    valueAnimation.snapTo(target)
                    velocityAnimation.snapTo(0f)
                }
            }
        }
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(
            System.currentTimeMillis(),
            Offset(value, 0f)
        )
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
        val targetVelocity = velocityTracker.calculateVelocity().x / span
        animationScope.launch { velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec) }
    }
}
