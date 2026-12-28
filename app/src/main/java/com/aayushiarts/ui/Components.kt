package com.aayushiarts.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aayushiarts.BuildConfig
import com.aayushiarts.Click
import com.aayushiarts.Events
import com.aayushiarts.R
import com.aayushiarts.Route
import com.aayushiarts.data.COUNTRY_CODE
import com.aayushiarts.data.Quote
import com.aayushiarts.data.ShopInfo
import com.aayushiarts.data.Validation
import com.aayushiarts.data.rupees
import com.aayushiarts.ui.theme.Amber
import com.aayushiarts.ui.theme.AppType
import com.aayushiarts.ui.theme.Brand
import com.aayushiarts.ui.theme.Disabled
import com.aayushiarts.ui.theme.ErrorRed
import com.aayushiarts.ui.theme.Fill
import com.aayushiarts.ui.theme.Ink
import com.aayushiarts.ui.theme.Line
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Muted
import com.aayushiarts.ui.theme.Paper
import com.aayushiarts.ui.theme.Surface
import com.aayushiarts.ui.theme.TextDark
import com.aayushiarts.ui.theme.WhatsAppGreen

/** Page frame: optional title bar and progress, scrolling content, and an optional fixed bottom part. */
@Composable
fun Page(
    title: String? = null,
    onBack: (() -> Unit)? = null,
    step: Int? = null,
    gap: Dp = 18.dp,
    footer: Boolean = false,
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val focus = LocalFocusManager.current
    // A tap next to the text boxes closes the keyboard.
    val closesKeyboard = Modifier.pointerInput(focus) { detectTapGestures { focus.clearFocus() } }
    Column(Modifier.fillMaxSize().background(Paper).then(closesKeyboard).statusBarsPadding()) {
        if (title != null) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton({ Events.click(Click.BACK); onBack() }) { AppIcon(R.drawable.ic_back, TextDark, description = "Back") }
                }
                Text(
                    title, Modifier.padding(start = 4.dp).weight(1f).semantics { heading() },
                    style = AppType.heading, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (step != null) Progress(step)
        BoxWithConstraints(Modifier.weight(1f)) {
            // At least as tall as the screen, so that the footer is at the bottom of short pages too.
            Column(
                Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                Arrangement.SpaceBetween,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(gap),
                    content = content,
                )
                if (footer) Footer(if (bottom == null) Modifier.navigationBarsPadding() else Modifier)
            }
        }
        bottom?.invoke()
    }
}

@Composable
private fun Progress(step: Int) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 1..3) {
                Box(Modifier.weight(1f).height(4.dp).background(Line, CircleShape)) {
                    // The bar of this step fills up when the screen opens.
                    val fill = remember { Animatable(if (i < step) 1f else 0f) }
                    if (i == step) LaunchedEffect(Unit) { fill.animateTo(1f, tween(500, delayMillis = 150)) }
                    Box(Modifier.fillMaxWidth(fill.value).height(4.dp).background(Brand, CircleShape))
                }
            }
        }
        Text(
            "Step $step of 3: ${listOf("Options", "Your details", "Review")[step - 1]}",
            style = AppType.caption, color = Muted,
        )
    }
}

/** White bar with a line on top. Moves up with the keyboard. */
@Composable
fun BottomBar(content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface)) {
        HorizontalDivider(color = Line)
        Row(
            Modifier.fillMaxWidth().aboveKeyboard().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Stacked buttons without a background. */
@Composable
fun Actions(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().aboveKeyboard().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun Modifier.aboveKeyboard() = windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))

@Composable
fun NavBar(selected: String, onTab: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface)) {
        HorizontalDivider(color = Line)
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            NavTab("Home", Click.TAB_HOME, R.drawable.ic_home, selected == Route.HOME) { onTab(Route.HOME) }
            NavTab("Products", Click.TAB_PRODUCTS, R.drawable.ic_grid, selected == Route.PRODUCTS) { onTab(Route.PRODUCTS) }
            NavTab("My orders", Click.TAB_ORDERS, R.drawable.ic_orders, selected == Route.ORDERS) { onTab(Route.ORDERS) }
            NavTab("Profile", Click.TAB_PROFILE, R.drawable.ic_user, selected == Route.PROFILE) { onTab(Route.PROFILE) }
        }
    }
}

