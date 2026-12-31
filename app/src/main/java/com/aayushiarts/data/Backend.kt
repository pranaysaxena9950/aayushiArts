package com.aayushiarts.data

import android.app.Activity
import com.google.firebase.auth.PhoneAuthCredential
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

sealed interface CodeEvent {
    /** The SMS is on its way. [id] is needed later to check the code. */
    data class Sent(val id: String) : CodeEvent

    /** The phone proved the number by itself, so nothing has to be typed. */
    data class Verified(val credential: PhoneAuthCredential) : CodeEvent
}

/** A problem that can be shown to the customer as it is. */
class UserMessage(message: String, cause: Throwable? = null) : Exception(message, cause) {
    var wrongCode = false
}

/** Login and storage. Every failure is thrown as a [UserMessage]. */
interface Backend {
    /** Null while nobody is logged in. */
    val user: StateFlow<User?>

    fun profile(uid: String): Flow<Profile>
    fun orders(uid: String): Flow<List<Order>>

    /** Keep collecting while the code screen is open: a [CodeEvent.Verified] can come after the SMS. */
    fun sendCode(activity: Activity, phone: String): Flow<CodeEvent>

    suspend fun logIn(credential: PhoneAuthCredential)
    suspend fun changePhone(credential: PhoneAuthCredential)

    /** Deletes the customer's designs, orders, details and login. Only the customer number stays, as DELETED. */
    suspend fun deleteAccount(credential: PhoneAuthCredential)
    fun logOut()

    // Saved on the phone at once and sent when there is internet, so these don't wait.
    /** The first name makes the account ACTIVE. */
    fun saveName(name: String, onError: () -> Unit)
    fun saveEmail(email: String, onError: () -> Unit)
    fun saveAddresses(addresses: List<Address>, onError: () -> Unit)

    /**
     * Saves the order before it is paid, so that a payment always belongs to an order.
     * Returns only when the shop has it, so this needs internet.
     * Trying again with the same order number never makes a second order.
     */
    suspend fun placeOrder(order: Order)

    /** Another way to pay, for an order that is not paid yet. */
    suspend fun changePayment(order: Order, method: PayMethod)

    /**
     * Marks an order as paid and placed. Without internet it is kept on the phone and sent later,
     * so the payment is not lost, but this fails to tell the customer.
     */
    suspend fun savePayment(orderId: String, paymentId: String)

    /** Waits until everything kept on the phone was sent, however long the phone has no internet. */
    suspend fun waitUntilSent()

    /**
     * Needs internet, because the shop may just have confirmed the order.
     * Fails when the status is no longer the one in [order], which is what the customer agreed to.
     */
    suspend fun cancelOrder(order: Order)

    /** Stops the upload when it is no longer collected. */
    fun uploadDesign(file: PickedFile): Flow<UploadEvent>

    /** Best effort: a file that stays behind is removed with the account. */
    fun deleteDesign(file: DesignFile)
}
