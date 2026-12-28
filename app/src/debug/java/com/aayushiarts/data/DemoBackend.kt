package com.aayushiarts.data

import android.app.Activity
import com.google.firebase.auth.PhoneAuthCredential
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

const val DEMO_CODE = "123456"

/** Used only in debug builds while google-services.json is missing. Forgets everything when the app closes. */
class DemoBackend : Backend {
    override val user = MutableStateFlow<User?>(null)
    private val profile = MutableStateFlow(Profile())
    private val orders = MutableStateFlow(emptyList<Order>())
    private var phone = ""

    override fun profile(uid: String): Flow<Profile> = profile
    override fun orders(uid: String): Flow<List<Order>> = orders

    override fun sendCode(activity: Activity, phone: String): Flow<CodeEvent> = flow {
        delay(600)
        this@DemoBackend.phone = phone
        emit(CodeEvent.Sent("demo"))
        awaitCancellation()
    }

    override suspend fun logIn(credential: PhoneAuthCredential) {
        check(credential)
        user.value = User("demo", phone)
    }

    override suspend fun changePhone(credential: PhoneAuthCredential) = logIn(credential)

    override suspend fun deleteAccount(credential: PhoneAuthCredential) {
        check(credential)
        orders.value = emptyList()
        profile.value = Profile()
        logOut()
    }

    override fun logOut() {
        user.value = null
    }

    override fun saveName(name: String, onError: () -> Unit) {
        profile.value = profile.value.copy(name = name)
    }

    override fun saveAddresses(addresses: List<Address>, onError: () -> Unit) {
        profile.value = profile.value.copy(addresses = addresses)
    }

    override fun placeOrder(order: Order, onError: () -> Unit) {
        orders.value = listOf(order) + orders.value
    }

    override fun uploadDesign(file: PickedFile): Flow<UploadEvent> = flow {
        for (percent in 0..100 step 20) {
            emit(UploadEvent.Progress(percent))
            delay(200)
        }
        emit(UploadEvent.Done(DesignFile(file.name, "https://example.com/demo")))
    }

    override fun deleteDesign(file: DesignFile) = Unit

    private suspend fun check(credential: PhoneAuthCredential) {
        delay(400)
        if (credential.smsCode != DEMO_CODE) {
            throw UserMessage("That code is not right. Check the SMS and try again.").apply { wrongCode = true }
        }
    }
}