@Composable
private fun RowScope.NavTab(label: String, click: Click, @DrawableRes icon: Int, on: Boolean, onClick: () -> Unit) {
    val color = if (on) Ink else Muted
    val source = remember { MutableInteractionSource() }
    Column(
        Modifier.weight(1f).pressScale(source).clip(RoundedCornerShape(16.dp))
            .selectable(on, source, LocalIndication.current, role = Role.Tab) { Events.click(click); onClick() }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.background(if (on) Mist else Color.Transparent, CircleShape).padding(18.dp, 4.dp)) {
            AppIcon(icon, color)
        }
        Text(label, style = AppType.caption, color = color, maxLines = 1)
    }
}

/** [description] is read out by TalkBack. Leave it out when there is text next to the icon. */
@Composable
fun AppIcon(
    @DrawableRes id: Int,
    tint: Color = Ink,
    size: Dp = 24.dp,
    description: String? = null,
    modifier: Modifier = Modifier,
) = Icon(painterResource(id), description, modifier.size(size), tint)

@Composable
fun Art(@DrawableRes id: Int, width: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(id), null, modifier.width(width).aspectRatio(4f / 3f))

enum class ButtonKind(val background: Color, val content: Color) {
    PRIMARY(Fill, Surface), WHATSAPP(WhatsAppGreen, Surface), SECONDARY(Surface, Ink), DANGER(ErrorRed, Surface),
    DANGER_LIGHT(Surface, ErrorRed)
}

@Composable
fun BigButton(
    label: String,
    click: Click,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = { Events.click(click); onClick() },
        interactionSource = source,
        modifier = modifier.pressScale(source).fillMaxWidth().heightIn(min = 54.dp)
            .then(if (busy) Modifier.semantics { contentDescription = "Please wait" } else Modifier),
        enabled = enabled && !busy,
        shape = RoundedCornerShape(16.dp),
        border = when (kind) {
            ButtonKind.SECONDARY, ButtonKind.DANGER_LIGHT -> BorderStroke(1.dp, if (enabled) kind.content else Line)
            else -> null
        },
        colors = ButtonDefaults.buttonColors(
            containerColor = kind.background,
            contentColor = kind.content,
            disabledContainerColor = if (busy) kind.background else Disabled,
            disabledContentColor = if (busy) kind.content else Muted,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), color = kind.content, strokeWidth = 2.dp)
        } else {
            if (kind == ButtonKind.WHATSAPP) {
                AppIcon(R.drawable.ic_chat, kind.content, 22.dp, modifier = Modifier.padding(end = 10.dp).size(22.dp))
            }
            Text(label, style = AppType.bodyStrong)
        }
    }
}

/** Small filled button, at least 44 dp high. */
@Composable
fun SmallButton(
    label: String,
    click: Click,
    onClick: () -> Unit,
    background: Color = Mist,
    color: Color = Ink,
    @DrawableRes icon: Int? = null,
    /** Says which one in the event, when several buttons share a [click]. */
    item: String? = null,
) {
    Row(
        Modifier.tappable(RoundedCornerShape(14.dp), background, Role.Button) { Events.click(click, item); onClick() }
            .heightIn(min = 44.dp).padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) AppIcon(icon, color, 20.dp)
        Text(label, style = AppType.smallStrong, color = color)
    }
}

@Composable
fun TextLink(label: String, click: Click, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Ink) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { Events.click(click); onClick() }
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = AppType.bodyStrong, color = color) }
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.semantics { heading() }, style = AppType.heading)
        content()
    }
}

