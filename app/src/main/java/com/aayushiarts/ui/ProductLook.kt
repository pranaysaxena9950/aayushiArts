package com.aayushiarts.ui

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.aayushiarts.R
import com.aayushiarts.data.Pricing
import com.aayushiarts.data.Product
import com.aayushiarts.data.rupees
import com.aayushiarts.ui.theme.Amber
import com.aayushiarts.ui.theme.Leaf
import com.aayushiarts.ui.theme.Lilac
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Rose
import com.aayushiarts.ui.theme.Sky

/** Picture and background colour of a product. */
class ProductLook(@DrawableRes val art: Int, val tint: Color)

fun lookOf(productId: String) = when (productId) {
    "visiting_card" -> ProductLook(R.drawable.art_visiting, Mist)
    "marriage_card" -> ProductLook(R.drawable.art_marriage, Rose)
    "flex" -> ProductLook(R.drawable.art_flex, Amber)
    "id_card" -> ProductLook(R.drawable.art_id, Sky)
    "tshirt" -> ProductLook(R.drawable.art_tshirt, Sky)
    "mug" -> ProductLook(R.drawable.art_mug, Rose)
    "corporate_gift" -> ProductLook(R.drawable.art_gift, Lilac)
    "diary" -> ProductLook(R.drawable.art_diary, Amber)
    "calendar" -> ProductLook(R.drawable.art_calendar, Rose)
    "sticker" -> ProductLook(R.drawable.art_sticker, Mist)
    "bill_book" -> ProductLook(R.drawable.art_billbook, Amber)
    else -> ProductLook(R.drawable.art_pamphlet, Leaf)
}

/** Only for logged-in customers. */
fun startingPrice(product: Product): String = when (val p = product.pricing) {
    is Pricing.PerPiece -> "From ${rupees(p.slabs.minOf { it.ratePaise })} each"
    is Pricing.PerSqFt -> "From ${rupees(p.ratePaise)} per sq ft"
}
