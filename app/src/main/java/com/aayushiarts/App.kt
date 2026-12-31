package com.aayushiarts

import com.aayushiarts.ui.PaymentResultScreen
import com.aayushiarts.data.OrderStatus
import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aayushiarts.data.ShopInfo
import com.aayushiarts.ui.AboutScreen
import com.aayushiarts.ui.AddressScreen
import com.aayushiarts.ui.CodeScreen
import com.aayushiarts.ui.DeleteScreen
import com.aayushiarts.ui.DeletedScreen
import com.aayushiarts.ui.DetailsScreen
import com.aayushiarts.ui.EditProfileScreen
import com.aayushiarts.ui.HomeScreen
import com.aayushiarts.ui.LoginScreen
import com.aayushiarts.ui.NavBar
import com.aayushiarts.ui.OptionsScreen
import com.aayushiarts.ui.OrderDetailsScreen
import com.aayushiarts.ui.OrdersScreen
import com.aayushiarts.ui.PrivacyScreen
import com.aayushiarts.ui.ProductsScreen
import com.aayushiarts.ui.ProfileScreen
import com.aayushiarts.ui.ReadyScreen
import com.aayushiarts.ui.ReviewScreen
import com.aayushiarts.ui.WelcomeScreen
import com.aayushiarts.ui.enter
import com.aayushiarts.ui.theme.AppType
import com.aayushiarts.ui.theme.Fill
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Paper
import com.aayushiarts.ui.theme.Surface
import com.aayushiarts.ui.theme.TextDark
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.airbnb.lottie.compose.LottieConstants
import com.aayushiarts.ui.theme.Muted
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlinx.coroutines.delay

/** A little longer than the animation, which takes 2.2 seconds. */
private const val SPLASH_MS = 2500L
private const val HELLO = "Hello Aayushi Arts, I need help with printing."

@Composable
fun App(vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    val splashDone by vm.splashDone.collectAsState()

    vm.toPay?.let { order ->
        LaunchedEffect(order) {
            vm.paymentOpened()
            Payment.open(context as MainActivity, order)
        }
    }
    LaunchedEffect(vm.notice) {
        vm.notice?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        vm.notice = null
    }
    CompositionLocalProvider(LocalContentColor provides TextDark) {
        AnimatedContent(splashDone, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) }, label = "splash") {
            if (it) Screens(vm) else Splash(vm::splashFinished)
        }
        AnimatedVisibility(vm.confirming, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) { PlacingOrder() }
    }
}

@Composable
private fun Splash(onDone: () -> Unit) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.splash_print))
    val view = LocalView.current
    LaunchedEffect(Unit) {
        Events.page("splash")
        delay(SPLASH_MS)
        onDone()
    }
    // White status bar icons, only while the dark splash is open.
    DisposableEffect(view) {
        val window = (view.context as Activity).window
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = true
            bars.isAppearanceLightNavigationBars = true
        }
    }
    Column(
        Modifier.fillMaxSize().background(Fill).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        LottieAnimation(composition, Modifier.width(280.dp).aspectRatio(400f / 340f))
        Text(ShopInfo.NAME, Modifier.enter(4), style = AppType.display, color = Surface)
        Text(
            "Printing for your shop, office and wedding", Modifier.enter(6),
            style = AppType.body, color = Mist, textAlign = TextAlign.Center,
        )
    }
}

