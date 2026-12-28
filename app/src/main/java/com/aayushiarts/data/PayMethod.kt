package com.aayushiarts.data

import kotlin.math.ceil

/** How the customer pays. [key] is stored in the order. */
enum class PayMethod(val key: String) {
    /** Everything now. */
    FULL("full"),

    /** A part now, and the rest in cash on delivery or pickup. */
    COD("cod");

    /** What has to be paid online now, in paise. The part for cash on delivery is rounded up to a full rupee. */
    fun payNow(total: Long): Long = when (this) {
        FULL -> total
        COD -> ceil(total * ShopInfo.COD_ADVANCE_PERCENT / 10_000.0).toLong() * 100
    }

    companion object {
        /** Null for orders from before online payment. */
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}
