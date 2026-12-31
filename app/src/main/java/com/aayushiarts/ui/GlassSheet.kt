package com.aayushiarts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aayushiarts.ui.theme.MutedOnGlass
import kotlin.math.roundToInt

/**
 * Glass sheet that floats above the bottom edge. Closes with a tap next to it, a swipe down, or the back button.
 * It is part of the page and not a separate window, because glass can only show what is drawn in its own window.
 */
@Composable
internal fun BoxScope.GlassSheet(
    open: Boolean,
    /** From 0, gone, to 1, fully open. */
    shown: State<Float>,
    backdrop: Backdrop,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visible by remember(shown) { derivedStateOf { shown.value > 0f } }
    BackHandler(open) { onClose() }
    if (!open && !visible) return

    var dragged by remember { mutableFloatStateOf(0f) }
    val scroll = rememberScrollState()
    val far = with(LocalDensity.current) { 80.dp.toPx() }
    Box(
        Modifier.fillMaxSize().pointerInput(onClose) { detectTapGestures { onClose() } }.semantics {
            contentDescription = "Close"
            onClick { onClose(); true }
        },
    )
    Column(
        Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = GlassShape.Margin)
            .layout { measurable, constraints ->
                val sheet = measurable.measure(constraints)
                layout(sheet.width, sheet.height) {
                    sheet.place(0, ((1 - shown.value) * sheet.height + dragged).roundToInt())
                }
            }
            .navigationBarsPadding().padding(start = GlassShape.Margin, end = GlassShape.Margin, bottom = GlassShape.Margin)
            .fillMaxWidth().glass(GlassShape.SheetCorner, backdrop)
            .semantics {
                paneTitle = "Details"
                dismiss { onClose(); true }
            }
            .draggable(
                rememberDraggableState { dragged = (dragged + it).coerceAtLeast(0f) }, Orientation.Vertical,
                onDragStopped = { speed ->
                    if (dragged > far || speed > 1500f) onClose() else animate(dragged, 0f) { value, _ -> dragged = value }
                },
            )
            .padding(horizontal = GlassShape.SheetInset).padding(bottom = GlassShape.SheetInset),
    ) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 12.dp)
                .size(36.dp, 4.dp).background(MutedOnGlass, CircleShape),
        )
        Column(
            // Only scrolls when it does not fit, so that a swipe down on it closes the sheet.
            Modifier.verticalScroll(scroll, enabled = scroll.maxValue > 0),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}
