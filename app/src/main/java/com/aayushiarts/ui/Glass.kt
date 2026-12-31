package com.aayushiarts.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderNode
import android.os.Build
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aayushiarts.ui.theme.GlassTint
import com.aayushiarts.ui.theme.Paper
import com.aayushiarts.ui.theme.TextDark
import kotlin.math.ceil
import kotlin.math.roundToInt

// Glass for the floating layer only: bars, search and sheets. Page content stays solid.
// Text on glass is TextDark or MutedOnGlass. The other text colours are not dark enough there (see GlassContrastTest).

/** Corners of the glass and the space inside it. Inner corner = outer corner - inset, so both share one centre. */
object GlassShape {
    /** Bars around buttons with a 16 dp corner. */
    val BarInset = 10.dp
    val BarCorner = 16.dp + BarInset

    val TabInset = 6.dp
    val NavCorner = 28.dp
    val TabCorner = NavCorner - TabInset

    /** Sheets around cards with a 20 dp corner. */
    val SheetInset = 14.dp
    val SheetCorner = 20.dp + SheetInset
    val SheetButtonCorner = SheetCorner - SheetInset

    /** Space between the glass and the edge of the screen. */
    val Margin = 12.dp
}

/**
 * Blurs by making the picture smaller step by step, and then bigger again. Every step may draw the one before it only
 * once: Android walks through the whole page for each copy, and copies of copies multiply until the app hangs.
 */
private val SCALES = listOf(1 / 4f, 1 / 8f, 1 / 16f, 1 / 8f)
/** How wide the bent edge is, and how far it moves the picture behind it. */
private val BEZEL = 14.dp
private val BEND = 12.dp
/** Each ring draws the picture once more, so keep this low. */
private const val RINGS = 3

/** What lies behind the glass. Fill it with [glassSource], show it with [glass]. */
class Backdrop {
    internal val picture: BackdropPicture? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) BackdropPicture() else null
    internal var coordinates: LayoutCoordinates? = null
}

@RequiresApi(Build.VERSION_CODES.Q)
internal class BackdropPicture {
    val node = RenderNode("backdrop")
}

/** The backdrop of the page around it. */
val LocalBackdrop = compositionLocalOf { Backdrop() }

/** Everything drawn inside this shows through the glass that uses [backdrop]. */
fun Modifier.glassSource(backdrop: Backdrop): Modifier = onGloballyPositioned { backdrop.coordinates = it }.drawWithContent {
    val target = drawContext.canvas.nativeCanvas
    val picture = backdrop.picture
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || picture == null || !target.isHardwareAccelerated) {
        drawContent()
        return@drawWithContent
    }
    val content = this
    picture.node.setPosition(0, 0, size.width.roundToInt(), size.height.roundToInt())
    val recording = picture.node.beginRecording()
    try {
        draw(this, layoutDirection, Canvas(recording), size) { content.drawContent() }
    } finally {
        picture.node.endRecording()
    }
    target.drawRenderNode(picture.node)
}

/**
 * A pane of glass: lightly blurs what is behind it, bends it at the edge, and catches light on the rim.
 * Android 9 has no way to do this quickly, so there the pane is almost solid.
 */
