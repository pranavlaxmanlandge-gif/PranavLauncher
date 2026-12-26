package com.pranav.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranav.launcher.service.DeviceSystemHelper
import com.pranav.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * 120Hz-optimized Niagara-style A–Z Alphabet Wave Scroller.
 * - Uses Spring.DampingRatioNoBouncy / StiffnessMediumLow physics
 * - Pure graphicsLayer GPU transforms (translationX, scaleX, scaleY, alpha) — zero relayouts while scrubbing
 * - Crisp TEXT_HANDLE_MOVE / CLOCK_TICK haptic feedback on every letter tick
 */
@Composable
fun AlphabetWaveScroller(
    letters: List<Char>,
    activeLetter: Char?,
    currentVisibleLetter: Char?,
    isLeftHanded: Boolean,
    hapticsEnabled: Boolean,
    onLetterSelected: (Char) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (letters.isEmpty()) return

    val palette = LocalLauncherPalette.current
    val view = LocalView.current
    val density = LocalDensity.current

    var heightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var touchY by remember { mutableFloatStateOf(Float.NaN) }
    var lastIndex by remember { mutableIntStateOf(-1) }

    val waveStrength by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "waveStrength"
    )

    val maxShiftPx = with(density) { 48.dp.toPx() }
    val sigmaPx = with(density) { 52.dp.toPx() }
    val bubbleSizePx = with(density) { 64.dp.toPx() }
    val bubbleOffsetX = with(density) { (if (isLeftHanded) 88.dp else (-88).dp).toPx().roundToInt() }
    val direction = if (isLeftHanded) 1f else -1f

    Box(
        modifier = modifier
            .width(40.dp)
            .fillMaxHeight()
            .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
            .pointerInput(letters, hapticsEnabled) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isDragging = true
                    onDragStateChanged(true)
                    touchY = down.position.y.coerceIn(0f, heightPx.toFloat())

                    fun notifyAt(y: Float) {
                        val step = heightPx.toFloat() / letters.size.coerceAtLeast(1)
                        val idx = (y / step).toInt().coerceIn(0, letters.lastIndex)
                        if (idx != lastIndex) {
                            lastIndex = idx
                            if (hapticsEnabled) {
                                DeviceSystemHelper.tickScrubber(view)
                            }
                            onLetterSelected(letters[idx])
                        }
                    }

                    notifyAt(touchY)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) break
                        touchY = change.position.y.coerceIn(0f, heightPx.toFloat())
                        notifyAt(touchY)
                        change.consume()
                    }

                    isDragging = false
                    lastIndex = -1
                    onDragStateChanged(false)
                }
            },
        contentAlignment = if (isLeftHanded) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            letters.forEachIndexed { index, letter ->
                val isSelected = if (isDragging) activeLetter == letter else currentVisibleLetter == letter
                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) palette.accent else palette.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .width(24.dp)
                        .graphicsLayer {
                            val tY = touchY
                            val itemCenterY = (index + 0.5f) * (heightPx.toFloat() / letters.size)
                            val wave = if (!tY.isNaN() && waveStrength > 0.001f) {
                                val dist = itemCenterY - tY
                                exp(-(dist * dist) / (2f * sigmaPx * sigmaPx)) * waveStrength
                            } else {
                                0f
                            }
                            translationX = direction * wave * maxShiftPx
                            val scale = 1f + wave * 0.7f
                            scaleX = scale
                            scaleY = scale
                            alpha = (if (isSelected) 1f else 0.65f + wave * 0.35f).coerceIn(0f, 1f)
                        }
                )
            }
        }

        val bubbleY = if (!touchY.isNaN()) {
            (touchY - bubbleSizePx / 2f).roundToInt()
                .coerceIn(0, (heightPx - bubbleSizePx).roundToInt().coerceAtLeast(0))
        } else {
            0
        }

        AnimatedVisibility(
            visible = isDragging && activeLetter != null,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                scaleIn(initialScale = 0.72f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) +
                scaleOut(targetScale = 0.72f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
            modifier = Modifier
                .align(if (isLeftHanded) Alignment.TopStart else Alignment.TopEnd)
                .offset { IntOffset(x = bubbleOffsetX, y = bubbleY) }
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeLetter?.toString().orEmpty(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp
                    ),
                    color = palette.accent
                )
            }
        }
    }
}
