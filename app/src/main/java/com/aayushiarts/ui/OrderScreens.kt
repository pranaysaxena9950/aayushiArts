package com.aayushiarts.ui

import com.aayushiarts.ui.theme.ErrorRed
import com.aayushiarts.ui.theme.Rose
import com.aayushiarts.PaymentResult
import com.aayushiarts.data.PayMethod
import com.aayushiarts.data.OrderStatus
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aayushiarts.Click
import com.aayushiarts.Events
import com.aayushiarts.R
import com.aayushiarts.Upload
import com.aayushiarts.data.Address
import com.aayushiarts.data.DesignFile
import com.aayushiarts.data.Draft
import com.aayushiarts.data.Order
import com.aayushiarts.data.Pricing
import com.aayushiarts.data.grouped
import com.aayushiarts.data.rupees
import com.aayushiarts.data.showPhone
import com.aayushiarts.ui.theme.Amber
import com.aayushiarts.ui.theme.AppType
import com.aayushiarts.ui.theme.Ink
import com.aayushiarts.ui.theme.Leaf
import com.aayushiarts.ui.theme.Line
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Muted
import com.aayushiarts.ui.theme.Surface
import com.aayushiarts.ui.theme.TextDark
import com.aayushiarts.ui.theme.SuccessGreen
import com.aayushiarts.with

private typealias EditDraft = (Draft.() -> Draft) -> Unit

