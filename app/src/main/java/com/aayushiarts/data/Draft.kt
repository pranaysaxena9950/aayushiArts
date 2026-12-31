package com.aayushiarts.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

private const val MAX_PIECES = 100_000
private const val MAX_BANNERS = 1000
private const val MAX_SIDE_FT = 100.0

/** An order being filled in. Kept while the customer logs in or leaves the app for a moment. */
@Parcelize
data class Draft(
    val productId: String,
    /** Position of the chosen quantity tile. */
    val tile: Int = 0,
    /** The "Other" tile is chosen, so [customQty] counts instead of [tile]. */
    val otherQty: Boolean = false,
    /** Typed quantity. Products sold by area have no tiles and always use this. */
    val customQty: String = "",
    val width: String = "4",
    val height: String = "3",
    /** Chosen position in each option group of the product. */
    val picks: List<Int>,
    val needsDesign: Boolean = false,
    /** Kept when the customer switches to "Design it for me", but then not part of the order. */
    val designFiles: List<DesignFile> = emptyList(),
    val courier: Boolean = true,
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val line: String = "",
    val city: String = "",
    val pin: String = "",
    val state: String = "",
    val notes: String = "",
    val payMethod: PayMethod = PayMethod.FULL,
) : Parcelable {

    val product: Product get() = Catalog.find(productId) ?: Catalog.products.first()

    /** The option groups to ask, with their position in [picks]. */
    val groups: List<IndexedValue<OptionGroup>>
        get() {
            val all = product.options.withIndex()
            val chosen = all.map { (i, group) -> group.choices[picks[i]].label }
            return all.filter { (_, group) -> group.onlyIf == null || group.onlyIf in chosen }
        }

    val choices: List<Choice> get() = groups.map { (i, group) -> group.choices[picks[i]] }

    /** What one piece costs at this quantity, with the chosen options, before GST. */
    fun rate(slab: Slab): Long = PriceCalculator.withExtras(slab.ratePaise, choices)

    val pieces: Int
        get() {
            val pricing = product.pricing
            return if (pricing is Pricing.PerPiece && !otherQty) pricing.slabs[tile].minQty
            else customQty.toIntOrNull() ?: 0
        }

    /** Square feet of one piece, or 0 while the size is not usable. */
    val areaSqFt: Double
        get() {
            val w = width.toDoubleOrNull() ?: 0.0
            val h = height.toDoubleOrNull() ?: 0.0
            return if (w > 0 && h > 0 && w <= MAX_SIDE_FT && h <= MAX_SIDE_FT) w * h else 0.0
        }

    val sizeError: String?
        get() = if (product.pricing is Pricing.PerSqFt && areaSqFt == 0.0) "Enter a width and height up to 100 ft" else null

    val qtyError: String?
        get() {
            val (min, max) = when (val p = product.pricing) {
                is Pricing.PerPiece -> p.slabs.first().minQty to MAX_PIECES
                is Pricing.PerSqFt -> 1 to MAX_BANNERS
            }
            return if (pieces in min..max) null
            else "Enter a quantity from ${grouped(min.toLong())} to ${grouped(max.toLong())}"
        }

    val sizeText: String
        get() {
            val count = "$pieces " + if (pieces == 1) "piece" else "pieces"
            return if (product.pricing is Pricing.PerSqFt) "${tidy(width)} x ${tidy(height)} ft, $count" else count
        }

    /** Null until the quantity and size are valid. */
    fun quote(courier: Boolean = this.courier): Quote? {
        if (sizeError != null || qtyError != null) return null
        val size = if (product.pricing is Pricing.PerSqFt) areaSqFt * pieces else pieces.toDouble()
        return PriceCalculator.quote(product, size, choices, needsDesign, courier)
    }

    val addressValid
        get() = line.isNotBlank() && city.isNotBlank() && state.isNotBlank() && Validation.pinCode(pin)

    /** "I have a design" needs at least one uploaded file before the order can be placed. */
    val hasDesign get() = needsDesign || designFiles.isNotEmpty()

    val detailsValid
        get() = name.isNotBlank() && Validation.phone(phone) && Validation.email(email.trim()) && (!courier || addressValid)

    val address get() = Address("Home", line.trim(), city.trim(), pin, state.trim())

    fun toOrder(id: String, now: Long): Order? {
        val quote = quote() ?: return null
        if (!detailsValid) return null
        val byArea = product.pricing is Pricing.PerSqFt
        return Order(
            id = id,
            productId = productId,
            title = product.name,
            sizeText = sizeText,
            pieces = pieces,
            width = if (byArea) tidy(width) else "",
            height = if (byArea) tidy(height) else "",
            specs = groups.map { (i, group) -> group.name to group.choices[picks[i]].label },
            needsDesign = needsDesign,
            designFiles = if (needsDesign) emptyList() else designFiles,
            courier = courier,
            printingPaise = quote.printing,
            designPaise = quote.design,
            deliveryPaise = quote.delivery,
            gstPercent = quote.gstPercent,
            name = name.trim(),
            phone = phone,
            email = email.trim(),
            address = if (courier) address.oneLine else "",
            notes = notes.trim(),
            createdAt = now,
            payMethod = payMethod,
            payNow = payMethod.payNow(quote.total),
        )
    }

    /** "4." and "04" become "4". */
    private fun tidy(feet: String) = (feet.toDoubleOrNull() ?: 0.0).toBigDecimal().stripTrailingZeros().toPlainString()

    companion object {
        fun of(product: Product) = Draft(
            productId = product.id,
            customQty = if (product.pricing is Pricing.PerSqFt) "1" else "",
            picks = product.options.map { 0 },
        )

        /** Same choices as an earlier order. Options that no longer exist go back to the first one. */
        fun again(order: Order): Draft? {
            val product = Catalog.find(order.productId) ?: return null
            val specs = order.specs.toMap()
            val tile = (product.pricing as? Pricing.PerPiece)?.slabs?.indexOfFirst { it.minQty == order.pieces } ?: -1
            return of(product).copy(
                tile = tile.coerceAtLeast(0),
                otherQty = product.pricing is Pricing.PerPiece && tile < 0,
                customQty = if (tile >= 0) "" else order.pieces.toString(),
                width = order.width,
                height = order.height,
                picks = product.options.map { g ->
                    g.choices.indexOfFirst { it.label == specs[g.name] }.coerceAtLeast(0)
                },
                needsDesign = order.needsDesign,
                designFiles = order.designFiles,
                courier = order.courier,
            )
        }
    }
}
