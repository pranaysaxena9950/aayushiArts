package com.aayushiarts

import android.os.Bundle
import android.util.Log
import com.google.firebase.analytics.FirebaseAnalytics

/** Everything that can be tapped. The event name is made from it: LOG_IN is sent as aayushiarts_click_log_in. */
enum class Click {
    // Moving around
    BACK, PHONE_BACK, TAB_HOME, TAB_PRODUCTS, TAB_ORDERS, TAB_PROFILE, BACK_TO_HOME,
    // Home and products
    HOME_SLIDE, HOME_PRODUCT, MORE_PRODUCTS, PRODUCT, SEE_ALL_PRODUCTS, CLEAR_SEARCH, ASK_ON_WHATSAPP, HELP,
    // Ordering
    QUANTITY, OPTION, DESIGN, UPLOAD_DESIGN, REMOVE_DESIGN, DELIVERY, PRICE_DETAILS, LOG_IN_TO_SEE_PRICE, CONTINUE, SAVED_ADDRESS, REVIEW_ORDER,
    CHANGE_OPTIONS, CHANGE_DETAILS, PAY_METHOD, PLACE_ORDER,
    // My orders
    MY_ORDERS, ORDER, SEE_ORDER, PAY_NOW, PAY_LATER, ORDER_AGAIN, CANCEL_ORDER, CONFIRM_CANCEL_ORDER, KEEP_ORDER,
    // Logging in
    LOG_IN, SEND_CODE, SEND_NEW_CODE, CONFIRM_LOG_IN, CONFIRM_NEW_NUMBER, CHANGE_NUMBER, SAVE_NAME, SKIP_NAME,
    // Profile
    ADD_DETAILS, EDIT_DETAILS, SAVE_DETAILS, ADD_ADDRESS, EDIT_ADDRESS, ADDRESS_LABEL, SAVE_ADDRESS, DELETE_ADDRESS,
    ABOUT, PRIVACY, LOG_OUT, DELETE_ACCOUNT, DELETE_SEND_CODE, CONFIRM_DELETE, KEEP_ACCOUNT;

    val eventName = "${Events.PREFIX}click_${name.lowercase()}"
}

/**
 * Tells Google Analytics which pages are opened and what is tapped.
 * Never put anything typed by the customer in an event: no names, numbers, addresses, notes, searches or file names.
 */
object Events {
    const val PREFIX = "aayushiarts_"
    private const val TAG = "AayushiArtsEvents"

    private var analytics: FirebaseAnalytics? = null
    private var page = ""

    /** Not called for demo and test builds, so those send nothing. */
    fun start(analytics: FirebaseAnalytics) {
        this.analytics = analytics
    }

    /** [item] is what the page is about, such as a product id. */
    fun page(route: String, item: String? = null) {
        val name = pageName(route)
        if (name == page) return // The same page again, after turning the phone.
        page = name
        send("${PREFIX}page_$name", item)
    }

    /** [item] says which one, when several things share a name: a product id, a choice. */
    fun click(click: Click, item: String? = null) = send(click.eventName, item)

    /** Leaves out order numbers and the like. */
    fun pageName(route: String) = when {
        Route.orderId(route) != null -> "order_details"
        Route.addressIndex(route) != null -> "address"
        else -> route.replace(Regex("[A-Z]")) { "_" + it.value.lowercase() }
    }

    private fun send(event: String, item: String?) {
        if (BuildConfig.DEBUG) Log.d(TAG, "$event page=$page item=${item ?: "-"}")
        analytics?.logEvent(event, Bundle().apply {
            putString("page", page)
            if (item != null) putString("item", item.take(100))
        })
    }
}