@Composable
fun OptionsScreen(
    draft: Draft,
    loggedIn: Boolean,
    uploads: List<Upload>,
    onEdit: EditDraft,
    onBack: () -> Unit,
    onLogIn: () -> Unit,
    onContinue: () -> Unit,
    onAddDesigns: (List<Uri>) -> Unit,
    onCancelUpload: (Long) -> Unit,
    onRemoveDesign: (DesignFile) -> Unit,
) {
    var showPrice by rememberSaveable { mutableStateOf(false) }
    // The file must be with us before the customer can go on.
    val designReady = draft.needsDesign || (draft.designFiles.isNotEmpty() && uploads.none { it.error == null })
    val product = draft.product
    val look = lookOf(product.id)
    val quote = if (loggedIn) draft.quote() else null
    Page(product.name, onBack, step = 1, gap = 24.dp, bottom = {
        BottomBar {
            if (!loggedIn) {
                BigButton("Log in to see price", Click.LOG_IN_TO_SEE_PRICE, onLogIn)
            } else {
                TotalButton(quote) { showPrice = true }
                BigButton("Continue", Click.CONTINUE, onContinue, Modifier.weight(1f), enabled = quote != null && designReady)
            }
        }
    }, sheetOpen = showPrice && quote != null, onSheetClose = { showPrice = false }, sheet = {
        if (quote != null) PriceDetails(draft, quote)
    }) {
        Row(
            Modifier.fillMaxWidth().background(look.tint, RoundedCornerShape(20.dp)).padding(16.dp, 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Art(look.art, 116.dp)
            Text(product.description, Modifier.weight(1f), style = AppType.body)
        }
        when (val pricing = product.pricing) {
            is Pricing.PerPiece -> Section("Quantity") {
                // Only a tap opens the keyboard, not coming back to this screen.
                var justOpened by remember { mutableStateOf(false) }
                Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
                    pricing.slabs.forEachIndexed { i, slab ->
                        QuantityTile(
                            grouped(slab.minQty.toLong()),
                            if (loggedIn) "${rupees(draft.rate(slab))} each" else "pieces",
                            on = !draft.otherQty && draft.tile == i,
                            onClick = { onEdit { copy(tile = i, otherQty = false) } },
                            Modifier.weight(1f),
                        )
                    }
                    QuantityTile("Other", "type it", draft.otherQty, {
                        justOpened = true
                        onEdit { copy(otherQty = true) }
                    }, Modifier.weight(1f))
                }
                if (loggedIn && product.gstPercent > 0) {
                    Text("Rates include your options below. GST is added in the total.", style = AppType.small, color = Muted)
                }
                AnimatedVisibility(draft.otherQty) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { if (justOpened) focus.requestFocus() }
                    Field(
                        "How many pieces?", draft.customQty, { onEdit { copy(customQty = it) } },
                        hint = "${grouped(pricing.slabs.first().minQty.toLong())} or more",
                        error = if (draft.otherQty && draft.customQty.isNotEmpty()) draft.qtyError else null,
                        keyboard = KeyboardType.Number, maxLength = 6, last = true, focus = focus,
                    )
                }
            }
            is Pricing.PerSqFt -> {
                Section("Size in feet") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Field(
                            "Width", draft.width, { onEdit { copy(width = it) } }, Modifier.weight(1f),
                            keyboard = KeyboardType.Decimal, maxLength = 6,
                        )
                        Field(
                            "Height", draft.height, { onEdit { copy(height = it) } }, Modifier.weight(1f),
                            keyboard = KeyboardType.Decimal, maxLength = 6,
                        )
                    }
                    val sizeError = draft.sizeError
                    if (sizeError != null) ErrorText(sizeError)
                    else Text(areaText(draft), style = AppType.small, color = Muted)
                }
                Section("Quantity") {
                    Field(
                        "Number of banners", draft.customQty, { onEdit { copy(customQty = it) } },
                        error = draft.qtyError, keyboard = KeyboardType.Number, maxLength = 4, last = true,
                    )
                }
            }
        }
        for ((i, group) in draft.groups) key(group.name) {
            Section(group.name) {
                Chips(group.choices.map { it.label }, draft.picks[i], Click.OPTION, group.name) { choice ->
                    onEdit { copy(picks = picks.toMutableList().also { it[i] = choice }) }
                }
                group.choices[draft.picks[i]].note?.let { Note(it, R.drawable.ic_store) }
            }
        }
        Section("Design") {
            OptionRow("I have a design", Click.DESIGN, "Upload it here", R.drawable.ic_file, !draft.needsDesign) {
                onEdit { copy(needsDesign = false) }
            }
            if (!draft.needsDesign) {
                if (loggedIn) DesignUpload(draft.designFiles, uploads, onAddDesigns, onCancelUpload, onRemoveDesign)
                else Note("Log in to upload your design.", R.drawable.ic_upload)
                // Says why Continue is grey.
                if (loggedIn && draft.designFiles.isEmpty()) Text("Upload your design to continue.", style = AppType.smallStrong)
            }
            OptionRow(
                "Design it for me", Click.DESIGN,
                if (loggedIn) "Adds ${rupees(product.designFeePaise)}" else "Design fee applies",
                R.drawable.ic_pen, draft.needsDesign,
            ) { onEdit { copy(needsDesign = true) } }
        }
        Section("Delivery") {
            val courier = if (loggedIn) draft.quote(courier = true)?.delivery else null
            OptionRow(
                "Courier, all India", Click.DELIVERY,
                if (courier != null) "${rupees(courier)} for this order" else "Charge depends on weight",
                R.drawable.ic_truck, draft.courier,
            ) { onEdit { copy(courier = true) } }
            OptionRow("Pick up from shop", Click.DELIVERY, "No courier charge", R.drawable.ic_store, !draft.courier) {
                onEdit { copy(courier = false) }
            }
        }
    }
}

private fun areaText(draft: Draft): String {
    fun short(value: Double) = "%.2f".format(java.util.Locale.ROOT, value).trimEnd('0').trimEnd('.')
    val each = "${short(draft.areaSqFt)} sq ft each"
    return if (draft.pieces > 1) "$each, ${short(draft.areaSqFt * draft.pieces)} sq ft in total" else each
}

