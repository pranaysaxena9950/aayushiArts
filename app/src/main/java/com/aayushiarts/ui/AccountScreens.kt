package com.aayushiarts.ui

import com.aayushiarts.ui.theme.MutedOnGlass
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aayushiarts.CodePurpose
import com.aayushiarts.OrdersState
import com.aayushiarts.Click
import com.aayushiarts.Events
import com.aayushiarts.R
import com.aayushiarts.data.Address
import com.aayushiarts.data.Order
import com.aayushiarts.data.Profile
import com.aayushiarts.data.User
import com.aayushiarts.data.Validation
import com.aayushiarts.data.rupees
import com.aayushiarts.data.showPhone
import com.aayushiarts.ui.theme.AppType
import com.aayushiarts.ui.theme.ErrorRed
import com.aayushiarts.ui.theme.Ink
import com.aayushiarts.ui.theme.Leaf
import com.aayushiarts.ui.theme.Line
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Muted
import com.aayushiarts.ui.theme.Surface
import com.aayushiarts.ui.theme.TextDark
import com.aayushiarts.ui.theme.WhatsAppGreen
import kotlinx.coroutines.delay

private const val CODE_LENGTH = 6
private const val RESEND_SECONDS = 30

// ---- my orders

@Composable
fun OrdersScreen(
    loggedIn: Boolean,
    state: OrdersState,
    onOrder: (Order) -> Unit,
    onLogIn: () -> Unit,
    onProducts: () -> Unit,
    navBar: @Composable () -> Unit,
) = Page(gap = 14.dp, bottom = navBar) {
    Text("My orders", Modifier.semantics { heading() }, style = AppType.title)
    when {
        !loggedIn -> EmptyState("Log in to see your orders", "Your past orders are saved to your mobile number.") {
            BigButton("Log in", Click.LOG_IN, onLogIn)
        }
        state is OrdersState.Loading -> Text("Loading your orders…", style = AppType.body, color = Muted)
        state is OrdersState.Failed -> ErrorText("We could not load your orders. Close the app and open it again.")
        state is OrdersState.Loaded && state.orders.isEmpty() ->
            EmptyState("No orders yet", "Choose a product and your order will show here.") {
                BigButton("See products", Click.SEE_ALL_PRODUCTS, onProducts)
            }
        state is OrdersState.Loaded -> {
            Note("We email you the design to approve. The status here changes by itself.", R.drawable.ic_orders)
            state.orders.forEach { order ->
                ProductRow(lookOf(order.productId), order.title, order.sizeText, rupees(order.quote.total), Click.ORDER, order.productId, tag = { StatusTag(order) }) { onOrder(order) }
            }
        }
    }
}

// ---- profile

