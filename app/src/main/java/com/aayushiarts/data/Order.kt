package com.aayushiarts.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One order request, exactly as the customer sent it. */
data class Order(
    val id: String,
    val productId: String,
    val title: String,
    val sizeText: String,
    val pieces: Int,
    /** In feet, only for products priced by area. */
    val width: String,
    val height: String,
    /** Option name to chosen value, e.g. "Finish" to "Matte". */
    val specs: List<Pair<String, String>>,
    val needsDesign: Boolean,
    val designFiles: List<DesignFile>,
    val courier: Boolean,
    val printingPaise: Long,
    val designPaise: Long,
    val deliveryPaise: Long,
    /** 0 for orders from before GST was added. */
    val gstPercent: Int,
    val name: String,
    val phone: String,
    /** Where the design is sent for approval. Blank for orders from before it was asked. */
    val email: String,
    /** Blank when the customer picks up from the shop. */
    val address: String,
    val notes: String,
    val createdAt: Long,
    val status: OrderStatus = OrderStatus.UNPAID,
    /** Null for orders from before online payment. */
    val payMethod: PayMethod? = null,
    /** What is paid online, in paise. The rest is paid on delivery. */
    val payNow: Long = 0,
    /** The Razorpay payment number. Blank until it is paid. */
    val paymentId: String = "",
    /** How far the order was when the customer cancelled it. Null when the shop cancelled it. */
    val cancelledFrom: OrderStatus? = null,
) {
    val canCancel get() = status != OrderStatus.DELIVERED && status != OrderStatus.CANCELLED

    val payLater get() = quote.total - payNow

    val quote get() = Quote(printingPaise, designPaise, deliveryPaise, gstPercent)

    val designText
        get() = when {
            needsDesign -> "Design it for me"
            designFiles.isEmpty() -> "I have a design"
            designFiles.size == 1 -> "1 file uploaded"
            else -> "${designFiles.size} files uploaded"
        }

    companion object {
        // No 0/O or 1/I, so the number is easy to read out on a call.
        private const val LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        /** The random end keeps two customers ordering at the same moment apart. */
        fun newId(now: Date = Date()): String =
            "AA-" + SimpleDateFormat("yyMMdd", Locale.ROOT).format(now) + "-" +
                List(5) { LETTERS.random() }.joinToString("")
    }
}
