package com.aayushiarts.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.aayushiarts.ui.theme.Brand
import com.aayushiarts.ui.theme.Crimson
import com.aayushiarts.ui.theme.Marigold
import com.aayushiarts.ui.theme.Surface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// All movement in the app. Android skips it when the customer has turned animations off.

/** Shrinks a little while pressed. Give the same [source] to the button. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** A filled shape that can be tapped and shrinks while pressed. */
@Composable
fun Modifier.tappable(shape: Shape, background: Color, role: Role? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return pressScale(source).clip(shape).background(background)
        .clickable(source, LocalIndication.current, role = role, onClick = onClick)
}

/** Fades in and moves up, one after the other by [index]. Not repeated when coming back to a screen. */
@Composable
fun Modifier.enter(index: Int): Modifier {
    var done by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (done) return@LaunchedEffect
        delay(index.coerceAtMost(7) * 55L)
        progress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        done = true
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1 - progress.value) * 28.dp.toPx()
    }
}

/** Grows from small to full size with a small bounce. */
@Composable
fun Modifier.popIn(): Modifier {
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(0.5f, 260f)) }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        alpha = ((scale.value - 0.4f) * 2.5f).coerceIn(0f, 1f)
    }
}

/** Shakes from side to side each time [on] becomes true. */
@Composable
fun Modifier.shake(on: Boolean): Modifier {
    val x = remember { Animatable(0f) }
    LaunchedEffect(on) {
        if (on) for (to in listOf(-10f, 10f, -7f, 7f, -3f, 0f)) x.animateTo(to, tween(55)) else x.snapTo(0f)
    }
    return graphicsLayer { translationX = x.value.dp.toPx() }
}

/** Text that rolls to its new value, for prices. */
@Composable
fun RollingText(text: String, style: TextStyle) = AnimatedContent(
    text,
    transitionSpec = {
        (slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(220))) togetherWith
            (slideOutVertically(tween(160)) { -it / 2 } + fadeOut(tween(120)))
    },
    label = "price",
) { Text(it, style = style, color = LocalContentColor.current, maxLines = 1) }

/** Orange circle with a tick that draws itself, and bits of paper flying out. */
@Composable
fun SuccessMark(modifier: Modifier = Modifier) {
    val circle = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { circle.animateTo(1f, spring(0.5f, 280f)) }
        delay(200)
        launch { burst.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        tick.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }
    val colors = listOf(Marigold, Crimson, Brand, Color(0xFF3454C5))
    Canvas(modifier.size(200.dp)) {
        val radius = 48.dp.toPx()
        if (burst.value > 0f) repeat(12) { i ->
            val angle = (i * 30 + 12) * PI / 180
            val far = radius * 0.8f + burst.value * radius * (if (i % 2 == 0) 1.2f else 0.85f)
            val at = center + Offset((cos(angle) * far).toFloat(), (sin(angle) * far).toFloat())
            val paper = Size(7.dp.toPx(), 11.dp.toPx())
            rotate(i * 47f + burst.value * 160f, at) {
                drawRoundRect(
                    colors[i % colors.size], at - Offset(paper.width / 2, paper.height / 2), paper,
                    CornerRadius(2.dp.toPx()), alpha = ((1f - burst.value) * 2.5f).coerceIn(0f, 1f),
                )
            }
        }
        drawCircle(Brand, radius * circle.value)
        val path = Path().apply {
            moveTo(center.x - radius * 0.40f, center.y + radius * 0.03f)
            lineTo(center.x - radius * 0.11f, center.y + radius * 0.32f)
            lineTo(center.x + radius * 0.42f, center.y - radius * 0.27f)
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val drawn = Path()
        if (tick.value > 0f && measure.getSegment(0f, measure.length * tick.value, drawn)) {
            drawPath(drawn, Surface, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