/** Marks the selected look shared by chips, tiles and option rows. [item] names the choice in the event. */
@Composable
private fun Modifier.choice(on: Boolean, corner: Dp, click: Click, item: String, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val focus = LocalFocusManager.current
    val fill by animateColorAsState(if (on) Mist else Surface, label = "fill")
    val edge by animateColorAsState(if (on) Ink else Line, label = "edge")
    val width by animateDpAsState(if (on) 2.dp else 1.dp, label = "width")
    return pressScale(source)
        .clip(RoundedCornerShape(corner))
        .background(fill)
        .border(width, edge, RoundedCornerShape(corner))
        .selectable(on, source, LocalIndication.current, role = Role.RadioButton) {
            Events.click(click, item)
            focus.clearFocus()
            onClick()
        }
}

/** [group] is what is being chosen, for the event. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(labels: List<String>, selected: Int, click: Click, group: String, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Text(
                label, Modifier.choice(on, 12.dp, click, "$group: $label") { onSelect(i) }.padding(16.dp, 12.dp),
                style = if (on) AppType.smallStrong else AppType.small, color = if (on) Ink else TextDark,
            )
        }
    }
}

@Composable
fun QuantityTile(quantity: String, rate: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxHeight().choice(on, 14.dp, Click.QUANTITY, quantity, onClick).padding(4.dp, 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(quantity, style = AppType.heading, color = if (on) Ink else TextDark, maxLines = 1)
        Text(rate, style = AppType.caption, color = Muted, textAlign = TextAlign.Center)
    }
}

@Composable
fun OptionRow(title: String, click: Click, details: String, @DrawableRes icon: Int, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().choice(on, 16.dp, click, title, onClick).padding(16.dp, 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.bodyStrong)
            Text(details, style = AppType.small, color = Muted)
        }
        Box(
            Modifier.size(24.dp).background(if (on) Ink else Surface, CircleShape)
                .border(1.5.dp, if (on) Ink else Muted, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (on) AppIcon(R.drawable.ic_check, Surface, 16.dp, modifier = Modifier.popIn()) }
    }
}

/** Text box with its label above. [filter] drops characters that are not allowed. */
@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    maxLength: Int = 80,
    multiLine: Boolean = false,
    last: Boolean = false,
    focus: FocusRequester? = null,
) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        // The box below carries the label for TalkBack.
        Text(label, Modifier.clearAndSetSemantics { }, style = AppType.smallStrong)
        OutlinedTextField(
            value = value,
            onValueChange = { typed ->
                val allowed = when (keyboard) {
                    KeyboardType.Phone -> Validation.cleanPhone(typed)
                    KeyboardType.Number -> typed.filter { it in '0'..'9' }
                    KeyboardType.Decimal -> typed.filter { it in '0'..'9' || it == '.' }
                    else -> typed
                }
                onChange(allowed.take(maxLength))
            },
            modifier = Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier).semantics {
                contentDescription = label
                if (error != null) error(error)
            },
            placeholder = { Text(hint, style = AppType.body, color = Muted) },
            leadingIcon = if (keyboard == KeyboardType.Phone) {
                { Text(COUNTRY_CODE, Modifier.padding(start = 16.dp, end = 4.dp), style = AppType.bodyStrong) }
            } else null,
            isError = error != null,
            singleLine = !multiLine,
            textStyle = AppType.body,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                keyboardType = keyboard,
                imeAction = if (multiLine) ImeAction.Default else if (last) ImeAction.Done else ImeAction.Next,
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Surface,
                unfocusedContainerColor = Surface,
                errorContainerColor = Surface,
                unfocusedBorderColor = Line,
                focusedBorderColor = Ink,
            ),
        )
        if (error != null) ErrorText(error)
    }
}

@Composable
fun PhoneField(value: String, onChange: (String) -> Unit, last: Boolean = false) = Field(
    "Mobile number", value, onChange,
    hint = "10 digits",
    error = if (value.length == 10 && !Validation.phone(value)) {
        "Enter a 10-digit Indian mobile number"
    } else null,
    keyboard = KeyboardType.Phone, maxLength = 10, last = last,
)

/** Says what is wrong only after leaving the field, not while typing. */
@Composable
fun EmailField(value: String, onChange: (String) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    Field(
        "Email", value, onChange, Modifier.onFocusChanged { typing = it.hasFocus },
        hint = "We send your design here",
        error = if (!typing && value.isNotBlank() && !Validation.email(value.trim())) "Check the email address" else null,
        keyboard = KeyboardType.Email, maxLength = 100,
    )
}