@Composable
fun ProfileScreen(
    user: User?,
    profile: Profile?,
    onLogIn: () -> Unit,
    onEdit: () -> Unit,
    onAddress: (Int) -> Unit,
    onOrders: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit,
    onPrivacy: () -> Unit,
    onLogOut: () -> Unit,
    onDelete: () -> Unit,
    navBar: @Composable () -> Unit,
) = Page(footer = true, bottom = navBar) {
    Text("Profile", Modifier.semantics { heading() }, style = AppType.title)
    when {
        user == null -> Invite("Log in to order", "See prices, place orders and save your addresses.", "Log in", Click.LOG_IN, onLogIn)
        profile != null && profile.name.isEmpty() -> Invite(
            "Order faster next time", "Save your name and address once. We fill them in for every order.",
            "Add your details", Click.ADD_DETAILS, onEdit,
        )
        else -> Row(
            Modifier.fillMaxWidth().background(Mist, RoundedCornerShape(24.dp)).padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(56.dp).background(Ink, CircleShape), Alignment.Center) {
                val initials = initials(profile?.name.orEmpty())
                if (initials.isEmpty()) AppIcon(R.drawable.ic_user, Surface)
                else Text(initials, style = AppType.heading, color = Surface)
            }
            Column(Modifier.weight(1f)) {
                if (profile != null) Text(profile.name, style = AppType.heading)
                Text(showPhone(user.phone), style = AppType.body, color = Muted)
                if (profile != null && profile.id > 0) Text("Customer ID ${profile.id}", style = AppType.small, color = Muted)
            }
            if (profile != null) SmallButton("Edit", Click.EDIT_DETAILS, onEdit, Surface)
        }
    }
    if (user != null && profile != null && (profile.name.isNotEmpty() || profile.addresses.isNotEmpty())) {
        Section("Saved addresses") {
            if (profile.addresses.isNotEmpty()) MenuCard {
                profile.addresses.forEachIndexed { i, address ->
                    if (i > 0) HorizontalDivider(color = Line)
                    MenuRow(address.label, Click.EDIT_ADDRESS, R.drawable.ic_pin, address.oneLine) { onAddress(i) }
                }
            }
            if (profile.addresses.size < Profile.MAX_ADDRESSES) {
                BigButton("Add address", Click.ADD_ADDRESS, { onAddress(-1) }, kind = ButtonKind.SECONDARY)
            }
        }
    }
    MenuCard {
        MenuRow("My orders", Click.MY_ORDERS, R.drawable.ic_orders, onClick = onOrders)
        HorizontalDivider(color = Line)
        MenuRow("Help on WhatsApp", Click.HELP, R.drawable.ic_chat, onClick = onHelp)
        HorizontalDivider(color = Line)
        MenuRow("About Aayushi Arts", Click.ABOUT, R.drawable.ic_store, onClick = onAbout)
        HorizontalDivider(color = Line)
        MenuRow("Privacy policy", Click.PRIVACY, R.drawable.ic_note, onClick = onPrivacy)
        if (user != null) {
            HorizontalDivider(color = Line)
            MenuRow("Log out", Click.LOG_OUT, R.drawable.ic_log_out, onClick = onLogOut)
            HorizontalDivider(color = Line)
            MenuRow("Delete account", Click.DELETE_ACCOUNT, R.drawable.ic_delete, color = ErrorRed, onClick = onDelete)
        }
    }
    VersionText()
}

private fun initials(name: String) =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { words ->
        if (words.size > 1) listOf(words.first(), words.last()) else words
    }.joinToString("") { it.take(1).uppercase() }

@Composable
private fun Invite(title: String, details: String, action: String, click: Click, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Mist, RoundedCornerShape(24.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = AppType.heading)
            Text(details, style = AppType.body, color = Muted)
        }
        BigButton(action, click, onClick)
    }
}

@Composable
private fun MenuCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, Line, shape), content = content)
}

@Composable
private fun MenuRow(title: String, click: Click, icon: Int, details: String? = null, color: Color = TextDark, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { Events.click(click); onClick() }.padding(18.dp, 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(icon, if (color == TextDark) Ink else color)
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.bodyStrong, color = color)
            if (details != null) Text(details, style = AppType.small, color = Muted)
        }
        AppIcon(R.drawable.ic_next, Muted, 20.dp)
    }
}

