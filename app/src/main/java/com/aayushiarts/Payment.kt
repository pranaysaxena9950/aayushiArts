package com.aayushiarts

import android.content.Context
import com.aayushiarts.data.COUNTRY_CODE
import com.aayushiarts.data.Order
import com.aayushiarts.data.ShopInfo
import com.aayushiarts.data.testPayment
import com.razorpay.Checkout
import org.json.JSONArray
import org.json.JSONObject

/** The Razorpay payment page. Its result comes back in [MainActivity]. */
object Payment {
    private val KEY = BuildConfig.RAZORPAY_KEY_ID
    val isSetUp get() = KEY.isNotEmpty()

    /** Loads the payment page early, so that it opens faster. */
    fun prepare(context: Context) {
        if (isSetUp) Checkout.preload(context.applicationContext)
    }

    /** Razorpay remembers the last customer on this phone. */
    fun forgetCustomer(context: Context) = Checkout.clearUserData(context)

    fun open(activity: MainActivity, order: Order) {
        if (!isSetUp) {
            if (!testPayment(activity, activity::onTestPayment)) activity.onPaymentError(PaymentResult.NOT_SET_UP_CODE, null, null)
            return
        }
        // TESTING ONLY. Real payments also need "order_id" from our server, or Razorpay refunds them.
        val options = JSONObject()
            .put("name", ShopInfo.NAME)
            .put("description", "${order.title}, ${order.id}")
            .put("currency", "INR")
            .put("amount", order.payNow)
            .put("prefill", JSONObject().put("name", order.name).put("email", order.email).put("contact", COUNTRY_CODE + order.phone))
            .put("notes", JSONObject().put("order", order.id))
            .put("config", paymentMethods())
            .put("theme", JSONObject().put("color", "#CC4E00"))
            // A refused payment comes straight back to our own page, which offers to try again.
            .put("retry", JSONObject().put("enabled", false))
        Checkout().apply { setKeyID(KEY) }.open(activity, options)
    }

    /** UPI, cards and net banking. Leaves out wallets, pay later and EMI. */
    private fun paymentMethods(): JSONObject {
        val methods = JSONArray(listOf("upi", "card", "netbanking").map { JSONObject().put("method", it) })
        val block = JSONObject().put("name", "Pay by UPI, card or net banking").put("instruments", methods)
        return JSONObject().put(
            "display",
            JSONObject()
                .put("blocks", JSONObject().put("main", block))
                .put("sequence", JSONArray(listOf("block.main")))
                .put("preferences", JSONObject().put("show_default_blocks", false)),
        )
    }
}
