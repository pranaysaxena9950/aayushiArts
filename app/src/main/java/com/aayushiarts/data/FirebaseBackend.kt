package com.aayushiarts.data

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.delay
import android.app.Activity
import android.net.Uri
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageReference
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.launch
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "FirebaseBackend"
private const val DELETE_TIMEOUT_MS = 30_000L
private const val ORDER_TIMEOUT_MS = 20_000L
private const val FIRST_USER_ID = 2027001L

// The same words are in firestore.rules.
private const val UNPAID = "unpaid"
private const val PLACED = "placed"
private const val CANCELLED = "cancelled"

/** How long an upload keeps trying after the internet is gone. */
private const val UPLOAD_RETRY_MS = 60_000L

/**
 * Firestore layout (who may read and write is in firestore.rules):
 * - accounts/{uid}: userId and status of the account behind a login
 * - users/{userId}: id, name, email, phone, addresses, status
 * - orders/{order number}: one order, with the customer's userId and uid
 * - counters/users: the last userId that was given out
 *
 * Designs are files in Cloud Storage, under designs/{uid}/ (see storage.rules).
 */
class FirebaseBackend(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val storage: FirebaseStorage,
) : Backend {
    private val _user = MutableStateFlow(auth.currentUser?.toUser())
    override val user: StateFlow<User?> = _user

    /** Lets "Send again" really send a second SMS to the same number. */
    private var resend: Pair<String, PhoneAuthProvider.ForceResendingToken>? = null

    /** The account of the login that is open now, once it is known. */
    @Volatile private var account: Account? = null
    private val opening = Mutex()

    /** Orders that already got their userId, so a refused one is not sent again and again. */
    private val linked = mutableSetOf<String>()

    init {
        storage.maxUploadRetryTimeMillis = UPLOAD_RETRY_MS
        storage.maxOperationRetryTimeMillis = DELETE_TIMEOUT_MS
        auth.addAuthStateListener { _user.value = it.currentUser?.toUser() }
    }

    override fun profile(uid: String): Flow<Profile> = flow {
        val userId = openAccountPatiently(uid).userId
        emitAll(combine(changes(accountDoc(uid)), changes(userDoc(userId))) { account, user ->
            val status = AccountStatus.of(account.getString("status"))
            this@FirebaseBackend.account = Account(uid, userId, status)
            user.toProfile(userId, status)
        })
    }

    private fun changes(doc: DocumentReference): Flow<DocumentSnapshot> = callbackFlow {
        val listener = doc.addSnapshotListener { found, error ->
            if (error != null) close(error)
            else if (found != null && found.exists()) trySend(found)
        }
        awaitClose { listener.remove() }
    }

    /** Keeps trying: the phone may have no internet, or somebody else took the same customer number first. */
    private suspend fun openAccountPatiently(uid: String): Account {
        var wait = 500L
        while (true) {
            try {
                return openAccount(uid)
            } catch (e: FirebaseException) {
                Log.w(TAG, "Account not opened yet", e)
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(60_000L)
        }
    }

    /** Finds the account of this login. The first time, it is made and gets the next customer number. */
    private suspend fun openAccount(uid: String): Account = opening.withLock {
        account?.takeIf { it.uid == uid }?.let { return it }
        val known = try {
            accountDoc(uid).get(Source.CACHE).await().takeIf { it.exists() }
        } catch (_: FirebaseFirestoreException) {
            null // Not on this phone yet.
        }
        val found = known?.toAccount() ?: createAccount(uid)
        account = found
        found
    }

    private suspend fun createAccount(uid: String): Account {
        val phone = requireUser().toUser().phone
        // Customers from before the customer numbers have their details under the uid, and an email only in orders.
        val email = ordersOf(uid).get(Source.SERVER).await().documents.mapNotNull { it.toOrder() }
            .sortedByDescending { it.createdAt }.firstOrNull { it.email.isNotEmpty() }?.email.orEmpty()
        val counter = db.collection("counters").document("users")
        val before = db.collection("users").document(uid)
        // When somebody else takes the number at the same moment, the rules refuse this and the next try gets a new one.
        return db.runTransaction { change ->
            val existing = change.get(accountDoc(uid))
            if (existing.exists()) return@runTransaction existing.toAccount()
            val id = (change.get(counter).getLong("last") ?: (FIRST_USER_ID - 1)) + 1
            val old = change.get(before)
            val name = old.getString("name").orEmpty()
            val status = if (name.isBlank()) AccountStatus.CREATED else AccountStatus.ACTIVE
            change.set(counter, mapOf("last" to id))
            change.set(accountDoc(uid), mapOf("userId" to id, "status" to status.name, "createdAt" to FieldValue.serverTimestamp()))
            change.set(
                userDoc(id),
                mapOf(
                    "id" to id, "uid" to uid, "name" to name, "email" to email, "phone" to phone,
                    "addresses" to (old.get("addresses") ?: emptyList<Any>()), "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (old.exists()) change.delete(before)
            Account(uid, id, status)
        }.await()
    }

    override fun orders(uid: String): Flow<List<Order>> = callbackFlow {
        val listener = ordersOf(uid).addSnapshotListener(MetadataChanges.INCLUDE) { result, error ->
            if (error != null) close(error)
            else if (result != null && !(result.isEmpty && result.metadata.isFromCache)) {
                if (!result.metadata.isFromCache) launch { linkOldOrders(uid, result.documents) }
                trySend(result.documents.mapNotNull { it.toOrder() }.sortedByDescending { it.createdAt })
            }
        }
        awaitClose { listener.remove() }
    }

    /** Orders from before the customer numbers have no userId. */
    private suspend fun linkOldOrders(uid: String, orders: List<DocumentSnapshot>) {
        val old = orders.filter { !it.contains("userId") && it.id !in linked }
        if (old.isEmpty()) return
        val userId = openAccountPatiently(uid).userId
        for (order in old) if (linked.add(order.id)) {
            order.reference.update("userId", userId).addOnFailureListener { Log.w(TAG, "Order not linked", it) }
        }
    }

    override fun sendCode(activity: Activity, phone: String): Flow<CodeEvent> = callbackFlow {
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                resend = phone to token
                trySend(CodeEvent.Sent(id))
            }

            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                trySend(CodeEvent.Verified(credential))
            }

            override fun onVerificationFailed(e: FirebaseException) {
                close(readable(e, "We could not send the code. Please try again."))
            }
        }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(COUNTRY_CODE + phone)
            .setTimeout(60, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        resend?.let { (number, token) -> if (number == phone) options.setForceResendingToken(token) }
        PhoneAuthProvider.verifyPhoneNumber(options.build())
        awaitClose()
    }

    override suspend fun logIn(credential: PhoneAuthCredential) {
        attempt("We could not log you in. Please try again.") { auth.signInWithCredential(credential).await() }
    }

    override suspend fun changePhone(credential: PhoneAuthCredential) {
        attempt("We could not change your number. Please try again.") {
            val user = requireUser()
            user.updatePhoneNumber(credential).await()
            _user.value = user.toUser()
            // The rules compare the number with the login, so the login on this phone must be new too.
            user.getIdToken(true).await()
            userDoc(openAccount(user.uid).userId).update("phone", user.toUser().phone).await()
        }
    }

    override suspend fun deleteAccount(credential: PhoneAuthCredential) {
        attempt("We could not delete your account. Please try again.") {
            val user = requireUser()
            user.reauthenticate(credential).await()
            // The login goes last: without it we may no longer touch the data.
            withTimeout(DELETE_TIMEOUT_MS) {
                val account = openAccount(user.uid)
                // Already DELETED means that only the login was left behind by an earlier try.
                if (accountDoc(user.uid).get(Source.SERVER).await().toAccount().status != AccountStatus.DELETED) {
                    deleteDesignsOf(user.uid)
                    val orders = ordersOf(user.uid).get(Source.SERVER).await().documents
                    orders.map { it.reference }.chunked(400).forEach { part ->
                        db.batch().apply { part.forEach(::delete) }.commit().await()
                    }
                    val status = AccountStatus.DELETED.name
                    db.batch()
                        .update(accountDoc(user.uid), "status", status)
                        .update(
                            userDoc(account.userId), "status", status, "name", "", "email", "", "phone", "",
                            "addresses", emptyList<Any>(),
                        )
                        .commit().await()
                }
                user.delete().await()
            }
            account = null
            _user.value = null
        }
    }

    override fun logOut() {
        account = null
        auth.signOut()
    }

    override fun saveName(name: String, onError: () -> Unit) {
        val now = account
        if (now == null || now.status != AccountStatus.CREATED) return saveUser(mapOf("name" to name), onError)
        val active = AccountStatus.ACTIVE.name
        db.batch()
            .update(accountDoc(now.uid), "status", active)
            .update(userDoc(now.userId), "name", name, "status", active)
            .commit().reportTo(onError)
    }

    override fun saveEmail(email: String, onError: () -> Unit) = saveUser(mapOf("email" to email), onError)

    override fun saveAddresses(addresses: List<Address>, onError: () -> Unit) = saveUser(
        mapOf("addresses" to addresses.map {
            mapOf("label" to it.label, "line" to it.line, "city" to it.city, "pin" to it.pin, "state" to it.state)
        }), onError
    )

    private fun saveUser(fields: Map<String, Any>, onError: () -> Unit) {
        val userId = account?.userId ?: return onError()
        userDoc(userId).update(fields).reportTo(onError)
    }

    override suspend fun placeOrder(order: Order) {
        attempt("We could not place your order. Please try again.") {
            val doc = db.collection("orders").document(order.id)
            val uid = requireUser().uid
            withTimeout(ORDER_TIMEOUT_MS) {
                val fields = order.toMap(uid, openAccount(uid).userId)
                try {
                    // A normal write would wait on the phone without internet. A transaction fails, so we can say so.
                    db.runTransaction<Void?> { it.set(doc, fields); null }.await()
                } catch (e: FirebaseFirestoreException) {
                    // An order can't be written twice. Refused can mean that an earlier try did arrive.
                    if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED || !isSaved(doc)) throw e
                }
            }
        }
    }

    private suspend fun isSaved(doc: DocumentReference) = try {
        doc.get(Source.SERVER).await().exists()
    } catch (e: FirebaseFirestoreException) {
        false // An order that does not exist can't be read either.
    }

    override suspend fun changePayment(order: Order, method: PayMethod) {
        attempt("We could not change the payment. Please try again.") {
            val doc = db.collection("orders").document(order.id)
            withTimeout(ORDER_TIMEOUT_MS) {
                db.runTransaction<Void?> {
                    it.update(doc, "payMethod", method.key, "payNowPaise", method.payNow(order.quote.total))
                    null
                }.await()
            }
        }
    }

    override suspend fun savePayment(orderId: String, paymentId: String) {
        attempt("You paid, but we could not save it. Please write down this payment number: $paymentId") {
            try {
                withTimeout(ORDER_TIMEOUT_MS) {
                    // A normal write and not a transaction: it stays on the phone until there is internet.
                    db.collection("orders").document(orderId).update(
                        "status", PLACED, "paymentId", paymentId, "paidAt", FieldValue.serverTimestamp(),
                    ).await()
                }
            } catch (e: TimeoutCancellationException) {
                throw UserMessage("You paid. We will save it as soon as you have internet. Payment number: $paymentId", e)
            }
        }
    }

    override suspend fun waitUntilSent() {
        db.waitForPendingWrites().await()
    }

    override suspend fun cancelOrder(order: Order) {
        attempt("We could not cancel your order. Check your internet and try again.") {
            val doc = db.collection("orders").document(order.id)
            val done = withTimeout(ORDER_TIMEOUT_MS) {
                db.runTransaction { change ->
                    val status = change.get(doc).getString("status")
                    val same = OrderStatus.of(status) == order.status
                    if (same) {
                        change.update(doc, "status", CANCELLED, "cancelledFrom", status ?: PLACED)
                    }
                    same
                }.await()
            }
            if (!done) throw UserMessage("The status of this order has just changed. Please look at it again.")
        }
    }

    override fun uploadDesign(file: PickedFile): Flow<UploadEvent> = callbackFlow {
        val uid = requireUser().uid
        val name = DesignRules.storedName(file.name)
        val target = designsOf(uid).child(UUID.randomUUID().toString()).child(name)
        val task = target.putFile(file.uri, storageMetadata {
            contentType = "application/octet-stream"
            contentDisposition = "attachment; filename=\"$name\""
        })
        task.addOnProgressListener {
            if (it.totalByteCount > 0) trySend(UploadEvent.Progress((it.bytesTransferred * 100 / it.totalByteCount).toInt()))
        }
        launch {
            try {
                task.await()
                val url = target.downloadUrl.await().toString()
                trySend(UploadEvent.Done(DesignFile(file.name.takeLast(100), url)))
                close()
            } catch (e: FirebaseException) {
                Log.w(TAG, "Upload failed", e)
                close(UserMessage("The upload did not work. Remove it and try again, or choose Design it for me.", e))
            }
        }
        // Does nothing when the upload is already done.
        awaitClose { task.cancel() }
    }

    override fun deleteDesign(file: DesignFile) {
        // The last part of the link is the whole path, designs/{uid}/{random}/{file name}.
        val path = Uri.parse(file.url).lastPathSegment ?: return
        storage.reference.child(path).delete().addOnFailureListener { Log.w(TAG, "Design not deleted", it) }
    }

    private suspend fun deleteDesignsOf(uid: String) {
        try {
            for (folder in designsOf(uid).listAll().await().prefixes) {
                folder.listAll().await().items.forEach { it.delete().await() }
            }
        } catch (e: StorageException) {
            // Storage is not switched on for this project, so there are no files.
            if (e.httpResultCode != 404 && e.httpResultCode != 402) throw e
        }
    }

    private fun designsOf(uid: String): StorageReference = storage.reference.child("designs").child(uid)

    private fun accountDoc(uid: String) = db.collection("accounts").document(uid)

    private fun userDoc(userId: Long) = db.collection("users").document(userId.toString())

    private fun ordersOf(uid: String) = db.collection("orders").whereEqualTo("uid", uid)

    private fun requireUser(): FirebaseUser = auth.currentUser ?: throw UserMessage("Please log in again.")
}