@Composable
fun PinField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) = Field(
    "PIN code", value, onChange, modifier,
    hint = "6 digits",
    error = if (value.length == 6 && !Validation.pinCode(value)) {
        "Enter a valid 6-digit PIN code"
    } else null,
    keyboard = KeyboardType.Number, maxLength = 6,
)

@Composable
fun ErrorText(text: String) = Text(text, style = AppType.small, color = ErrorRed)

/** White card with a thin border. */
@Composable
fun InfoCard(gap: Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Surface)
            .border(1.dp, Line, RoundedCornerShape(20.dp)).padding(18.dp, 16.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
fun Note(text: String, @DrawableRes icon: Int) {
    Row(
        Modifier.fillMaxWidth().background(Mist, RoundedCornerShape(16.dp)).padding(16.dp, 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(icon)
        Text(text, Modifier.weight(1f), style = AppType.small)
    }
}

@Composable
fun ValueRow(label: String, value: String, strong: Boolean = false) {
    val style = if (strong) AppType.heading else AppType.body
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, Modifier.weight(1f), style = style, color = if (strong) TextDark else Muted)
        Text(value, style = style)
    }
}

@Composable
fun PriceCard(quote: Quote) = InfoCard(8.dp) { PriceRows(quote) }

@Composable
fun PriceRows(quote: Quote) {
    ValueRow("Printing", rupees(quote.printing))
    if (quote.design > 0) ValueRow("Design", rupees(quote.design))
    if (quote.delivery > 0) ValueRow("Courier", rupees(quote.delivery))
    if (quote.gst > 0) {
        HorizontalDivider(color = Line)
        if (quote.beforeGst != quote.printing) ValueRow("Before GST", rupees(quote.beforeGst))
        ValueRow("GST ${quote.gstPercent}%", rupees(quote.gst))
    }
    HorizontalDivider(color = Line)
    ValueRow("Total", rupees(quote.total), strong = true)
}

/** Picture, title, one line of details and a link-coloured line. */
@Composable
fun ProductRow(
    look: ProductLook,
    title: String,
    details: String,
    action: String?,
    click: Click,
    productId: String,
    modifier: Modifier = Modifier,
    tag: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().tappable(RoundedCornerShape(20.dp), Surface) { Events.click(click, productId); onClick() }
            .border(1.dp, Line, RoundedCornerShape(20.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(100.dp, 88.dp).background(look.tint, RoundedCornerShape(14.dp)), Alignment.Center) {
            Art(look.art, 84.dp)
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = AppType.heading)
            Text(details, style = AppType.small, color = Muted)
            if (action != null) Text(action, style = AppType.smallStrong, color = Ink)
            tag()
        }
        AppIcon(R.drawable.ic_next, Muted, 20.dp)
    }
}

@Composable
fun BigMessage(title: String, details: String) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.semantics { heading() }, style = AppType.display)
        Text(details, style = AppType.body, color = Muted)
    }
}

@Composable
fun StatusIcon(@DrawableRes icon: Int, background: Color, tint: Color) {
    Box(Modifier.padding(top = 32.dp).popIn().background(background, CircleShape).padding(22.dp)) {
        AppIcon(icon, tint, 36.dp)
    }
}

/** For telling us which version a customer has. */
@Composable
fun VersionText() = Text(
    "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", Modifier.fillMaxWidth(),
    style = AppType.small, color = Muted, textAlign = TextAlign.Center,
)

/** The shop's signature. Its colour runs down into whatever is below it. */
@Composable
private fun Footer(modifier: Modifier) = Column(
    Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Paper, Amber))).then(modifier)
        .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 48.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(
        "Made with \u2764\uFE0F in India by ${ShopInfo.NAME}",
        Modifier.clearAndSetSemantics { contentDescription = "Made with love in India by ${ShopInfo.NAME}" },
        style = AppType.heading, color = Muted, textAlign = TextAlign.Center,
    )
    Text("Precise job of D.T.P", style = AppType.body, color = Muted, textAlign = TextAlign.Center)
}
