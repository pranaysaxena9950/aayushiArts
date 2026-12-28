package com.aayushiarts.data

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** All in paise. GST is worked out on everything, and rounded to a full rupee. */
data class Quote(val printing: Long, val design: Long, val delivery: Long, val gstPercent: Int) {
    val beforeGst get() = printing + design + delivery
    val gst get() = (beforeGst * gstPercent / 10_000.0).roundToLong() * 100
    val total get() = beforeGst + gst
}

object PriceCalculator {
    /** [size] is the number of pieces, or the total square feet for area-priced products. */
    fun quote(
        product: Product,
        size: Double,
        choices: List<Choice>,
        needsDesign: Boolean,
        courier: Boolean,
    ): Quote {
        val base = when (val p = product.pricing) {
            is Pricing.PerPiece -> perPiece(p.slabs, size.toInt())
            is Pricing.PerSqFt -> (max(size, p.minSqFt) * p.ratePaise).roundToLong()
        }
        val grams = size * when (val p = product.pricing) {
            is Pricing.PerPiece -> p.gramsPerPiece
            is Pricing.PerSqFt -> p.gramsPerSqFt
        }
        return Quote(
            printing = roundUpToRupee(withExtras(base, choices).toDouble()),
            design = if (needsDesign) product.designFeePaise else 0,
            delivery = if (courier) courierCharge(grams) else 0,
            gstPercent = product.gstPercent,
        )
    }

    /** [paise] with what the chosen options add or take off. */
    fun withExtras(paise: Long, choices: List<Choice>): Long =
        (paise * (100 + choices.sumOf { it.extraPercent }) / 100.0).roundToLong()

    /** Never charges more than the next slab would cost, so 490 cards can't cost more than 500. */
    private fun perPiece(slabs: List<Slab>, qty: Int): Long {
        val index = slabs.indexOfLast { qty >= it.minQty }.coerceAtLeast(0)
        val price = qty * slabs[index].ratePaise
        val next = slabs.getOrNull(index + 1) ?: return price
        return min(price, next.minQty * next.ratePaise)
    }

    private fun courierCharge(grams: Double): Long {
        val steps = ceil(grams / ShopInfo.COURIER_STEP_GRAMS).toLong().coerceAtLeast(1)
        return ShopInfo.COURIER_FIRST_STEP + (steps - 1) * ShopInfo.COURIER_NEXT_STEP
    }

    private fun roundUpToRupee(paise: Double): Long = ceil(paise.roundToLong() / 100.0).toLong() * 100
}

/** Indian digit grouping, e.g. 123456 -> 1,23,456 */
fun grouped(number: Long): String {
    val whole = number.toString()
    val head = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return if (head.isEmpty()) whole else head + "," + whole.takeLast(3)
}

/** Formats paise in rupees, e.g. 12345600 -> ₹1,23,456 */
fun rupees(paise: Long): String {
    val rest = paise % 100
    return "₹" + grouped(paise / 100) + if (rest == 0L) "" else ".%02d".format(java.util.Locale.ROOT, rest)
}