@Composable
fun DetailsScreen(
    draft: Draft,
    addresses: List<Address>,
    onEdit: EditDraft,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) = Page("Your details", onBack, step = 2, gap = 22.dp, bottom = {
    BottomBar { BigButton("Review order", Click.REVIEW_ORDER, onContinue, enabled = draft.detailsValid) }
}) {
    Section("Contact") {
        Field("Full name", draft.name, { onEdit { copy(name = it) } }, hint = "Your name")
        PhoneField(draft.phone, { onEdit { copy(phone = it) } })
        EmailField(draft.email) { onEdit { copy(email = it) } }
    }
    if (draft.courier) {
        Section("Delivery address") {
            if (addresses.isNotEmpty()) {
                val current = addresses.indexOfFirst {
                    it.line == draft.line && it.city == draft.city && it.pin == draft.pin && it.state == draft.state
                }
                Chips(addresses.map { it.label }, current, Click.SAVED_ADDRESS, "Address") { onEdit { with(addresses[it]) } }
            }
            AddressFields(
                Address("", draft.line, draft.city, draft.pin, draft.state)
            ) { onEdit { with(it) } }
        }
    } else {
        Note("You will pick this order up from our shop, so we don’t need an address.", R.drawable.ic_store)
    }
    Section("Notes (optional)") {
        Field(
            "Anything we should know?", draft.notes, { onEdit { copy(notes = it) } },
            hint = "Text to print, colours, date needed", maxLength = 500, multiLine = true,
        )
    }
}

@Composable
fun AddressFields(address: Address, onChange: (Address) -> Unit) {
    Field(
        "House no., street, area", address.line, { onChange(address.copy(line = it)) },
        hint = "Where should we deliver?", maxLength = 200,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Field("City", address.city, { onChange(address.copy(city = it)) }, Modifier.weight(1f), hint = "City", maxLength = 60)
        PinField(address.pin, { onChange(address.copy(pin = it)) }, Modifier.weight(1f))
    }
    Field("State", address.state, { onChange(address.copy(state = it)) }, hint = "State", maxLength = 60, last = true)
}

@Composable
fun ReviewScreen(
    draft: Draft,
    placing: Boolean,
    onEdit: EditDraft,
    onBack: () -> Unit,
    onOptions: () -> Unit,
    onDetails: () -> Unit,
    onPlace: () -> Unit,
) {
    // Only used to show the summary. The real order gets its number when it is placed.
    val order = draft.toOrder("", 0) ?: return
    Page("Review order", onBack, step = 3, gap = 14.dp, bottom = {
        BottomBar {
            BigButton("Pay ${rupees(order.payNow)}", Click.PLACE_ORDER, onPlace, busy = placing)
        }
    }) {
        ProductRow(lookOf(order.productId), order.title, order.sizeText, "Change options", Click.CHANGE_OPTIONS, order.productId, onClick = onOptions)
        Specs(order)
        DeliverTo(order, onDetails)
        if (order.notes.isNotEmpty()) NotesCard(order.notes)
        PriceCard(order.quote)
        PaymentChoice(order.quote.total, order.courier, draft.payMethod) { onEdit { copy(payMethod = it) } }
        Note(
            "After you pay, we email you the design. We start printing only after you approve it.",
            R.drawable.ic_orders,
        )
        Note(CANCEL_RULE, R.drawable.ic_note)
    }
}

private const val CANCEL_RULE =
    "You can cancel free until we confirm the order, with a full refund. After that you can still cancel, but there is no refund."

@Composable
private fun Specs(order: Order) = InfoCard(6.dp) {
    order.specs.forEach { (name, value) -> ValueRow(name, value) }
    ValueRow("Design", order.designText)
}

@Composable
private fun NotesCard(notes: String) = InfoCard(2.dp) {
    Text("Notes", style = AppType.bodyStrong)
    Text(notes, style = AppType.small, color = Muted)
}

@Composable
private fun DeliverTo(order: Order, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, Line, shape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = "Change your details") { Events.click(Click.CHANGE_DETAILS); onClick() } else Modifier)
            .padding(18.dp, 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppIcon(if (order.courier) R.drawable.ic_pin else R.drawable.ic_store)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text("${order.name}, ${showPhone(order.phone)}", style = AppType.bodyStrong)
            if (order.email.isNotEmpty()) Text(order.email, style = AppType.small, color = Muted)
            Text(if (order.courier) order.address else "Pick up from shop", style = AppType.small, color = Muted)
        }
        if (onClick != null) AppIcon(R.drawable.ic_next, Muted, 20.dp)
    }
}