/** What accounts/{uid} says. */
private class Account(val uid: String, val userId: Long, val status: AccountStatus)

private fun DocumentSnapshot.toAccount() = Account(id, getLong("userId") ?: 0, AccountStatus.of(getString("status")))

private fun FirebaseUser.toUser() = User(uid, phoneNumber.orEmpty().removePrefix(COUNTRY_CODE))

private fun Task<Void>.reportTo(onError: () -> Unit) {
    addOnFailureListener {
        Log.e(TAG, "Saving failed", it)
        onError()
    }
}

private suspend fun attempt(fallback: String, block: suspend () -> Unit) {
    try {
        block()
    } catch (e: UserMessage) {
        throw e
    } catch (e: TimeoutCancellationException) {
        throw UserMessage(NO_INTERNET, e)
    } catch (e: FirebaseException) {
        throw readable(e, fallback)
    }
}

private const val NO_INTERNET = "No internet. Check your connection and try again."

private fun readable(e: FirebaseException, fallback: String): UserMessage {
    Log.w(TAG, "Firebase refused", e)
    val expired = (e as? FirebaseAuthException)?.errorCode == "ERROR_SESSION_EXPIRED"
    val wrongCode = (e as? FirebaseAuthException)?.errorCode == "ERROR_INVALID_VERIFICATION_CODE"
    val text = when {
        expired -> "That code is too old. Please send a new one."
        wrongCode -> "That code is not right. Check the SMS and try again."
        e is FirebaseNetworkException -> NO_INTERNET
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE -> NO_INTERNET
        e is FirebaseTooManyRequestsException -> "Too many tries. Please wait a while and try again."
        e is FirebaseAuthUserCollisionException -> "This number already has another account."
        e is FirebaseAuthRecentLoginRequiredException -> "Please log out, log in again, and then retry."
        e is FirebaseAuthInvalidUserException -> "This account can't be used. Please message us on WhatsApp."
        e is FirebaseAuthInvalidCredentialsException -> "Check the mobile number and try again."
        else -> fallback
    }
    return UserMessage(text, e).apply { this.wrongCode = expired || wrongCode }
}

