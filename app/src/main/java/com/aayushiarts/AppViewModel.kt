package com.aayushiarts

import com.aayushiarts.data.AccountStatus
import android.content.Context
import com.aayushiarts.data.OrderStatus
import com.aayushiarts.data.PayMethod
import android.app.Activity
import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.aayushiarts.data.Address
import com.aayushiarts.data.CodeEvent
import com.aayushiarts.data.DesignFile
import com.aayushiarts.data.DesignRules
import com.aayushiarts.data.Draft
import com.aayushiarts.data.Order
import com.aayushiarts.data.PickedFile
import com.aayushiarts.data.Product
import com.aayushiarts.data.Profile
import com.aayushiarts.data.UploadEvent
import com.aayushiarts.data.User
import com.aayushiarts.data.UserMessage
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Screen names used in [AppViewModel.stack]. */
object Route {
    const val HOME = "home"
    const val PRODUCTS = "products"
    const val ORDERS = "orders"
    const val PROFILE = "profile"
    const val OPTIONS = "options"
    const val DETAILS = "details"
    const val REVIEW = "review"
    const val READY = "ready"
    const val PAYMENT_FAILED = "paymentFailed"
    const val PAYMENT_PENDING = "paymentPending"
    const val LOGIN = "login"
    const val CODE = "code"
    const val WELCOME = "welcome"
    const val EDIT_PROFILE = "editProfile"
    const val DELETE = "delete"
    const val DELETED = "deleted"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
    private const val ORDER = "order/"
    private const val ADDRESS = "address/"

    fun order(id: String) = ORDER + id
    fun orderId(route: String) = route.takeIf { it.startsWith(ORDER) }?.removePrefix(ORDER)

    /** [index] is the saved address to change, or -1 for a new one. */
    fun address(index: Int) = ADDRESS + index
    fun addressIndex(route: String) = route.takeIf { it.startsWith(ADDRESS) }?.removePrefix(ADDRESS)?.toIntOrNull()

    fun isTab(route: String) = route in setOf(HOME, PRODUCTS, ORDERS, PROFILE)

    /** These show prices or personal details, so they close when the customer is logged out. */
    fun needsLogin(route: String) = route in setOf(WELCOME, DETAILS, REVIEW, READY, PAYMENT_FAILED, PAYMENT_PENDING, EDIT_PROFILE, DELETE) ||
        route.startsWith(ORDER) || route.startsWith(ADDRESS)
}

/** Why a code was sent. */
enum class CodePurpose { LOG_IN, CHANGE_PHONE, DELETE_ACCOUNT }

sealed interface OrdersState {
    data object Loading : OrdersState
    data object Failed : OrdersState
    data class Loaded(val orders: List<Order>) : OrdersState
}

/** A design on its way. It moves to the draft when it is done. */
data class Upload(val id: Long, val name: String, val percent: Int = 0, val error: String? = null)