@Composable
fun ReadyScreen(
    orderId: String,
    /** Null for a moment, until the saved order comes back from the server. */
    order: Order?,
    onOrders: () -> Unit,
    onHome: () -> Unit,
) = Page(gap = 20.dp, bottom = {
    Actions {
        BigButton("See my orders", Click.MY_ORDERS, onOrders)
        TextLink("Back to home", Click.BACK_TO_HOME, onHome, color = TextDark)
    }
}) {
    StatusIcon(R.drawable.ic_check, Leaf, SuccessGreen)
    BigMessage("Thank you!", "Your order is placed. Your order number is $orderId.")
    if (order != null) PlacedOrder(order)
    InfoCard(16.dp) {
        Text("What happens next", style = AppType.heading)
        NextStep(1, "We check your order", "We look at your options, quantity and design.")
        NextStep(2, "You approve the design", "We email the design${if (order != null) " to ${order.email}" else ""}. We print only after you approve it.")
        NextStep(3, "Follow it in My orders", "The status changes there when we confirm and ship it.")
    }
}

/** After a payment that failed, was not finished, or has no known result. */
@Composable
fun PaymentResultScreen(
    result: PaymentResult,
    order: Order,
    /** Blank when it is not known. */
    paymentId: String,
    paying: Boolean,
    onBack: () -> Unit,
    onPay: (PayMethod) -> Unit,
    onOrder: () -> Unit,
    onHome: () -> Unit,
) {
    var method by rememberSaveable { mutableStateOf(order.payMethod ?: PayMethod.FULL) }
    Page(if (result.failed) "Payment failed" else "Payment pending", onBack, gap = 18.dp, bottom = {
        Actions {
            if (result.mayBePaid) BigButton("See my order", Click.SEE_ORDER, onOrder)
            else {
                val amount = rupees(method.payNow(order.quote.total))
                BigButton(if (result.failed) "Try again, pay $amount" else "Pay $amount", Click.PAY_NOW, { onPay(method) }, busy = paying)
                TextLink("Pay later", Click.PAY_LATER, onOrder, color = TextDark)
            }
            if (result.mayBePaid) TextLink("Back to home", Click.BACK_TO_HOME, onHome, color = TextDark)
        }
    }) {
        if (result.failed) StatusIcon(R.drawable.ic_close, Rose, ErrorRed) else StatusIcon(R.drawable.ic_clock, Amber, TextDark)
        when (result) {
            PaymentResult.FAILED -> BigMessage("Your payment failed", "Your order is not placed yet. We saved it, so you can try again.")
            PaymentResult.NO_INTERNET -> BigMessage("No internet", "The payment did not start. We saved your order. Check your connection and try again.")
            PaymentResult.NOT_SET_UP -> BigMessage("Payment did not open", "Online payment does not work right now. We saved your order, so you can pay later.")
            PaymentResult.NOT_PAID -> BigMessage("You have not paid yet", "Your order is saved. It is placed when you pay.")
            PaymentResult.STOPPED -> BigMessage("Your payment is not finished", "You closed the payment page before the end. Your order is saved, and it is placed when you pay.")
            PaymentResult.CHECKING -> BigMessage("We are checking your payment", "We did not hear if your payment worked. If money left your account, please don’t pay again.")
            PaymentResult.SAVING -> BigMessage("Your payment is received", "Your order is not confirmed yet. Keep your internet on, and don’t pay again.")
        }
        InfoCard(8.dp) {
            ValueRow("Order", order.id)
            ValueRow(order.title, order.sizeText)
            ValueRow("Total with GST", rupees(order.quote.total))
            if (result.mayBePaid) ValueRow("Payment", rupees(order.payNow))
            if (paymentId.isNotEmpty()) ValueRow("Payment number", paymentId)
        }
        when (result) {
            PaymentResult.FAILED -> Note("If money left your account, you get it back.", R.drawable.ic_rupee)
            PaymentResult.STOPPED -> Note("If money already left your account, please don’t pay again. Ask us for help in your profile.", R.drawable.ic_rupee)
            PaymentResult.CHECKING -> Note(
                "We look for your payment and update this order. If no money left your account, you can pay from the order page.",
                R.drawable.ic_orders,
            )
            PaymentResult.SAVING -> Note("Write down the payment number. With it we can always find your payment.", R.drawable.ic_note)
            else -> Unit
        }
        if (!result.mayBePaid) PaymentChoice(order.quote.total, order.courier, method) { method = it }
    }
}