@Composable
fun Modifier.glass(corner: Dp, backdrop: Backdrop = LocalBackdrop.current): Modifier {
    val density = LocalDensity.current.density
    val view = LocalView.current
    val focus = LocalFocusManager.current
    val pane = remember(backdrop, density) {
        val picture = backdrop.picture
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && picture != null) Pane(backdrop, picture.node, density) else null
    }
    DisposableEffect(pane, view) {
        // Scrolling moves the content without redrawing the glass, so the picture is renewed in every drawn frame.
        val listener = ViewTreeObserver.OnPreDrawListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) pane?.record()
            true
        }
        if (pane != null) view.viewTreeObserver.addOnPreDrawListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnPreDrawListener(listener)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) pane?.release()
        }
    }
    return onGloballyPositioned {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pane != null) {
            pane.coordinates = it
            pane.record()
        }
    }
        // Taps between the buttons must not reach the content below the glass.
        .pointerInput(focus) { detectTapGestures { focus.clearFocus() } }
        .drawWithCache {
            val radius = corner.toPx().coerceAtMost(size.minDimension / 2)
            val rings = List(RINGS) { Ring(it, size, radius, BEZEL.toPx(), BEND.toPx()) }
            val hairline = 1.dp.toPx()
            val rim = 1.5.dp.toPx()
            // Light from the top left, with a weaker reflection at the bottom right.
            val light = Brush.linearGradient(
                0f to Color.White, 0.3f to Color.White.copy(alpha = 0.25f),
                0.7f to Color.White.copy(alpha = 0.15f), 1f to Color.White.copy(alpha = 0.85f),
                start = Offset.Zero, end = Offset(size.width, size.height),
            )
            val sheen = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), endY = size.height * 0.5f,
            )
            onDrawBehind {
                val canvas = drawContext.canvas.nativeCanvas
                val clear = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pane != null && canvas.isHardwareAccelerated
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && clear) rings.forEach { pane?.draw(canvas, it) }
                drawRoundRect(if (clear) GlassTint else GlassTint.copy(alpha = 0.95f), cornerRadius = CornerRadius(radius))
                drawRoundRect(sheen, cornerRadius = CornerRadius(radius))
                fun line(inset: Float, width: Float, brush: Brush) {
                    val middle = inset + width / 2
                    drawRoundRect(
                        brush, Offset(middle, middle), Size(size.width - 2 * middle, size.height - 2 * middle),
                        CornerRadius((radius - middle).coerceAtLeast(0f)), style = Stroke(width),
                    )
                }
                line(0f, hairline, Brush.linearGradient(List(2) { TextDark.copy(alpha = 0.12f) }))
                line(hairline, rim, light)
            }
        }
}

/** One step of the bent edge. Ring 0 is the rim, the last one is the flat middle. Each is drawn over the one before. */
private class Ring(index: Int, size: Size, radius: Float, bezel: Float, bend: Float) {
    private val along = index / (RINGS - 1f)
    val path = android.graphics.Path().apply {
        val inset = (bezel * along).coerceAtMost(size.minDimension / 2 - 1).coerceAtLeast(0f)
        val corner = (radius - inset).coerceAtLeast(0f)
        addRoundRect(
            inset, inset, size.width - inset, size.height - inset, corner, corner, android.graphics.Path.Direction.CW,
        )
    }
    val middle = Offset(size.width / 2, size.height / 2)
    private val moved = bend * (1 - along) * (1 - along)
    val scaleX = stretch(middle.x)
    val scaleY = stretch(middle.y)

    /** The edge shows what is [moved] further inside. */
    private fun stretch(half: Float) = if (half <= 0f) 1f else half / (half - moved.coerceAtMost(half * 0.5f))
}

/** Small pictures on the graphics chip, one for each of the [SCALES]. */
@RequiresApi(Build.VERSION_CODES.Q)
private class Pane(private val backdrop: Backdrop, private val source: RenderNode, density: Float) {
    var coordinates: LayoutCoordinates? = null
    private val margin = 16 * density
    private val steps = SCALES.mapIndexed { i, _ ->
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        // A little more colour, because the white tint takes some away.
        if (i == 0) paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.6f) })
        RenderNode("glass $i").apply { setUseCompositingLayer(true, paint) }
    }

    fun record() {
        val from = backdrop.coordinates?.takeIf { it.isAttached } ?: return
        val here = coordinates?.takeIf { it.isAttached } ?: return
        val at = from.localPositionOf(here, Offset.Zero)
        SCALES.forEachIndexed { i, scale ->
            val node = steps[i]
            node.setPosition(
                0, 0, ceil((here.size.width + 2 * margin) * scale).toInt(), ceil((here.size.height + 2 * margin) * scale).toInt(),
            )
            val canvas = node.beginRecording()
            if (i == 0) {
                canvas.drawColor(Paper.toArgb())
                canvas.scale(scale, scale)
                canvas.translate(margin - at.x, margin - at.y)
                canvas.drawRenderNode(source)
            } else {
                val change = scale / SCALES[i - 1]
                canvas.scale(change, change)
                canvas.drawRenderNode(steps[i - 1])
            }
            node.endRecording()
        }
    }

    fun draw(canvas: android.graphics.Canvas, ring: Ring) {
        canvas.save()
        canvas.clipPath(ring.path)
        canvas.scale(ring.scaleX, ring.scaleY, ring.middle.x, ring.middle.y)
        canvas.translate(-margin, -margin)
        canvas.scale(1 / SCALES.last(), 1 / SCALES.last())
        canvas.drawRenderNode(steps.last())
        canvas.restore()
    }

    fun release() = steps.forEach { it.discardDisplayList() }
}
