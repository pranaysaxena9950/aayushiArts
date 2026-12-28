package com.aayushiarts.data

/**
 * How far an order is. The shop types it in the Firebase console, in the field "status" of the order.
 * Only the start of the word counts, so "Confirmed", "confirmed" and "confirm" are all fine.
 */
enum class OrderStatus(private val start: String) {
    /** Saved, but the customer has not paid yet. The app changes it to placed after the payment. */
    UNPAID("unpaid"),
    PLACED("placed"), CONFIRMED("confirm"), SHIPPED("ship"), DELIVERED("deliver"), CANCELLED("cancel");

    /** An order that is picked up from the shop is never shipped. */
    fun label(courier: Boolean) = when (this) {
        UNPAID -> "Payment pending"
        PLACED -> "Order placed"
        CONFIRMED -> "Confirmed"
        SHIPPED -> if (courier) "Shipped" else "Ready for pickup"
        DELIVERED -> if (courier) "Delivered" else "Picked up"
        CANCELLED -> "Cancelled"
    }

    companion object {
        /** The steps of an order that is not cancelled. */
        val STEPS = listOf(PLACED, CONFIRMED, SHIPPED, DELIVERED)

        /** Orders from before there was a status have none. */
        fun of(text: String?): OrderStatus {
            val clean = text.orEmpty().trim().lowercase()
            return entries.firstOrNull { clean.startsWith(it.start) } ?: PLACED
        }
    }
}