/** What the customer just ordered. */
@Composable
private fun PlacedOrder(order: Order) = InfoCard {
    val look = lookOf(order.productId)
    Text("Your order", style = AppType.heading)
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(100.dp, 80.dp).background(look.tint, RoundedCornerShape(14.dp)), Alignment.Center) {
            Art(look.art, 80.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(order.title, style = AppType.bodyStrong)
            Text(order.sizeText, style = AppType.small, color = Muted)
        }
    }
    order.specs.forEach { (name, value) -> ValueRow(name, value) }
    ValueRow("Design", order.designText)
    ValueRow("Delivery", if (order.courier) "By courier" else "Pick up from shop")
    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
    ValueRow("Total with GST", rupees(order.quote.total), strong = true)
    PaidRows(order)
}

@Composable
private fun NextStep(number: Int, title: String, details: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(30.dp).background(Mist, CircleShape), Alignment.Center) {
            Text("$number", style = AppType.smallStrong, color = Ink)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.bodyStrong)
            Text(details, style = AppType.small, color = Muted)
        }
    }
}

@Composable
fun OrderDetailsScreen(
    order: Order,
    /** Money may have been taken, although the order says unpaid. */
    mayBePaid: Boolean,
    cancelling: Boolean,
    paying: Boolean,
    onBack: () -> Unit,
    onPay: (PayMethod) -> Unit,
    onAgain: () -> Unit,
    onCancel: () -> Unit,
) {
    val look = lookOf(order.productId)
    var askCancel by rememberSaveable { mutableStateOf(false) }
    val unpaid = order.status == OrderStatus.UNPAID
    var method by rememberSaveable { mutableStateOf(order.payMethod ?: PayMethod.FULL) }
    Page("Order ${order.id}", onBack, gap = 14.dp, bottom = {
        Actions {
            val amount = rupees(method.payNow(order.quote.total))
            if (unpaid) BigButton(
                if (mayBePaid) "Not charged? Pay $amount" else "Pay $amount", Click.PAY_NOW, { onPay(method) },
                kind = if (mayBePaid) ButtonKind.SECONDARY else ButtonKind.PRIMARY, busy = paying,
            )
            else BigButton("Order again", Click.ORDER_AGAIN, onAgain, kind = ButtonKind.SECONDARY)
        }
    }, sheetOpen = askCancel && order.canCancel, onSheetClose = { askCancel = false }, sheet = {
        CancelQuestion(order, onKeep = { askCancel = false }) {
            askCancel = false
            onCancel()
        }
    }) {
        Row(
            Modifier.fillMaxWidth().background(look.tint, RoundedCornerShape(20.dp)).padding(16.dp, 14.dp)
                .heightIn(min = 88.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Art(look.art, 116.dp)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(order.title, style = AppType.heading)
                Text(order.sizeText, style = AppType.body, color = Muted)
            }
        }
        StatusCard(order, mayBePaid)
        if (unpaid) PaymentChoice(order.quote.total, order.courier, method) { method = it }
        Specs(order)
        DeliverTo(order)
        if (order.notes.isNotEmpty()) NotesCard(order.notes)
        InfoCard(8.dp) {
            PriceRows(order.quote)
            PaidRows(order)
            if (order.paymentId.isNotEmpty()) Text("Payment number ${order.paymentId}", style = AppType.small, color = Muted)
        }
        if (order.canCancel) {
            BigButton(
                "Cancel order", Click.CANCEL_ORDER, { askCancel = true }, kind = ButtonKind.DANGER_LIGHT, busy = cancelling,
                enabled = !paying,
            )
        }
    }
}
