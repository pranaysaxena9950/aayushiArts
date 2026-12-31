package com.aayushiarts.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aayushiarts.Click
import com.aayushiarts.R
import com.aayushiarts.data.Order
import com.aayushiarts.data.OrderStatus
import com.aayushiarts.ui.theme.Amber
import com.aayushiarts.ui.theme.AppType
import com.aayushiarts.ui.theme.Crimson
import com.aayushiarts.ui.theme.ErrorRed
import com.aayushiarts.ui.theme.Ink
import com.aayushiarts.ui.theme.Leaf
import com.aayushiarts.ui.theme.Line
import com.aayushiarts.ui.theme.Muted
import com.aayushiarts.ui.theme.NightBlue
import com.aayushiarts.ui.theme.Rose
import com.aayushiarts.ui.theme.Sky
import com.aayushiarts.ui.theme.Surface
import com.aayushiarts.ui.theme.TextDark
import com.aayushiarts.ui.theme.WhatsAppGreen
import kotlinx.coroutines.delay

/** The small coloured status in the list of orders. */
@Composable
fun StatusTag(order: Order) {
    val (background, color) = when (order.status) {
        OrderStatus.UNPAID -> Rose to Crimson
        OrderStatus.PLACED -> Amber to TextDark
        OrderStatus.CONFIRMED, OrderStatus.SHIPPED -> Sky to NightBlue
        OrderStatus.DELIVERED -> Leaf to WhatsAppGreen
        OrderStatus.CANCELLED -> Rose to Crimson
    }
    Text(
        order.status.label(order.courier),
        Modifier.background(background, RoundedCornerShape(8.dp)).padding(8.dp, 3.dp),
        style = AppType.caption, color = color,
    )
}

/** Order placed, Confirmed, Shipped, Delivered. Or what a cancelled order means for the money. */
@Composable
fun StatusCard(order: Order, mayBePaid: Boolean = false) = InfoCard {
    if (order.status == OrderStatus.CANCELLED) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppIcon(R.drawable.ic_alert, ErrorRed)
            Column(Modifier.weight(1f)) {
                Text("Order cancelled", style = AppType.heading)
                Text(
                    when (order.cancelledFrom) {
                        null -> "We cancelled it. If you have a question, open Help in your profile."
                        OrderStatus.UNPAID -> "It was not paid. If money left your account, you get all of it back."
                        OrderStatus.PLACED -> "We had not confirmed it yet, so anything you paid is refunded in full."
                        else -> "It was already confirmed, so there is no refund."
                    },
                    style = AppType.small, color = Muted,
                )
            }
        }
        return@InfoCard
    }
    if (order.status == OrderStatus.UNPAID) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppIcon(R.drawable.ic_alert, ErrorRed)
            Column(Modifier.weight(1f)) {
                Text(if (mayBePaid) "Checking your payment" else "Payment pending", style = AppType.heading)
                Text(
                    if (mayBePaid) "If money left your account, please don’t pay again. We look for your payment and update this order."
                    else "Your order is saved. It is placed when you pay.",
                    style = AppType.small, color = Muted,
                )
            }
        }
        return@InfoCard
    }
    val now = OrderStatus.STEPS.indexOf(order.status)
    // The line runs once from the reached step and stops half way to the next one, to show that work goes on.
    val goal = if (now == OrderStatus.STEPS.lastIndex) now.toFloat() else now + 0.5f
    var reached by rememberSaveable { mutableFloatStateOf(now.toFloat()) }
    val line = remember { Animatable(reached) }
    LaunchedEffect(goal) {
        if (line.value == goal) return@LaunchedEffect
        delay(450)
        line.animateTo(goal, tween(1100, easing = FastOutSlowInEasing))
        reached = goal
    }
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Order status: ${order.status.label(order.courier)}, step ${now + 1} of 4"
        },
    ) {
        OrderStatus.STEPS.forEachIndexed { i, step ->
            Column(
                Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepLine(i > 0, { (line.value - i + 0.5f) * 2 }, Modifier.weight(1f))
                    Box(
                        Modifier.size(26.dp).background(if (i <= now) Ink else Surface, CircleShape)
                            .border(2.dp, if (i <= now) Ink else Line, CircleShape),
                        Alignment.Center,
                    ) { if (i <= now) AppIcon(R.drawable.ic_check, Surface, 16.dp) }
                    StepLine(i < OrderStatus.STEPS.lastIndex, { (line.value - i) * 2 }, Modifier.weight(1f))
                }
                Text(
                    step.label(order.courier), Modifier.padding(horizontal = 2.dp), textAlign = TextAlign.Center,
                    style = if (i == now) AppType.smallStrong else AppType.small, color = if (i <= now) TextDark else Muted,
                )
            }
        }
    }
}

/** Half of the line between two steps. [filled] goes from 0 to 1. */
@Composable
private fun StepLine(visible: Boolean, filled: () -> Float, modifier: Modifier) = Box(
    modifier.height(3.dp).drawBehind {
        if (!visible) return@drawBehind
        drawRect(Line)
        drawRect(Ink, size = Size(size.width * filled().coerceIn(0f, 1f), size.height))
    },
)

/** Says what happens to the money before the customer decides. For the sheet of a [Page]. */
@Composable
fun CancelQuestion(order: Order, onKeep: () -> Unit, onCancel: () -> Unit) {
    // The status changes while the sheet closes. The text must not.
    val status = remember { order.status }
    Column(Modifier.padding(horizontal = 6.dp), Arrangement.spacedBy(8.dp)) {
        Text("Cancel this order?", Modifier.semantics { heading() }, style = AppType.title)
        Text(
            when (status) {
                OrderStatus.UNPAID -> "This order is not paid yet, so you can cancel it free."
                OrderStatus.PLACED ->
                    "We have not confirmed this order yet, so you can cancel it free. Anything you paid is refunded in full."
                else -> "This order is already confirmed. If you cancel it now, you will not get a refund."
            },
            style = AppType.body, color = TextDark,
        )
    }
    BigButton(
        if (status in setOf(OrderStatus.UNPAID, OrderStatus.PLACED)) "Cancel order" else "Cancel without refund",
        Click.CONFIRM_CANCEL_ORDER, onCancel, kind = ButtonKind.DANGER, corner = GlassShape.SheetButtonCorner,
    )
    BigButton("Keep order", Click.KEEP_ORDER, onKeep, kind = ButtonKind.SECONDARY, corner = GlassShape.SheetButtonCorner)
}
