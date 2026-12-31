package com.aayushiarts

import com.razorpay.Checkout
import org.json.JSONException
import org.json.JSONObject

/** How a payment ended when the order is not placed. */
enum class PaymentResult {
    /** The bank or Razorpay refused it. */
    FAILED,
    NO_INTERNET,
    NOT_SET_UP,

    /** The customer closed the payment page without paying. */
    NOT_PAID,

    /** The customer closed the page after the payment had started, for example at the bank. */
    STOPPED,

    /** Nobody told the app how it ended, so the money may be gone. The customer must not simply pay again. */
    CHECKING,

    /** Paid, but the order could not be marked as paid yet. */
    SAVING;

    val failed get() = this == FAILED || this == NO_INTERNET || this == NOT_SET_UP

    /** Money may have been taken. */
    val mayBePaid get() = this == CHECKING || this == SAVING

    companion object {
        const val NOT_SET_UP_CODE = -100

        /** [response] is what Razorpay says about it, mostly JSON. */
        fun of(code: Int, response: String?): PaymentResult {
            val error = try {
                JSONObject(response.orEmpty()).let { it.optJSONObject("error") ?: it }
            } catch (_: JSONException) {
                JSONObject()
            }
            val attempted = error.optJSONObject("metadata")?.optString("payment_id").orEmpty().startsWith("pay_")
            return when {
                code == NOT_SET_UP_CODE -> NOT_SET_UP
                // The connection was lost after the payment had started.
                code == Checkout.NETWORK_ERROR -> if (attempted) CHECKING else NO_INTERNET
                error.optString("reason") in setOf("payment_timed_out", "payment_pending") -> CHECKING
                // Closing the page after a refused payment also comes here, and then it says why it was refused.
                code == Checkout.PAYMENT_CANCELED ->
                    when {
                        !attempted -> NOT_PAID
                        error.optString("reason") in setOf("", "payment_cancelled", "payment_error") -> STOPPED
                        else -> FAILED
                    }
                else -> FAILED
            }
        }
    }
}