/** Holds everything that must survive rotation and Android closing the app in the background. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val backend = (app as AayushiArtsApp).backend

    val stack: StateFlow<List<String>> = saved.getStateFlow(STACK, arrayListOf(Route.HOME))
    val splashDone: StateFlow<Boolean> = saved.getStateFlow(SPLASH_DONE, false)
    val codePhone: StateFlow<String> = saved.getStateFlow(CODE_PHONE, "")
    val codePurpose: StateFlow<CodePurpose> = saved.getStateFlow(CODE_PURPOSE, CodePurpose.LOG_IN)
    val lastOrderId: StateFlow<String> = saved.getStateFlow(LAST_ORDER, "")

    /** For the failed and the pending payment page. */
    val result: StateFlow<PaymentResult> = saved.getStateFlow(RESULT, PaymentResult.NOT_PAID)
    val resultOrder: StateFlow<String> = saved.getStateFlow(RESULT_ORDER, "")
    val resultPayment: StateFlow<String> = saved.getStateFlow(RESULT_PAYMENT, "")

    private val payments = app.getSharedPreferences("payments", Context.MODE_PRIVATE)

    /** Orders that say unpaid, although money may have been taken for them. */
    var mayBePaid by mutableStateOf(payments.getStringSet(MAY_BE_PAID, null).orEmpty().toSet())
        private set

    /** The order being filled in. Not a flow: text boxes lose letters when their text comes back late. */
    var draft by mutableStateOf(saved.get<Draft>(DRAFT))
        private set

    private val _uploads = mutableStateListOf<Upload>()
    val uploads: List<Upload> get() = _uploads
    val uploading get() = _uploads.any { it.error == null }
    private val uploadJobs = mutableMapOf<Long, Job>()
    private var lastUpload = 0L

    val user: StateFlow<User?> = backend.user

    /** Null while loading or logged out. */
    val profile: StateFlow<Profile?> = user.flatMapLatest { user ->
        if (user == null) flowOf(null)
        else flow<Profile?> {
            emit(null)
            emitAll(backend.profile(user.uid))
        }.catch { Log.e(TAG, "Profile did not load", it) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val orders: StateFlow<OrdersState> = user.flatMapLatest { user ->
        if (user == null) flowOf(OrdersState.Loading)
        else flow {
            emit(OrdersState.Loading)
            emitAll(backend.orders(user.uid).map { OrdersState.Loaded(it) })
        }.catch {
            Log.e(TAG, "Orders did not load", it)
            emit(OrdersState.Failed)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OrdersState.Loading)

    /** A login, code or delete step is running. */
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var wrongCode by mutableStateOf(false)
        private set

    /** Goes up with every SMS, so the screen can restart its countdown. */
    var codesSent by mutableStateOf(0)
        private set

    /** Set when the phone checked the number by itself. */
    var autoCredential by mutableStateOf<PhoneAuthCredential?>(null)
        private set

    /** Short message for a toast. */
    var notice by mutableStateOf<String?>(null)

    private var codeJob: Job? = null
    private var finishing = false

    init {
        viewModelScope.launch {
            user.collect { if (it == null) closePrivateScreens() }
        }
        viewModelScope.launch {
            profile.collect {
                // While the customer deletes the account, the login must stay open until the end.
                if (it?.status == AccountStatus.DELETED && !finishing) {
                    logOut()
                    notice = "This account is closed. Please message us on WhatsApp."
                }
            }
        }
    }

    // ---- moving between screens

    fun splashFinished() = saved.set(SPLASH_DONE, true)

    fun go(route: String) {
        clearError()
        val now = stack.value
        setStack(if (route in now) now.take(now.indexOf(route) + 1) else now + route)
    }

    fun tab(route: String) {
        clearError()
        setStack(if (route == Route.HOME) listOf(route) else listOf(Route.HOME, route))
    }

    fun back() {
        // Logging in, deleting or placing an order can't be stopped half way.
        if (finishing || placing || confirming) return
        clearError()
        stopCode()
        if (stack.value.size > 1) setStack(stack.value.dropLast(1))
    }

    private fun setStack(routes: List<String>) = saved.set(STACK, ArrayList(routes))

    private fun closePrivateScreens() {
        val now = stack.value
        val firstPrivate = now.indexOfFirst(Route::needsLogin)
        if (firstPrivate >= 0) setStack(now.take(firstPrivate).ifEmpty { listOf(Route.HOME) })
    }

    private fun clearError() {
        error = null
        wrongCode = false
    }

    // ---- ordering

    fun startOrder(product: Product) {
        dropDesigns()
        setDraft(Draft.of(product))
        go(Route.OPTIONS)
    }

    fun orderAgain(order: Order) {
        val again = Draft.again(order)
        if (again == null) {
            notice = "We no longer print this product"
            return
        }
        dropDesigns()
        setDraft(again)
        go(Route.OPTIONS)
    }

    fun editDraft(change: Draft.() -> Draft) {
        setDraft(draft?.change() ?: return)
    }

    @JvmName("storeDraft") // "setDraft" is already taken by the property.
    private fun setDraft(value: Draft?) {
        if (value != draft) saved.remove<String>(ORDER_ID)
        draft = value
        saved[DRAFT] = value
    }

    fun addDesigns(uris: List<Uri>) {
        val draft = draft ?: return
        val room = DesignRules.MAX_FILES - draft.designFiles.size - _uploads.count { it.error == null }
        if (uris.size > room) notice = "You can add up to ${DesignRules.MAX_FILES} files"
        for (uri in uris.take(room.coerceAtLeast(0))) {
            val file = PickedFile.of(getApplication(), uri)
            val id = ++lastUpload
            val problem = DesignRules.problem(file.name, file.size)
            _uploads += Upload(id, file.name, error = problem)
            if (problem == null) uploadJobs[id] = viewModelScope.launch { upload(id, file) }
        }
    }

    private suspend fun upload(id: Long, file: PickedFile) {
        fun change(edit: Upload.() -> Upload) {
            val i = _uploads.indexOfFirst { it.id == id }
            if (i >= 0) _uploads[i] = _uploads[i].edit()
        }
        try {
            backend.uploadDesign(file).collect { event ->
                when (event) {
                    is UploadEvent.Progress -> change { copy(percent = event.percent) }
                    is UploadEvent.Done -> {
                        _uploads.removeAll { it.id == id }
                        editDraft { copy(designFiles = designFiles + event.file) }
                    }
                }
            }
        } catch (e: UserMessage) {
            change { copy(error = e.message) }
        }
    }

    /** Stops the upload, or takes a failed one off the list. */
    fun cancelUpload(id: Long) {
        uploadJobs.remove(id)?.cancel()
        _uploads.removeAll { it.id == id }
    }

    fun removeDesign(file: DesignFile) {
        editDraft { copy(designFiles = designFiles - file) }
        deleteUnused(listOf(file))
    }

    /** For when the order being filled in is thrown away. */
    private fun dropDesigns() {
        uploads.map { it.id }.forEach(::cancelUpload)
        deleteUnused(draft?.designFiles.orEmpty())
    }

    /** "Order again" uses the files of an earlier order, which must stay. */
    private fun deleteUnused(files: List<DesignFile>) {
        val placed = (orders.value as? OrdersState.Loaded)?.orders ?: return
        val used = placed.flatMap { it.designFiles }.toSet()
        files.filter { it !in used }.forEach(backend::deleteDesign)
    }

    /** The email address of the newest order, so it is typed only once. */
    private val lastEmail
        get() = (orders.value as? OrdersState.Loaded)?.orders?.firstOrNull { it.email.isNotEmpty() }?.email.orEmpty()

    /** Opens step 2 with the saved name, number and address already filled in. */
    fun continueToDetails() {
        val user = user.value ?: return go(Route.LOGIN)
        val profile = profile.value
        editDraft {
            val filled = copy(
                name = name.ifEmpty { profile?.name.orEmpty() },
                phone = phone.ifEmpty { user.phone },
                email = email.ifEmpty { profile?.email.orEmpty() }.ifEmpty { lastEmail },
            )
            val address = profile?.addresses?.firstOrNull()
            if (address != null && line.isEmpty() && city.isEmpty() && pin.isEmpty() && state.isEmpty()) {
                filled.with(address)
            } else filled
        }
        go(Route.DETAILS)
    }

    var cancelling by mutableStateOf(false)
        private set

    fun cancelOrder(order: Order) {
        if (cancelling) return
        cancelling = true
        viewModelScope.launch {
            try {
                backend.cancelOrder(order)
            } catch (e: UserMessage) {
                notice = e.message
            } finally {
                cancelling = false
            }
        }
    }

    /** The order is being saved, or another way to pay. */
    var placing by mutableStateOf(false)
        private set

    /** Paid, and being marked as placed. */
    var confirming by mutableStateOf(false)
        private set

    /** An order whose payment page must be opened now. */
    var toPay by mutableStateOf<Order?>(null)
        private set

    /** For the thank you page, which opens a moment before the order is back from the server. */
    var placedOrder by mutableStateOf<Order?>(null)
        private set

    /** Saves the order as not paid yet, and opens the payment page. */
    fun placeOrder() {
        val draft = draft ?: return
        if (placing || user.value == null || !draft.hasDesign || (uploading && !draft.needsDesign)) return
        // The number is kept until something in the order changes, so pressing again can't order twice.
        val id = saved[ORDER_ID] ?: Order.newId().also { saved[ORDER_ID] = it }
        val order = draft.toOrder(id, System.currentTimeMillis()) ?: return
        placing = true
        viewModelScope.launch {
            try {
                backend.placeOrder(order)
                orderSaved(order, draft)
                startPayment(order)
            } catch (e: UserMessage) {
                notice = e.message
            } finally {
                placing = false
            }
        }
    }

    private fun orderSaved(order: Order, draft: Draft) {
        // The first order fills an empty profile, so nothing has to be typed next time.
        val profile = profile.value
        if (profile != null && profile.name.isEmpty()) backend.saveName(order.name, ::saveFailed)
        if (profile != null && profile.email.isEmpty()) backend.saveEmail(order.email, ::saveFailed)
        if (profile != null && profile.addresses.isEmpty() && draft.courier) {
            backend.saveAddresses(listOf(draft.address), ::saveFailed)
        }
        uploads.map { it.id }.forEach(::cancelUpload)
        setDraft(null)
        // Without a payment the customer stays on the page of the order, and can pay there later.
        setStack(listOf(Route.HOME, Route.ORDERS, Route.order(order.id)))
    }

    /** For an order that was saved before, but not paid. */
    fun pay(order: Order, method: PayMethod) {
        if (placing || confirming || order.status != OrderStatus.UNPAID) return
        placing = true
        viewModelScope.launch {
            try {
                if (method != order.payMethod) backend.changePayment(order, method)
                startPayment(order.copy(payMethod = method, payNow = method.payNow(order.quote.total)))
            } catch (e: UserMessage) {
                notice = e.message
            } finally {
                placing = false
            }
        }
    }

    private fun startPayment(order: Order) {
        placedOrder = order
        toPay = order
    }

    fun paymentOpened() {
        // Kept on the phone, because the app can be closed while the payment page is open.
        toPay?.let { payments.edit().putString(PAYING, it.id).commit() }
        toPay = null
    }

    /** The order whose payment page was open. It has a result only once. */
    private fun takePaying(): String? = payments.getString(PAYING, null)?.also { payments.edit().remove(PAYING).commit() }

    /** The app is in front again. Without a result by now, nobody knows how the payment ended. */
    fun backFromPayment() {
        if (payments.getString(PAYING, null) == null) return
        viewModelScope.launch {
            delay(RESULT_WAIT_MS) // The result comes at about the same moment.
            if (user.value != null) notPaid(PaymentResult.CHECKING)
        }
    }

    fun notPaid(result: PaymentResult) {
        showResult(takePaying() ?: return, result)
    }

    private fun showResult(id: String, result: PaymentResult, paymentId: String = "") {
        setMayBePaid(id, result.mayBePaid)
        saved[RESULT_ORDER] = id
        saved[RESULT] = result
        saved[RESULT_PAYMENT] = paymentId
        val page = if (result.failed) Route.PAYMENT_FAILED else Route.PAYMENT_PENDING
        setStack(listOf(Route.HOME, Route.ORDERS, Route.order(id), page))
    }

    private fun setMayBePaid(id: String, yes: Boolean) {
        mayBePaid = if (yes) mayBePaid + id else mayBePaid - id
        payments.edit().putStringSet(MAY_BE_PAID, mayBePaid).apply()
    }

    /** The order on the failed or pending page turned out to be paid. */
    fun paymentSettled(order: Order) {
        setMayBePaid(order.id, false)
        placedOrder = order
        saved[LAST_ORDER] = order.id
        setStack(listOf(Route.HOME, Route.READY))
    }

    fun paid(paymentId: String) {
        val id = takePaying() ?: return
        confirming = true
        viewModelScope.launch {
            try {
                coroutineScope {
                    // Long enough to see the animation once.
                    launch { delay(PLACING_MS) }
                    backend.savePayment(id, paymentId)
                }
                placedOrder = placedOrder?.takeIf { it.id == id }?.copy(status = OrderStatus.PLACED, paymentId = paymentId)
                setMayBePaid(id, false)
                saved[LAST_ORDER] = id
                setStack(listOf(Route.HOME, Route.READY))
            } catch (e: UserMessage) {
                Log.w(TAG, "Payment not saved yet", e)
                showResult(id, PaymentResult.SAVING, paymentId)
                confirming = false
                finishSaving(id)
            } finally {
                confirming = false
            }
        }
    }

    /** Opens the thank-you page as soon as the payment was sent, if the customer is still waiting for it. */
    private suspend fun finishSaving(id: String) {
        backend.waitUntilSent()
        // When the server refuses the payment, the order goes back to unpaid and the page stays.
        delay(RESULT_WAIT_MS)
        val order = (orders.value as? OrdersState.Loaded)?.orders?.find { it.id == id } ?: return
        if (order.status == OrderStatus.UNPAID) return
        setMayBePaid(id, false)
        if (stack.value.last() == Route.PAYMENT_PENDING && resultOrder.value == id) paymentSettled(order)
    }

    // ---- profile

    fun saveFirstName(name: String) = backend.saveName(name, ::saveFailed)

    /** Goes on to where the customer was before logging in. */
    fun welcomeDone() = setStack(stack.value - Route.WELCOME)

    fun saveDetails(activity: Activity, name: String, email: String, phone: String) {
        val user = user.value ?: return
        if (name != profile.value?.name) backend.saveName(name, ::saveFailed)
        if (email != profile.value?.email) backend.saveEmail(email, ::saveFailed)
        if (phone == user.phone) back() else requestCode(activity, phone, CodePurpose.CHANGE_PHONE)
    }

    fun saveAddress(index: Int, address: Address) {
        val old = profile.value?.addresses ?: return
        backend.saveAddresses(
            if (index in old.indices) old.toMutableList().also { it[index] = address } else old + address,
            ::saveFailed,
        )
        back()
    }

    fun deleteAddress(index: Int) {
        val old = profile.value?.addresses ?: return
        backend.saveAddresses(old.filterIndexed { i, _ -> i != index }, ::saveFailed)
        back()
    }

    private fun saveFailed() {
        notice = "Your details were not saved. Please try again."
    }

    fun logOut() {
        dropDesigns()
        setDraft(null)
        backend.logOut()
        Payment.forgetCustomer(getApplication())
        setStack(listOf(Route.HOME))
    }

    // ---- SMS code

    fun requestCode(activity: Activity, phone: String, purpose: CodePurpose) {
        if (busy) return
        stopCode()
        clearError()
        saved[CODE_PHONE] = phone
        saved[CODE_PURPOSE] = purpose
        busy = true
        codeJob = viewModelScope.launch {
            try {
                backend.sendCode(activity, phone).collect { event ->
                    when (event) {
                        is CodeEvent.Sent -> {
                            busy = false
                            saved[CODE_ID] = event.id
                            codesSent++
                            go(Route.CODE)
                        }
                        is CodeEvent.Verified -> {
                            busy = false
                            autoCredential = event.credential
                            // Deleting always needs the customer to press the button.
                            if (purpose == CodePurpose.DELETE_ACCOUNT) go(Route.CODE) else finish(event.credential)
                        }
                    }
                }
            } catch (e: UserMessage) {
                busy = false
                error = e.message
            }
        }
    }

    fun submitCode(code: String) {
        val credential = autoCredential
            ?: PhoneAuthProvider.getCredential(saved.get<String>(CODE_ID) ?: return, code)
        finish(credential)
    }

    fun codeEdited() = clearError()

    private fun finish(credential: PhoneAuthCredential) {
        if (busy) return
        clearError()
        busy = true
        finishing = true
        // Not part of codeJob, which stopCode() cancels.
        viewModelScope.launch {
            try {
                when (codePurpose.value) {
                    CodePurpose.LOG_IN -> {
                        backend.logIn(credential)
                        setStack(stack.value - setOf(Route.LOGIN, Route.CODE) + Route.WELCOME)
                    }
                    CodePurpose.CHANGE_PHONE -> {
                        backend.changePhone(credential)
                        setStack(stack.value - setOf(Route.EDIT_PROFILE, Route.CODE))
                        notice = "Mobile number changed"
                    }
                    CodePurpose.DELETE_ACCOUNT -> {
                        backend.deleteAccount(credential)
                        setDraft(null)
                        setStack(listOf(Route.HOME, Route.DELETED))
                    }
                }
                stopCode()
            } catch (e: UserMessage) {
                // A code works only once, so an automatic one can't be tried again.
                autoCredential = null
                error = e.message
                wrongCode = e.wrongCode
            } finally {
                finishing = false
                busy = false
            }
        }
    }

    private fun stopCode() {
        codeJob?.cancel()
        codeJob = null
        autoCredential = null
        busy = false
    }

    private companion object {
        const val TAG = "AppViewModel"
        const val STACK = "stack"
        const val SPLASH_DONE = "splashDone"
        const val DRAFT = "draft"
        const val CODE_PHONE = "codePhone"
        const val CODE_PURPOSE = "codePurpose"
        const val CODE_ID = "codeId"
        const val LAST_ORDER = "lastOrder"
        const val PLACING_MS = 2000L
        const val PAYING = "paying"
        const val MAY_BE_PAID = "mayBePaid"
        const val RESULT = "paymentResult"
        const val RESULT_ORDER = "paymentResultOrder"
        const val RESULT_PAYMENT = "paymentResultNumber"
        const val RESULT_WAIT_MS = 1500L
        const val ORDER_ID = "orderId"
    }
}

fun Draft.with(address: Address) =
    copy(line = address.line, city = address.city, pin = address.pin, state = address.state)
