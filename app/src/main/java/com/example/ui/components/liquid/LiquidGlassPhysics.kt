package com.example.ui.components.liquid

import android.graphics.RuntimeShader
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastCoerceIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Non-consuming gesture observer used by [LiquidInteractiveHighlight] so even feather-light,
 * single-frame taps trigger an immediate press pulse without interfering with [clickable]
 * or parent scroll containers.
 */
internal suspend fun PointerInputScope.observePressAndDragGestures(
    onPressStart: (down: PointerInputChange) -> Unit = {},
    onPressEnd: () -> Unit = {},
    onPressCancel: () -> Unit = {},
    onMove: (change: PointerInputChange, dragAmount: Offset) -> Unit = { _, _ -> }
) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onPressStart(down)
        val pointerId = down.id
        var totalMove = Offset.Zero
        var cancelled = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == pointerId }
                if (change == null) {
                    cancelled = true
                    break
                }
                if (change.changedToUpIgnoreConsumed()) {
                    break
                }
                val rawDelta = change.positionChangeIgnoreConsumed()
                totalMove += rawDelta
                // Only cancel if a parent scroll container consumed movement beyond touch slop
                // or the finger slid outside the control bounds.
                val outOfBounds = change.position.x < -slop ||
                    change.position.y < -slop ||
                    change.position.x > size.width + slop ||
                    change.position.y > size.height + slop
                if (outOfBounds || (change.isConsumed && totalMove.getDistance() > slop)) {
                    cancelled = true
                    break
                }
                if (rawDelta != Offset.Zero) {
                    onMove(change, rawDelta)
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
    consumeEvents: Boolean = true,
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (consumeEvents) down.consume()
        onDragStart(down)
        val pointerId = down.id
        var cancelled = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (change.changedToUpIgnoreConsumed()) {
                    if (consumeEvents) change.consume()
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
    private val pressInAnimationSpec = spring(0.76f, 2200f, 0.001f)
    private val pressOutAnimationSpec = spring(0.70f, 480f, 0.001f)
    private val positionAnimationSpec = spring(0.7f, 600f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero
    private var pressDownUptimeMs = 0L
    private var activePressJob: Job? = null
    private var isCurrentlyDown = false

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
    float intensity = smoothstep(radius, radius * 0.35, dist);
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
                    Color.White.copy(alpha = 0.04f * progress),
                    blendMode = BlendMode.Plus
                )
                shader.apply {
                    val pos = position(size, positionAnimation.value)
                    setFloatUniform("size", size.width, size.height)
                    setColorUniform("color", Color.White.copy(alpha = 0.12f * progress).toArgb())
                    setFloatUniform("radius", (size.minDimension * 1.6f).coerceAtLeast(1f))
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
                    Color.White.copy(alpha = 0.22f * progress),
                    blendMode = BlendMode.Plus
                )
            }
        }
        drawContent()
    }

    val gestureModifier: Modifier = Modifier.pointerInput(animationScope, animationsEnabled) {
        observePressAndDragGestures(
            onPressStart = { down ->
                isCurrentlyDown = true
                activePressJob?.cancel()
                pressDownUptimeMs = SystemClock.uptimeMillis()
                startPosition = down.position
                activePressJob = animationScope.launch {
                    launch { positionAnimation.snapTo(startPosition) }
                    if (animationsEnabled) {
                        // Immediate first-frame response even on feather-light single-frame taps,
                        // followed by a snappy spring to full Liquid Glass peak.
                        if (pressProgressAnimation.value < 0.35f) {
                            pressProgressAnimation.snapTo(0.35f)
                        }
                        pressProgressAnimation.animateTo(1f, pressInAnimationSpec)
                    } else {
                        pressProgressAnimation.snapTo(1f)
                    }
                }
            },
            onPressEnd = {
                isCurrentlyDown = false
                val downTime = pressDownUptimeMs
                val minPulseMs = 135L
                activePressJob?.cancel()
                activePressJob = animationScope.launch {
                    if (animationsEnabled) {
                        // Guarantee that even a 10-45ms light tap completes full Liquid Glass
                        // press peak before smoothly springing back.
                        if (pressProgressAnimation.value < 0.96f) {
                            if (pressProgressAnimation.value < 0.35f) {
                                pressProgressAnimation.snapTo(0.35f)
                            }
                            pressProgressAnimation.animateTo(1f, pressInAnimationSpec)
                        }
                        val remainingMs = minPulseMs - (SystemClock.uptimeMillis() - downTime)
                        if (remainingMs > 0L) {
                            delay(remainingMs)
                        }
                        if (!isCurrentlyDown) {
                            launch { pressProgressAnimation.animateTo(0f, pressOutAnimationSpec) }
                            launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                        }
                    } else {
                        val elapsedMs = (SystemClock.uptimeMillis() - downTime).coerceAtLeast(0L)
                        pressProgressAnimation.snapTo(1f)
                        if (elapsedMs < 85L) {
                            delay(85L - elapsedMs)
                        }
                        if (!isCurrentlyDown) {
                            pressProgressAnimation.snapTo(0f)
                            positionAnimation.snapTo(startPosition)
                        }
                    }
                }
            },
            onPressCancel = {
                isCurrentlyDown = false
                activePressJob?.cancel()
                activePressJob = animationScope.launch {
                    if (animationsEnabled) {
                        launch { pressProgressAnimation.animateTo(0f, pressOutAnimationSpec) }
                        launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                    } else {
                        pressProgressAnimation.snapTo(0f)
                        positionAnimation.snapTo(startPosition)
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
    valueDampingRatio: Float = 1f,
    valueStiffness: Float = 1000f,
    scaleDampingRatio: Float = 0.6f,
    scaleStiffness: Float = 250f,
    boostedValueDampingRatio: Float = valueDampingRatio,
    boostedValueStiffness: Float = valueStiffness,
    boostedScaleDampingRatio: Float = scaleDampingRatio,
    boostedScaleStiffness: Float = scaleStiffness,
    boostedPressedScale: Float = pressedScale,
    pressProgressInStiffness: Float = 1000f,
    pressProgressReleaseStiffness: Float = 1000f,
    private val minSettlePulseMs: Long = 155L,
    private val settleReleaseThresholdFrac: Float = 0.025f,
    private val dragTrackStiffness: Float = 0f,
    private val maxOvershootFraction: Float = 0.06f,
    private val useFrameSpringLoop: Boolean = false,
    val onDragStarted: LiquidDampedDragAnimation.(position: Offset) -> Unit,
    val onDragStopped: LiquidDampedDragAnimation.() -> Unit,
    val onDrag: LiquidDampedDragAnimation.(size: IntSize, dragAmount: Offset) -> Unit,
) {
    private val valueDampingRatio: Float = valueDampingRatio
    private val valueStiffness: Float = valueStiffness
    private val boostedValueDampingRatio: Float = boostedValueDampingRatio
    private val boostedValueStiffness: Float = boostedValueStiffness
    private val boostedPressedScale: Float = boostedPressedScale
    private val valueAnimationSpec = spring(valueDampingRatio, valueStiffness, visibilityThreshold)
    private val velocityAnimationSpec = spring(0.5f, 300f, visibilityThreshold * 10f)
    private val pressInAnimationSpec = spring(0.76f, pressProgressInStiffness.coerceAtLeast(2200f), 0.001f)
    private val pressProgressInSpec = spring(1f, pressProgressInStiffness, 0.001f)
    private val pressProgressAnimationSpec = spring(1f, pressProgressReleaseStiffness, 0.001f)
    private val pressInScaleSpec = spring(scaleDampingRatio, (scaleStiffness * 1.6f).coerceAtLeast(350f), 0.001f)
    private val scaleXAnimationSpec = spring(scaleDampingRatio, scaleStiffness, 0.001f)
    private val scaleYAnimationSpec = spring((scaleDampingRatio + 0.08f).coerceAtMost(0.95f), scaleStiffness, 0.001f)
    private val boostedPressInScaleSpec = spring(boostedScaleDampingRatio, (boostedScaleStiffness * 1.6f).coerceAtLeast(350f), 0.001f)
    private val boostedScaleXAnimationSpec = spring(boostedScaleDampingRatio, boostedScaleStiffness, 0.001f)
    private val boostedScaleYAnimationSpec = spring((boostedScaleDampingRatio + 0.08f).coerceAtMost(0.95f), boostedScaleStiffness, 0.001f)
    var isBoostedJiggleActive by mutableStateOf(false)
        private set

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()
    private var latestTarget: Float = initialValue
    private var springVel: Float = 0f
    private var valueJob: Job? = null
    private var velocityJob: Job? = null
    private var pressJob: Job? = null
    private var pressDownUptimeMs = 0L
    private var isCurrentlyDown = false

    val value: Float get() = valueAnimation.value
    val progress: Float
        get() {
            val span = valueRange.endInclusive - valueRange.start
            return if (span == 0f) 0f else ((value - valueRange.start) / span).fastCoerceIn(0f, 1f)
        }
    val targetValue: Float get() = latestTarget
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    val modifier: Modifier = Modifier.pointerInput(this, animationScope, valueRange) {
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

    fun setBoostedJiggle(enabled: Boolean) {
        isBoostedJiggleActive = enabled
        if (enabled && isCurrentlyDown && animationsEnabled && boostedPressedScale != pressedScale) {
            animationScope.launch {
                if (isCurrentlyDown && isBoostedJiggleActive) {
                    launch { scaleXAnimation.animateTo(boostedPressedScale, boostedPressInScaleSpec) }
                    launch { scaleYAnimation.animateTo(boostedPressedScale, boostedPressInScaleSpec) }
                }
            }
        }
    }

    fun press() {
        isCurrentlyDown = true
        isBoostedJiggleActive = false
        pressDownUptimeMs = SystemClock.uptimeMillis()
        velocityTracker.resetTracking()
        pressJob?.cancel()
        pressJob = animationScope.launch {
            if (animationsEnabled) {
                launch { pressProgressAnimation.animateTo(1f, pressProgressInSpec) }
                launch { scaleXAnimation.animateTo(pressedScale, pressInScaleSpec) }
                launch { scaleYAnimation.animateTo(pressedScale, pressInScaleSpec) }
            } else {
                launch { pressProgressAnimation.snapTo(1f) }
                launch { scaleXAnimation.snapTo(initialScale) }
                launch { scaleYAnimation.snapTo(initialScale) }
            }
        }
    }

    fun release() {
        isCurrentlyDown = false
        val downTime = pressDownUptimeMs
        if (!useFrameSpringLoop) {
            pressJob?.cancel()
            pressJob = animationScope.launch {
                if (animationsEnabled) {
                    val remainingPulseMs = 135L - (SystemClock.uptimeMillis() - downTime)
                    if (remainingPulseMs > 0L) {
                        delay(remainingPulseMs)
                    }
                    awaitFrame()
                    if (value != targetValue) {
                        val threshold = (valueRange.endInclusive - valueRange.start) * 0.025f
                        withTimeoutOrNull(320L) {
                            snapshotFlow { isCurrentlyDown to valueAnimation.value }
                                .filter { (down, current) -> down || abs(current - valueAnimation.targetValue) < threshold.coerceAtLeast(0.001f) }
                                .first()
                        }
                    }
                    if (!isCurrentlyDown) {
                        launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                        launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
                        launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
                    }
                } else {
                    launch { pressProgressAnimation.snapTo(0f) }
                    launch { scaleXAnimation.snapTo(initialScale) }
                    launch { scaleYAnimation.snapTo(initialScale) }
                }
            }
            return
        }
        pressJob?.cancel()
        pressJob = animationScope.launch {
            if (animationsEnabled) {
                val remainingPulseMs = 105L - (SystemClock.uptimeMillis() - downTime)
                if (remainingPulseMs > 0L) {
                    delay(remainingPulseMs)
                }
                if (!isCurrentlyDown) {
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
                    launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
                }
            } else {
                launch { pressProgressAnimation.snapTo(0f) }
                launch { scaleXAnimation.snapTo(initialScale) }
                launch { scaleYAnimation.snapTo(initialScale) }
            }
        }
    }

    private fun ensureSpringLoopRunning() {
        if (!animationsEnabled) {
            valueJob?.cancel()
            springVel = 0f
            valueJob = animationScope.launch {
                valueAnimation.snapTo(latestTarget)
                velocityAnimation.snapTo(0f)
            }
            return
        }
        if (valueJob?.isActive == true) return
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
        valueJob = animationScope.launch {
            var lastNanos = withFrameNanos { it }
            while (true) {
                val nowNanos = withFrameNanos { it }
                val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
                lastNanos = nowNanos
                val boosted = isBoostedJiggleActive
                val useDirectDrag = isCurrentlyDown && dragTrackStiffness > 0f
                val k = when {
                    useDirectDrag -> dragTrackStiffness
                    boosted -> boostedValueStiffness
                    else -> valueStiffness
                }.coerceAtLeast(60f)
                val damping = when {
                    useDirectDrag -> 0.94f
                    boosted -> boostedValueDampingRatio
                    else -> valueDampingRatio
                }.coerceIn(0.30f, 1.5f)
                val c = 2f * damping * sqrt(k)
                val overshoot = if (boosted) 0.10f else maxOvershootFraction
                val target = latestTarget
                var pos = valueAnimation.value
                // Sub-step 4x for unconditional numerical stability with stiff drag-tracking springs
                val subDt = dt * 0.25f
                repeat(4) {
                    val force = k * (target - pos) - c * springVel
                    springVel += force * subDt
                    pos += springVel * subDt
                }
                val clampedPos = pos.coerceIn(valueRange.start - span * overshoot, valueRange.endInclusive + span * overshoot)
                if (clampedPos != pos) {
                    springVel = 0f
                }
                valueAnimation.snapTo(clampedPos)
                if (boosted) {
                    val rawNormVel = springVel / span
                    val smoothedVel = velocityAnimation.value + (rawNormVel - velocityAnimation.value) * (dt * 28f).coerceIn(0.25f, 1f)
                    velocityAnimation.snapTo(smoothedVel)
                } else {
                    velocityAnimation.snapTo(springVel / span)
                }
                // Exit cleanly once settled even if pointer is still held stationary; the next updateValue/settleAndRelease restarts the loop.
                if (abs(target - clampedPos) < visibilityThreshold && abs(springVel) < visibilityThreshold * 4f) {
                    springVel = 0f
                    valueAnimation.snapTo(target)
                    velocityAnimation.snapTo(0f)
                    break
                }
            }
        }
    }

    fun updateValue(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        latestTarget = target
        // Always route through the single-coroutine frame loop so 120Hz touch moves never starve Animatable.animateTo.
        ensureSpringLoopRunning()
    }

    fun snapValueWithoutPress(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        latestTarget = target
        isBoostedJiggleActive = false
        springVel = 0f
        valueJob?.cancel()
        pressJob?.cancel()
        animationScope.launch {
            valueAnimation.snapTo(target)
            velocityJob?.cancel()
            velocityAnimation.snapTo(0f)
            if (!isCurrentlyDown && pressProgressAnimation.value > 0f) {
                pressProgressAnimation.snapTo(0f)
                scaleXAnimation.snapTo(initialScale)
                scaleYAnimation.snapTo(initialScale)
            }
        }
    }

    fun slideToValueWithoutPress(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        latestTarget = target
        isBoostedJiggleActive = false
        if (!useFrameSpringLoop) {
            animationScope.launch {
                if (!isCurrentlyDown && pressProgressAnimation.value > 0f) {
                    pressProgressAnimation.snapTo(0f)
                    scaleXAnimation.snapTo(initialScale)
                    scaleYAnimation.snapTo(initialScale)
                }
                launch { valueAnimation.animateTo(target, valueAnimationSpec) }
                if (velocity != 0f) {
                    velocityJob?.cancel()
                    launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
                }
            }
            return
        }
        if (!isCurrentlyDown && pressProgressAnimation.value > 0f) {
            pressJob?.cancel()
            animationScope.launch {
                pressProgressAnimation.snapTo(0f)
                scaleXAnimation.snapTo(initialScale)
                scaleYAnimation.snapTo(initialScale)
            }
        }
        ensureSpringLoopRunning()
    }

    fun settleAndRelease(
        targetValue: Float,
        useBoostedJiggle: Boolean = isBoostedJiggleActive,
        skipMinPulse: Boolean = false
    ) {
        isCurrentlyDown = false
        isBoostedJiggleActive = useBoostedJiggle
        val downTime = pressDownUptimeMs
        val target = targetValue.coerceIn(valueRange)
        latestTarget = target
        if (!useFrameSpringLoop) {
            pressJob?.cancel()
            valueJob?.cancel()
            if (!animationsEnabled) {
                velocityJob?.cancel()
                valueJob = animationScope.launch {
                    valueAnimation.snapTo(target)
                    velocityAnimation.snapTo(0f)
                }
                pressJob = animationScope.launch {
                    pressProgressAnimation.snapTo(0f)
                    scaleXAnimation.snapTo(initialScale)
                    scaleYAnimation.snapTo(initialScale)
                }
                return
            }
            val settleValueJob = animationScope.launch {
                valueAnimation.animateTo(target, valueAnimationSpec) { updateVelocity() }
                velocityJob?.cancel()
                velocityJob = animationScope.launch {
                    velocityAnimation.animateTo(0f, velocityAnimationSpec)
                }
            }
            valueJob = settleValueJob
            pressJob = animationScope.launch {
                val scaleXInJob = if (!skipMinPulse) {
                    launch {
                        if (scaleXAnimation.value < pressedScale * 0.98f) {
                            scaleXAnimation.animateTo(pressedScale, pressInScaleSpec)
                        }
                    }
                } else null
                val scaleYInJob = if (!skipMinPulse) {
                    launch {
                        if (scaleYAnimation.value < pressedScale * 0.98f) {
                            scaleYAnimation.animateTo(pressedScale, pressInScaleSpec)
                        }
                    }
                } else null
                if (!skipMinPulse && pressProgressAnimation.value < 0.92f) {
                    pressProgressAnimation.animateTo(1f, pressInAnimationSpec)
                }
                if (!skipMinPulse) {
                    val remainingPulseMs = minSettlePulseMs - (SystemClock.uptimeMillis() - downTime)
                    if (remainingPulseMs > 0L) {
                        delay(remainingPulseMs)
                    }
                }
                val threshold = ((valueRange.endInclusive - valueRange.start) * settleReleaseThresholdFrac).coerceAtLeast(0.001f)
                if (!isCurrentlyDown && abs(valueAnimation.value - target) >= threshold) {
                    withTimeoutOrNull(320L) {
                        snapshotFlow { isCurrentlyDown to valueAnimation.value }
                            .filter { (down, current) -> down || abs(current - target) < threshold }
                            .first()
                    }
                }
                if (!isCurrentlyDown) {
                    scaleXInJob?.cancel()
                    scaleYInJob?.cancel()
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
                    launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
                }
                if (settleValueJob.isActive && !isCurrentlyDown) {
                    settleValueJob.join()
                }
            }
            return
        }
        ensureSpringLoopRunning()
        val activePressedScale = if (useBoostedJiggle) boostedPressedScale else pressedScale
        val activePressInScaleSpec = if (useBoostedJiggle) boostedPressInScaleSpec else pressInScaleSpec
        val activeScaleXSpec = if (useBoostedJiggle) boostedScaleXAnimationSpec else scaleXAnimationSpec
        val activeScaleYSpec = if (useBoostedJiggle) boostedScaleYAnimationSpec else scaleYAnimationSpec
        val thresholdFrac = if (useBoostedJiggle) 0.06f else settleReleaseThresholdFrac
        val maxTravelMs = if (useBoostedJiggle) 260L else 240L
        pressJob?.cancel()
        pressJob = animationScope.launch {
            if (animationsEnabled) {
                val scaleXInJob = if (!skipMinPulse) {
                    launch {
                        if (scaleXAnimation.value < activePressedScale * 0.98f) {
                            scaleXAnimation.animateTo(activePressedScale, activePressInScaleSpec)
                        }
                    }
                } else null
                val scaleYInJob = if (!skipMinPulse) {
                    launch {
                        if (scaleYAnimation.value < activePressedScale * 0.98f) {
                            scaleYAnimation.animateTo(activePressedScale, activePressInScaleSpec)
                        }
                    }
                } else null
                if (!skipMinPulse && pressProgressAnimation.value < 0.88f) {
                    pressProgressAnimation.animateTo(1f, pressInAnimationSpec)
                }
                if (!skipMinPulse) {
                    val remainingPulseMs = minSettlePulseMs - (SystemClock.uptimeMillis() - downTime)
                    if (remainingPulseMs > 0L) {
                        delay(remainingPulseMs)
                    }
                }
                // Wait briefly while traveling so the clear liquid glass droplet stays visible during motion
                val travelStart = SystemClock.uptimeMillis()
                val threshold = ((valueRange.endInclusive - valueRange.start) * thresholdFrac).coerceAtLeast(0.01f)
                while (!isCurrentlyDown && abs(valueAnimation.value - latestTarget) > threshold && (SystemClock.uptimeMillis() - travelStart) < maxTravelMs) {
                    withFrameNanos { }
                }
                if (!isCurrentlyDown) {
                    scaleXInJob?.cancel()
                    scaleYInJob?.cancel()
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    launch { scaleXAnimation.animateTo(initialScale, activeScaleXSpec) }
                    launch { scaleYAnimation.animateTo(initialScale, activeScaleYSpec) }
                }
            } else {
                launch { pressProgressAnimation.snapTo(0f) }
                launch { scaleXAnimation.snapTo(initialScale) }
                launch { scaleYAnimation.snapTo(initialScale) }
            }
        }
    }

    fun animateToValue(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        pressDownUptimeMs = SystemClock.uptimeMillis()
        velocityTracker.resetTracking()
        settleAndRelease(target, useBoostedJiggle = false)
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(
            SystemClock.uptimeMillis(),
            Offset(value, 0f)
        )
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
        val targetVelocity = velocityTracker.calculateVelocity().x / span
        if (abs(targetVelocity - velocityAnimation.targetValue) < 0.05f) return
        velocityJob?.cancel()
        velocityJob = animationScope.launch {
            velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec)
        }
    }
}
