package com.aayushiarts.ui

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
import com.aayushiarts.ui.theme.WhatsAppGreen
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
    val product = draft.product
    val look = lookOf(product.id)
    val quote = if (loggedIn) draft.quote() else null
    Page(product.name, onBack, step = 1, gap = 24.dp, bottom = {
        BottomBar {
            if (!loggedIn) {
                BigButton("Log in to see price", Click.LOG_IN_TO_SEE_PRICE, onLogIn)
            } else {
                TotalButton(quote) { showPrice = true }
                BigButton("Continue", Click.CONTINUE, onContinue, Modifier.weight(1f), enabled = quote != null)
            }
        }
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
    if (showPrice && quote != null) PriceSheet(draft, quote) { showPrice = false }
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
    uploading: Boolean,
    onBack: () -> Unit,
    onOptions: () -> Unit,
    onDetails: () -> Unit,
    onPlace: () -> Unit,
) {
    // Only used to show the summary. The real order gets its number when it is placed.
    val order = draft.toOrder("", 0) ?: return
    Page("Review order", onBack, step = 3, gap = 14.dp, bottom = {
        BottomBar {
            if (uploading && !draft.needsDesign) BigButton("Uploading your design…", Click.PLACE_ORDER, {}, enabled = false)
            else BigButton("Order on WhatsApp", Click.PLACE_ORDER, onPlace, kind = ButtonKind.WHATSAPP)
        }
    }) {
        ProductRow(lookOf(order.productId), order.title, order.sizeText, "Change options", Click.CHANGE_OPTIONS, order.productId, onClick = onOptions)
        Specs(order)
        DeliverTo(order, onDetails)
        if (order.notes.isNotEmpty()) NotesCard(order.notes)
        PriceCard(order.quote)
        Note(
            "Your order opens in WhatsApp. Press send there, and we will confirm the price, payment and delivery date.",
            R.drawable.ic_chat,
        )
    }
}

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
            Text(if (order.courier) order.address else "Pick up from shop", style = AppType.small, color = Muted)
        }
        if (onClick != null) AppIcon(R.drawable.ic_next, Muted, 20.dp)
    }
}

@Composable
fun ReadyScreen(
    orderId: String,
    whatsAppInstalled: Boolean,
    designUploaded: Boolean,
    onWhatsApp: () -> Unit,
    onOrders: () -> Unit,
    onHome: () -> Unit,
) = Page(gap = 20.dp, bottom = {
    Actions {
        if (whatsAppInstalled) BigButton("Open WhatsApp again", Click.OPEN_WHATSAPP, onWhatsApp, kind = ButtonKind.WHATSAPP)
        else BigButton("Get WhatsApp", Click.GET_WHATSAPP, onWhatsApp, kind = ButtonKind.WHATSAPP)
        BigButton("See my orders", Click.MY_ORDERS, onOrders, kind = ButtonKind.SECONDARY)
        TextLink("Back to home", Click.BACK_TO_HOME, onHome)
    }
}) {
    if (whatsAppInstalled) {
        StatusIcon(R.drawable.ic_chat, Leaf, WhatsAppGreen)
        BigMessage(
            "Press send in WhatsApp to place your order",
            "Your order is written in the chat and saved in My orders. Order number $orderId.",
        )
        InfoCard(16.dp) {
            Text("What happens next", style = AppType.heading)
            NextStep(1, "Press send in the chat", "We only get your order after you send it.")
            if (designUploaded) NextStep(2, "Your design is with us", "You don’t need to send it again in the chat.")
            else NextStep(2, "Share your design or text", "Send designs as a document to keep the quality high.")
            NextStep(3, "We reply to confirm", "You get the final price, payment and delivery date.")
        }
    } else {
        StatusIcon(R.drawable.ic_alert, Amber, TextDark)
        BigMessage(
            "Install WhatsApp to send your order",
            "WhatsApp is not on this phone. Your order is saved in My orders, so you can send it later.",
        )
    }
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
fun OrderDetailsScreen(order: Order, onBack: () -> Unit, onSend: () -> Unit, onAgain: () -> Unit) {
    val look = lookOf(order.productId)
    Page("Order ${order.id}", onBack, gap = 14.dp, bottom = {
        Actions {
            BigButton("Send again on WhatsApp", Click.SEND_ORDER_AGAIN, onSend, kind = ButtonKind.WHATSAPP)
            BigButton("Order again", Click.ORDER_AGAIN, onAgain, kind = ButtonKind.SECONDARY)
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
        Specs(order)
        DeliverTo(order)
        if (order.notes.isNotEmpty()) NotesCard(order.notes)
        PriceCard(order.quote)
    }
}