private fun DocumentSnapshot.toProfile(userId: Long, status: AccountStatus) = Profile(
    id = userId,
    name = getString("name").orEmpty(),
    email = getString("email").orEmpty(),
    status = status,
    addresses = maps("addresses").map {
        Address(it.text("label"), it.text("line"), it.text("city"), it.text("pin"), it.text("state"))
    },
)

private fun Order.toMap(uid: String, userId: Long): Map<String, Any> = mapOf(
    "uid" to uid,
    "userId" to userId,
    "productId" to productId,
    "title" to title,
    "sizeText" to sizeText,
    "pieces" to pieces,
    "width" to width,
    "height" to height,
    "specs" to specs.map { mapOf("name" to it.first, "value" to it.second) },
    "needsDesign" to needsDesign,
    "designFiles" to designFiles.map { mapOf("name" to it.name, "url" to it.url) },
    "courier" to courier,
    "printingPaise" to printingPaise,
    "designPaise" to designPaise,
    "deliveryPaise" to deliveryPaise,
    "gstPercent" to gstPercent,
    "name" to name,
    "phone" to phone,
    "email" to email,
    "address" to address,
    "notes" to notes,
    "createdAt" to FieldValue.serverTimestamp(),
    "status" to UNPAID,
    "payMethod" to (payMethod ?: PayMethod.FULL).key,
    "payNowPaise" to payNow,
)

