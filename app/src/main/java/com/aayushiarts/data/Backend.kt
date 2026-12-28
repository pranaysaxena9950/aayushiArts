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

    /** Deletes the customer's designs, orders, profile and login, in that order. */
    suspend fun deleteAccount(credential: PhoneAuthCredential)
    fun logOut()

    // Saved on the phone at once and sent when there is internet, so these don't wait.
    fun saveName(name: String, onError: () -> Unit)
    fun saveAddresses(addresses: List<Address>, onError: () -> Unit)
    fun placeOrder(order: Order, onError: () -> Unit)

    /** Stops the upload when it is no longer collected. */
    fun uploadDesign(file: PickedFile): Flow<UploadEvent>

    /** Best effort: a file that stays behind is removed with the account. */
    fun deleteDesign(file: DesignFile)
}