/** Covers everything after the payment, until the shop has the order. */
@Composable
private fun PlacingOrder() {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.placing_order))
    LaunchedEffect(Unit) { Events.page("placing_order") }
    Column(
        // Takes all taps, so nothing below it can be pressed.
        Modifier.fillMaxSize().background(Paper).pointerInput(Unit) { detectTapGestures { } }.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        LottieAnimation(
            composition, Modifier.width(260.dp).aspectRatio(300f / 260f), iterations = LottieConstants.IterateForever,
        )
        Text(
            "Placing your order…", Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = AppType.title, textAlign = TextAlign.Center,
        )
        Text("Please keep the app open.", style = AppType.body, color = Muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Screens(vm: AppViewModel) {
    val stack by vm.stack.collectAsState()
    BackHandler(enabled = stack.size > 1) {
        Events.click(Click.PHONE_BACK)
        vm.back()
    }
    LaunchedEffect(stack.last()) {
        val route = stack.last()
        val aboutDraft = route in setOf(Route.OPTIONS, Route.DETAILS, Route.REVIEW)
        Events.page(route, if (aboutDraft) vm.draft?.product?.id else null)
    }

    // Remembers scrolling and typed text of screens further back, and forgets closed ones.
    val holder = rememberSaveableStateHolder()
    var known by remember { mutableStateOf(stack) }
    LaunchedEffect(stack) {
        (known - stack.toSet()).forEach(holder::removeState)
        known = stack
    }
    Box(
        Modifier.fillMaxSize().background(Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            stack, Modifier.widthIn(max = 600.dp),
            transitionSpec = { screenChange(initialState, targetState) }, label = "screen", contentKey = { it.last() },
        ) { shown ->
            val route = shown.last()
            holder.SaveableStateProvider(route) { Screen(route, vm) }
        }
    }
}

/** Tabs fade. Other screens slide in from the right, and back out to the right. */
private fun screenChange(from: List<String>, to: List<String>): ContentTransform {
    val fade = fadeIn(tween(220)) togetherWith fadeOut(tween(120))
    if (from.last() == Route.WELCOME || (Route.isTab(from.last()) && Route.isTab(to.last()))) return fade
    val side = if (to.last() in from) -1 else 1
    return (slideInHorizontally(tween(300)) { side * it / 5 } + fadeIn(tween(220))) togetherWith
        (slideOutHorizontally(tween(300)) { -side * it / 5 } + fadeOut(tween(150)))
}

/** A screen whose data is gone (for example after logging out) stays empty until it has faded away. */
@Composable
private fun Screen(route: String, vm: AppViewModel) {
    val context = LocalContext.current
    val activity = context as Activity
    val user by vm.user.collectAsState()
    val profile by vm.profile.collectAsState()
    val orders by vm.orders.collectAsState()
    val loggedIn = user != null
    val logIn = { vm.go(Route.LOGIN) }
    val help = { WhatsApp.send(context, HELLO) }
    val navBar = @Composable { NavBar(route, vm::tab) }

    when (route) {
        Route.HOME -> HomeScreen(loggedIn, vm::startOrder, { vm.tab(Route.PRODUCTS) }, logIn, help, navBar)
        Route.PRODUCTS -> ProductsScreen(
            loggedIn, vm::startOrder, logIn,
            onAsk = { WhatsApp.send(context, "Hello Aayushi Arts, can you print this: $it") }, navBar,
        )
        Route.ORDERS -> OrdersScreen(
            loggedIn, orders, { vm.go(Route.order(it.id)) }, logIn, { vm.tab(Route.PRODUCTS) }, navBar,
        )
        Route.PROFILE -> ProfileScreen(
            user, profile, logIn,
            onEdit = { vm.go(Route.EDIT_PROFILE) },
            onAddress = { vm.go(Route.address(it)) },
            onOrders = { vm.tab(Route.ORDERS) },
            onHelp = help,
            onAbout = { vm.go(Route.ABOUT) },
            onPrivacy = { vm.go(Route.PRIVACY) },
            onLogOut = vm::logOut,
            onDelete = { vm.go(Route.DELETE) },
            navBar = navBar,
        )
        Route.OPTIONS -> vm.draft?.let {
            OptionsScreen(
                it, loggedIn, vm.uploads, vm::editDraft, vm::back, logIn, vm::continueToDetails,
                vm::addDesigns, vm::cancelUpload, vm::removeDesign,
            )
        }
        Route.DETAILS -> vm.draft?.let {
            DetailsScreen(it, profile?.addresses.orEmpty(), vm::editDraft, vm::back) { vm.go(Route.REVIEW) }
        }
        Route.REVIEW -> vm.draft?.let {
            ReviewScreen(
                it, vm.placing, vm::editDraft, vm::back, { vm.go(Route.OPTIONS) }, { vm.go(Route.DETAILS) }, vm::placeOrder,
            )
        }
        Route.READY -> {
            val id by vm.lastOrderId.collectAsState()
            ReadyScreen(
                id, vm.placedOrder?.takeIf { it.id == id } ?: (orders as? OrdersState.Loaded)?.orders?.find { it.id == id },
                onOrders = { vm.tab(Route.ORDERS) },
                onHome = { vm.tab(Route.HOME) },
            )
        }
        Route.PAYMENT_FAILED, Route.PAYMENT_PENDING -> {
            val id by vm.resultOrder.collectAsState()
            val result by vm.result.collectAsState()
            val paymentId by vm.resultPayment.collectAsState()
            val listed = (orders as? OrdersState.Loaded)?.orders?.find { it.id == id }
            // While saving, the phone already shows the order as paid, but the shop does not have it yet.
            val settled = listed?.takeIf { it.status != OrderStatus.UNPAID && it.status != OrderStatus.CANCELLED && result != PaymentResult.SAVING }
            LaunchedEffect(settled) { settled?.let(vm::paymentSettled) }
            (vm.placedOrder?.takeIf { it.id == id } ?: listed)?.let { order ->
                PaymentResultScreen(
                    result, order, paymentId, vm.placing, vm::back,
                    onPay = { vm.pay(listed ?: order, it) },
                    onOrder = vm::back,
                    onHome = { vm.tab(Route.HOME) },
                )
            }
        }
        Route.LOGIN -> LoginScreen(
            vm.busy, vm.error, vm::back,
            onSend = { vm.requestCode(activity, it, CodePurpose.LOG_IN) },
            onPrivacy = { vm.go(Route.PRIVACY) },
        )
        Route.CODE -> {
            val phone by vm.codePhone.collectAsState()
            val purpose by vm.codePurpose.collectAsState()
            CodeScreen(
                phone, purpose, vm.codesSent, vm.autoCredential != null, vm.busy, vm.error, vm.wrongCode,
                onEdited = vm::codeEdited,
                onBack = vm::back,
                onResend = { vm.requestCode(activity, phone, purpose) },
                onSubmit = vm::submitCode,
            )
        }
        Route.WELCOME -> WelcomeScreen(profile, vm::saveFirstName, vm::welcomeDone)
        Route.EDIT_PROFILE -> {
            val u = user
            val p = profile
            if (u != null && p != null) EditProfileScreen(u, p, vm.busy, vm.error, vm::back) { name, email, phone ->
                vm.saveDetails(activity, name, email, phone)
            }
        }
        Route.DELETE -> user?.let { u ->
            DeleteScreen(u.phone, vm.busy, vm.error, vm::back) {
                vm.requestCode(activity, u.phone, CodePurpose.DELETE_ACCOUNT)
            }
        }
        Route.DELETED -> DeletedScreen { vm.tab(Route.HOME) }
        Route.ABOUT -> AboutScreen(vm::back)
        Route.PRIVACY -> PrivacyScreen(vm::back)
        else -> {
            // A new order takes a moment to come back from the server.
            val order = Route.orderId(route)?.let { id ->
                (orders as? OrdersState.Loaded)?.orders?.find { it.id == id } ?: vm.placedOrder?.takeIf { it.id == id }
            }
            if (order != null) {
                OrderDetailsScreen(
                    order, order.id in vm.mayBePaid, vm.cancelling, vm.placing, vm::back,
                    onPay = { vm.pay(order, it) },
                    onAgain = { vm.orderAgain(order) },
                    onCancel = { vm.cancelOrder(order) },
                )
            }
            Route.addressIndex(route)?.let { i ->
                if (profile != null) AddressScreen(
                    profile?.addresses?.getOrNull(i), vm::back, { vm.saveAddress(i, it) }, { vm.deleteAddress(i) },
                )
            }
        }
    }
}