/** Null when the document is not a usable order, so one bad entry can't break the list. */
private fun DocumentSnapshot.toOrder(): Order? {
    return Order(
        id = id,
        productId = getString("productId") ?: return null,
        title = getString("title") ?: return null,
        sizeText = getString("sizeText").orEmpty(),
        pieces = getLong("pieces")?.toInt() ?: return null,
        width = getString("width").orEmpty(),
        height = getString("height").orEmpty(),
        specs = maps("specs").map { it.text("name") to it.text("value") },
        needsDesign = getBoolean("needsDesign") ?: false,
        designFiles = maps("designFiles").map { DesignFile(it.text("name"), it.text("url")) },
        courier = getBoolean("courier") ?: false,
        printingPaise = getLong("printingPaise") ?: 0,
        designPaise = getLong("designPaise") ?: 0,
        deliveryPaise = getLong("deliveryPaise") ?: 0,
        gstPercent = getLong("gstPercent")?.toInt() ?: 0,
        name = getString("name").orEmpty(),
        phone = getString("phone").orEmpty(),
        email = getString("email").orEmpty(),
        address = getString("address").orEmpty(),
        notes = getString("notes").orEmpty(),
        createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0,
        status = OrderStatus.of(getString("status")),
        payMethod = PayMethod.of(getString("payMethod")),
        payNow = getLong("payNowPaise") ?: 0,
        paymentId = getString("paymentId").orEmpty(),
        cancelledFrom = getString("cancelledFrom")?.let(OrderStatus::of),
    )
}

private fun DocumentSnapshot.maps(field: String): List<Map<*, *>> =
    (get(field) as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()

private fun Map<*, *>.text(key: String) = this[key] as? String ?: ""