@Composable
fun EditProfileScreen(
    user: User,
    profile: Profile,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (name: String, email: String, phone: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var email by rememberSaveable { mutableStateOf(profile.email) }
    var phone by rememberSaveable { mutableStateOf(user.phone) }
    // Not everybody has an email before the first order.
    val emailValid = email.isBlank() || Validation.email(email.trim())
    Page("Edit your details", onBack, bottom = {
        BottomBar {
            BigButton(
                "Save details", Click.SAVE_DETAILS, { onSave(name.trim(), email.trim(), phone) },
                enabled = name.isNotBlank() && emailValid && Validation.phone(phone), busy = busy,
            )
        }
    }) {
        Field("Full name", name, { name = it }, hint = "Your name")
        EmailField(email, { email = it })
        PhoneField(phone, { phone = it }, last = true)
        Text(
            "You log in with this mobile number. To change it, we send a code to the new number.",
            style = AppType.small, color = Muted,
        )
        if (error != null) ErrorText(error)
    }
}

@Composable
fun AddressScreen(
    /** Null for a new address. */
    old: Address?,
    onBack: () -> Unit,
    onSave: (Address) -> Unit,
    onDelete: () -> Unit,
) {
    val labels = listOf("Home", "Shop", "Office", "Other")
    // Saved as text, in the same order as in Address.
    var fields by rememberSaveable {
        val a = old ?: Address(labels[0], "", "", "", "")
        mutableStateOf(arrayListOf(a.label, a.line, a.city, a.pin, a.state))
    }
    val address = Address(fields[0], fields[1], fields[2], fields[3], fields[4])
    fun change(a: Address) {
        fields = arrayListOf(a.label, a.line, a.city, a.pin, a.state)
    }
    val valid = address.line.isNotBlank() && address.city.isNotBlank() && address.state.isNotBlank() &&
        Validation.pinCode(address.pin)
    Page(if (old == null) "Add address" else "Edit address", onBack, bottom = {
        BottomBar {
            BigButton("Save address", Click.SAVE_ADDRESS, {
                onSave(address.copy(line = address.line.trim(), city = address.city.trim(), state = address.state.trim()))
            }, enabled = valid)
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Save as", style = AppType.smallStrong)
            Chips(labels, labels.indexOf(address.label), Click.ADDRESS_LABEL, "Save as") { change(address.copy(label = labels[it])) }
        }
        AddressFields(address, ::change)
        if (old != null) TextLink("Delete this address", Click.DELETE_ADDRESS, onDelete, color = ErrorRed)
    }
}

// ---- log in

@Composable
fun LoginScreen(
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onPrivacy: () -> Unit,
) {
    var phone by rememberSaveable { mutableStateOf("") }
    Page("Log in", onBack, bottom = {
        Actions {
            BigButton("Send code", Click.SEND_CODE, { onSend(phone) }, enabled = Validation.phone(phone), busy = busy)
            Text(
                "By continuing, you agree to our Privacy policy.",
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { Events.click(Click.PRIVACY); onPrivacy() }.padding(8.dp),
                style = AppType.small, color = MutedOnGlass, textAlign = TextAlign.Center,
            )
        }
    }) {
        BigMessage(
            "Log in with your mobile number",
            "Log in to see prices and place orders. Your choices stay saved.",
        )
        PhoneField(phone, { phone = it }, last = true)
        if (error != null) ErrorText(error)
        else Text("We will send a 6-digit code by SMS.", style = AppType.small, color = Muted)
    }
}

@Composable
fun CodeScreen(
    phone: String,
    purpose: CodePurpose,
    codesSent: Int,
    /** The phone checked the number by itself, so no code is needed. */
    verified: Boolean,
    busy: Boolean,
    error: String?,
    wrongCode: Boolean,
    onEdited: () -> Unit,
    onBack: () -> Unit,
    onResend: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val deleting = purpose == CodePurpose.DELETE_ACCOUNT
    var code by rememberSaveable(codesSent) { mutableStateOf("") }
    var wait by rememberSaveable(codesSent) { mutableIntStateOf(RESEND_SECONDS) }
    LaunchedEffect(codesSent) {
        while (wait > 0) {
            delay(1000)
            wait--
        }
    }
    Page(if (deleting) "Confirm it is you" else "Enter code", onBack, bottom = {
        Actions {
            BigButton(
                when (purpose) {
                    CodePurpose.LOG_IN -> "Log in"
                    CodePurpose.CHANGE_PHONE -> "Change number"
                    CodePurpose.DELETE_ACCOUNT -> "Delete account now"
                },
                when (purpose) {
                    CodePurpose.LOG_IN -> Click.CONFIRM_LOG_IN
                    CodePurpose.CHANGE_PHONE -> Click.CONFIRM_NEW_NUMBER
                    CodePurpose.DELETE_ACCOUNT -> Click.CONFIRM_DELETE
                },
                { onSubmit(code) },
                kind = if (deleting) ButtonKind.DANGER else ButtonKind.PRIMARY,
                enabled = verified || code.length == CODE_LENGTH, busy = busy,
            )
            if (deleting) BigButton("Keep my account", Click.KEEP_ACCOUNT, onBack, kind = ButtonKind.SECONDARY, enabled = !busy)
        }
    }) {
        val warning = if (deleting) " Your account is deleted as soon as you confirm." else ""
        if (verified) {
            BigMessage("Your number is checked", "No code is needed for ${showPhone(phone)}.$warning")
            return@Page
        }
        BigMessage(
            if (deleting) "Enter the code to delete" else "Enter the 6-digit code",
            "Sent by SMS to ${showPhone(phone)}.$warning",
        )
        CodeBoxes(code, wrongCode) {
            code = it
            onEdited()
        }
        if (error != null) ErrorText(error)
        if (wait > 0) {
            Text("Send again in $wait seconds", style = AppType.small, color = Muted)
        } else {
            TextLink("Send a new code", Click.SEND_NEW_CODE, { if (!busy) onResend() })
        }
        if (!deleting) TextLink("Change number", Click.CHANGE_NUMBER, onBack)
    }
}

/** One real text field drawn as six boxes, so pasting and keyboard suggestions work. */
@Composable
private fun CodeBoxes(code: String, wrong: Boolean, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = code,
        onValueChange = { typed -> onChange(typed.filter { it in '0'..'9' }.take(CODE_LENGTH)) },
        modifier = Modifier.fillMaxWidth().shake(wrong).focusRequester(focus).semantics { contentDescription = "6-digit code" },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        singleLine = true,
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until CODE_LENGTH) {
                    val digit = code.getOrNull(i)
                    val color = if (wrong) ErrorRed else if (digit != null || i == code.length) Ink else Line
                    Box(
                        Modifier.weight(1f).heightIn(min = 60.dp).background(Surface, RoundedCornerShape(14.dp))
                            .border(if (color == Line) 1.dp else 2.dp, color, RoundedCornerShape(14.dp)),
                        Alignment.Center,
                    ) { Text(digit?.toString().orEmpty(), style = AppType.title) }
                }
            }
        },
    )
}

