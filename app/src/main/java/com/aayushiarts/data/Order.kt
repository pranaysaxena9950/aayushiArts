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
    /** Blank when the customer picks up from the shop. */
    val address: String,
    val notes: String,
    val createdAt: Long,
) {
    val quote get() = Quote(printingPaise, designPaise, deliveryPaise, gstPercent)

    val designText
        get() = when {
            needsDesign -> "Design it for me"
            designFiles.isEmpty() -> "I have a design"
            designFiles.size == 1 -> "1 file uploaded"
            else -> "${designFiles.size} files uploaded"
        }

    /** The text sent on WhatsApp. */
    fun message(): String = buildList {
        add("*New order $id*")
        add("$title: $sizeText")
        specs.forEach { (name, value) -> add("$name: $value") }
        if (designFiles.isEmpty()) {
            add("Design: " + if (needsDesign) "Please design it for me" else "I will send my design")
        } else {
            add("Design files:")
            designFiles.forEach { add("${it.name}: ${it.url}") }
        }
        add("")
        add("Printing: ${rupees(printingPaise)}")
        if (needsDesign) add("Design: ${rupees(designPaise)}")
        if (courier) add("Courier: ${rupees(deliveryPaise)}")
        if (quote.gst > 0) add("GST $gstPercent%: ${rupees(quote.gst)}")
        add("*Estimated total: ${rupees(quote.total)}*")
        add("")
        add("Name: $name")
        add("Mobile: ${showPhone(phone)}")
        add(if (courier) "Deliver to: $address" else "Pick up from shop")
        if (notes.isNotBlank()) add("Notes: $notes")
    }.joinToString("\n")

    companion object {
        // No 0/O or 1/I, so the number is easy to read out on a call.
        private const val LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        /** The random end keeps two customers ordering at the same moment apart. */
        fun newId(now: Date = Date()): String =
            "AA-" + SimpleDateFormat("yyMMdd", Locale.ROOT).format(now) + "-" +
                List(5) { LETTERS.random() }.joinToString("")
    }
}