// ---- after logging in

private const val WELCOME_MS = 2200L
private const val LOADING_MS = 12_000L

private enum class Welcome { CHECKING, ASK_NAME, GREET }

/** Shows that logging in worked. Asks new customers for their name, and greets the others. */
@Composable
fun WelcomeScreen(profile: Profile?, onName: (String) -> Unit, onDone: () -> Unit) {
    val savedName = profile?.name.orEmpty()
    var name by rememberSaveable { mutableStateOf("") }
    var isNew by rememberSaveable { mutableStateOf(false) }
    val state = when {
        profile == null -> Welcome.CHECKING
        savedName.isEmpty() -> Welcome.ASK_NAME
        else -> Welcome.GREET
    }
    LaunchedEffect(state) {
        when (state) {
            // On a very slow connection, don't keep the customer waiting.
            Welcome.CHECKING -> { delay(LOADING_MS); onDone() }
            Welcome.ASK_NAME -> isNew = true
            Welcome.GREET -> { delay(WELCOME_MS); onDone() }
        }
    }
    Page(gap = 12.dp, bottom = {
        if (state == Welcome.ASK_NAME) Actions {
            BigButton("Continue", Click.SAVE_NAME, { onName(name.trim()) }, enabled = name.isNotBlank())
            TextLink("Skip for now", Click.SKIP_NAME, onDone, color = TextDark)
        }
    }) {
        SuccessMark(Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp))
        AnimatedContent(
            state, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "welcome",
        ) { now ->
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp)) {
                when (now) {
                    Welcome.CHECKING -> Greeting("You are logged in", "Getting your details…")
                    Welcome.ASK_NAME -> {
                        Greeting("You are logged in", "What should we call you?")
                        Field("Full name", name, { name = it }, hint = "Your name", last = true)
                    }
                    Welcome.GREET -> Greeting(
                        if (isNew) "Welcome, $savedName" else "Welcome back, $savedName",
                        "You can now see prices and place orders.",
                    )
                }
            }
        }
    }
}

@Composable
private fun Greeting(title: String, details: String) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Text(title, Modifier.semantics { heading() }, style = AppType.display, textAlign = TextAlign.Center)
        Text(details, style = AppType.body, color = Muted, textAlign = TextAlign.Center)
    }
}

// ---- delete account

@Composable
fun DeleteScreen(phone: String, busy: Boolean, error: String?, onBack: () -> Unit, onDelete: () -> Unit) =
    Page("Delete account", onBack, bottom = {
        Actions {
            BigButton("Delete my account", Click.DELETE_SEND_CODE, onDelete, kind = ButtonKind.DANGER, busy = busy)
            BigButton("Keep my account", Click.KEEP_ACCOUNT, onBack, kind = ButtonKind.SECONDARY)
        }
    }) {
        BigMessage("Delete your account?", "This is permanent. We cannot bring your account back.")
        InfoCard {
            Text("What we delete", style = AppType.heading)
            Item("Your name, mobile number and email", R.drawable.ic_delete)
            Item("Your saved addresses", R.drawable.ic_delete)
            Item("Your order list in this app", R.drawable.ic_delete)
            Item("The designs you uploaded", R.drawable.ic_delete)
        }
        InfoCard {
            Text("Good to know", style = AppType.heading)
            Item(
                "Orders you already placed will still be printed. To cancel one, do it in My orders first.",
                R.drawable.ic_note,
            )
            Item("We keep your customer ID, without your details, so that nobody else gets it.", R.drawable.ic_note)
            Item("We may keep bills that the law asks us to keep.", R.drawable.ic_note)
        }
        if (error != null) ErrorText(error)
        else Text("To confirm, we send a code by SMS to ${showPhone(phone)}.", style = AppType.small, color = Muted)
    }

@Composable
private fun Item(text: String, icon: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppIcon(icon, Muted, 20.dp)
        Text(text, Modifier.weight(1f), style = AppType.body)
    }
}

@Composable
fun DeletedScreen(onHome: () -> Unit) = Page(gap = 20.dp, bottom = {
    Actions { BigButton("Back to home", Click.BACK_TO_HOME, onHome) }
}) {
    StatusIcon(R.drawable.ic_check, Leaf, WhatsAppGreen)
    BigMessage(
        "Your account is deleted",
        "You can still look at our products. To order again, log in with your mobile number.",
    )
}

// ---- information

@Composable
fun AboutScreen(onBack: () -> Unit) = Page("About Aayushi Arts", onBack, footer = true) {
    BigMessage(
        "Printing for your shop, office and wedding",
        "Aayushi Arts is a printing press. We print visiting cards, marriage cards, flex banners, ID cards, " +
            "pamphlets and more, and deliver across India.",
    )
    VersionText()
}

/** Keep this text in step with what the app really stores. */
@Composable
fun PrivacyScreen(onBack: () -> Unit) = Page("Privacy policy", onBack) {
    for ((title, text) in listOf(
        "What we save" to "Your customer ID, mobile number, name, email, delivery addresses, orders and the designs you upload.",
        "How you use the app" to "We count which pages are opened and which buttons are tapped, with Google Analytics. " +
            "Your name, mobile number, email, address and anything you type are never part of this count. It helps us make " +
            "the app better, and is not used for ads.",
        "Why we save it" to "To log you in, send you designs to approve, print and deliver your orders, and show you your past orders.",
        "Where it is kept" to "In Google Firebase, which also sends the login code by SMS. Google uses your mobile " +
            "number to stop spam and misuse of the login. Every design you upload has its " +
            "own link. Anyone who has that link can open it.",
        "Payments" to "Razorpay takes the payment. It gets your name, mobile number, email and the amount. Your card, UPI " +
            "and bank details go only to Razorpay, and we never see them. We keep the payment number with your order.",
        "Who can see it" to "Only you and Aayushi Arts. We share your name, mobile number and address with the " +
            "courier that delivers your order. We do not sell your details.",
        "Delete your details" to "Open Profile and choose Delete account. This removes your login, name, email, addresses, " +
            "order list and uploaded designs. Your customer ID stays, without your details. We may keep bills that the law asks us to keep, and WhatsApp chats stay in WhatsApp.",
        "Questions" to "Message us from Help on WhatsApp in your profile.",
    )) {
        Section(title) { Text(text, style = AppType.body, color = Muted) }
    }
}
