package com.aayushiarts

import com.aayushiarts.data.PayMethod
import com.aayushiarts.data.Catalog
import com.aayushiarts.data.DesignFile
import com.aayushiarts.data.DesignRules
import com.aayushiarts.data.Draft
import com.aayushiarts.data.Order
import com.aayushiarts.data.OrderStatus
import com.aayushiarts.data.Pricing
import com.aayushiarts.data.Validation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftTest {
    private val cards = Draft.of(Catalog.find("visiting_card")!!)
    private val flex = Draft.of(Catalog.find("flex")!!)
    private val filled = cards.copy(
        tile = 1, picks = listOf(1, 1), name = " Riya Sharma ", phone = "9876543210", email = "riya@example.com ",
        line = "12, MG Road", city = "Bengaluru", pin = "560001", state = "Karnataka",
    )

    @Test fun matchesTheExampleInTheDesign() {
        assertEquals(1263_00, filled.quote()!!.beforeGst)
        assertEquals(227_00, filled.quote()!!.gst)
        assertEquals(1490_00, filled.quote()!!.total)
        assertEquals(1332_00, flex.copy(width = "6", height = "4", customQty = "2", picks = listOf(1)).quote()!!.beforeGst)
    }

    @Test fun typedQuantityReplacesTheTile() {
        assertEquals(500, filled.pieces)
        val other = filled.copy(otherQty = true)
        assertEquals(750, other.copy(customQty = "750").pieces)
        assertEquals("Enter a quantity from 100 to 1,00,000", other.copy(customQty = "40").qtyError)
        for (bad in listOf("", "40")) assertNull(bad, other.copy(customQty = bad).quote())
        // Going back to a tile ignores what was typed.
        assertEquals(500, other.copy(customQty = "750", otherQty = false).pieces)
    }

    @Test fun everyProductCanBeOrdered() {
        assertEquals(Catalog.products.size, Catalog.products.map { it.id }.toSet().size)
        for (p in Catalog.products) assertNotNull(p.id, Draft.of(p).quote())
    }

    @Test fun rejectsBadBannerSizes() {
        for (bad in listOf("", ".", "0", "101", "1.2.3")) {
            assertNotNull(bad, flex.copy(width = bad).sizeError)
            assertNull(bad, flex.copy(width = bad).quote())
        }
        assertEquals("4 x 2.5 ft, 1 piece", flex.copy(width = "4.", height = "02.50").sizeText)
    }

    @Test fun needsAnEmailForTheDesign() {
        assertEquals("riya@example.com", filled.toOrder("AA", 0)!!.email)
        for (good in listOf("a@b.in", "riya.s+print@mail.co.in")) assertTrue(good, filled.copy(email = good).detailsValid)
        for (bad in listOf("", "riya", "riya@", "riya@mail", "a b@mail.in", "@mail.in", "a@mail..in", "a@b.in,c@d.in")) {
            assertFalse(bad, filled.copy(email = bad).detailsValid)
        }
    }

    @Test fun ownDesignMustBeUploaded() {
        assertFalse(cards.hasDesign)
        assertTrue(cards.copy(needsDesign = true).hasDesign)
        assertTrue(cards.copy(designFiles = listOf(DesignFile("card.cdr", "https://x/y"))).hasDesign)
    }

    @Test fun cashOnDeliveryPays30PercentNow() {
        val full = filled.toOrder("AA", 0)!!
        assertEquals(1490_00, full.payNow)
        assertEquals(0, full.payLater)
        val cod = filled.copy(payMethod = PayMethod.COD).toOrder("AA", 0)!!
        assertEquals(447_00, cod.payNow)
        assertEquals(1043_00, cod.payLater)
        assertEquals(89_00, PayMethod.COD.payNow(295_00)) // 88.50, rounded up
    }

    @Test fun pickupNeedsNoAddress() {
        val noAddress = filled.copy(line = "", city = "", pin = "", state = "")
        assertFalse(noAddress.detailsValid)
        assertTrue(noAddress.copy(courier = false).detailsValid)
        assertEquals("", noAddress.copy(courier = false).toOrder("AA", 0)!!.address)
    }

    @Test fun uploadedDesignsGoIntoTheOrder() {
        val file = DesignFile("card.cdr", "https://x/y")
        val order = filled.copy(designFiles = listOf(file)).toOrder("AA-1", 0)!!
        assertEquals("1 file uploaded", order.designText)
        assertEquals(listOf(file), Draft.again(order)!!.designFiles)
        assertEquals(emptyList<DesignFile>(), filled.copy(designFiles = listOf(file), needsDesign = true).toOrder("AA-1", 0)!!.designFiles)
    }

    @Test fun readsTheStatusTheShopTyped() {
        val typed = mapOf(
            null to OrderStatus.PLACED, "placed" to OrderStatus.PLACED, "unpaid" to OrderStatus.UNPAID, "Confirmed" to OrderStatus.CONFIRMED,
            " shipped " to OrderStatus.SHIPPED, "DELIVERED" to OrderStatus.DELIVERED, "canceled" to OrderStatus.CANCELLED,
        )
        typed.forEach { (text, status) -> assertEquals(text, status, OrderStatus.of(text)) }
        val order = filled.toOrder("AA-1", 0)!!
        assertEquals(OrderStatus.UNPAID, order.status)
        val can = OrderStatus.entries.filter { order.copy(status = it).canCancel }
        assertEquals(listOf(OrderStatus.UNPAID, OrderStatus.PLACED, OrderStatus.CONFIRMED, OrderStatus.SHIPPED), can)
    }

    @Test fun tileRatesFollowTheOptions() {
        val shirt = Draft.of(Catalog.find("tshirt")!!)
        fun rate(d: Draft) = d.rate((d.product.pricing as Pricing.PerPiece).slabs[0])
        assertEquals(399_00, rate(shirt))
        assertEquals(518_70, rate(shirt.copy(picks = listOf(0, 1, 0, 0)))) // front and back
        assertEquals(478_80, rate(shirt.copy(picks = listOf(0, 0, 0, 4)))) // XXL
        // What a tile promises is what is charged, up to the full rupee.
        for (p in Catalog.products) for (last in listOf(false, true)) {
            val pricing = p.pricing as? Pricing.PerPiece ?: continue
            pricing.slabs.forEachIndexed { i, slab ->
                val d = Draft.of(p).copy(tile = i, picks = p.options.map { if (last) it.choices.lastIndex else 0 })
                val extra = d.quote()!!.printing - d.rate(slab) * slab.minQty
                assertTrue("${p.id} $extra", extra in -slab.minQty..(100L + slab.minQty))
            }
        }
    }

    @Test fun ownTshirtSkipsSizeAndFabric() {
        // Fabric and size were chosen before switching, and must not count.
        val own = Draft.of(Catalog.find("tshirt")!!).copy(
            picks = listOf(1, 1, 2, 4), courier = false, name = "R", phone = "9876543210", email = "r@x.in",
        )
        assertEquals(listOf("T-shirt", "Print"), own.groups.map { it.value.name })
        assertEquals(280_00, own.quote()!!.printing) // 399 - 60% + 30%
        assertEquals(listOf("T-shirt", "Print"), own.toOrder("AA-1", 0)!!.specs.map { it.first })
        assertEquals(own.quote(), Draft.again(own.toOrder("AA-1", 0)!!)!!.quote())
    }

    @Test fun checksDesignFiles() {
        for (ok in listOf("Card Final.CDR", "a.b.pdf", "x.jpeg")) assertNull(ok, DesignRules.problem(ok, 10))
        for (bad in listOf("virus.apk", "noending", "movie.mp4")) assertNotNull(bad, DesignRules.problem(bad, 10))
        assertNotNull(DesignRules.problem("a.cdr", 51L * 1024 * 1024))
        assertNotNull(DesignRules.problem("a.cdr", 0))
        assertNull(DesignRules.problem("a.cdr", -1))
        assertEquals("Card_Final_2.cdr", DesignRules.storedName("Card Final (2).CDR"))
        assertEquals("design.cdr", DesignRules.storedName("कार्ड.cdr"))
    }

    @Test fun orderAgainKeepsTheChoices() {
        val again = Draft.again(filled.toOrder("AA-1", 0)!!)!!
        assertEquals(filled.quote(), again.quote())
        val odd = filled.copy(otherQty = true, customQty = "750")
        assertEquals(750, Draft.again(odd.toOrder("AA-1", 0)!!)!!.pieces)
        val banner = flex.copy(width = "6", customQty = "2", courier = false, name = "R", phone = "9876543210", email = "r@x.in")
        assertEquals(banner.sizeText, Draft.again(banner.toOrder("AA-1", 0)!!)!!.sizeText)
    }

    @Test fun orderNumbersFitTheDatabaseRule() =
        repeat(200) { assertTrue(Regex("AA-\\d{6}-[A-Z0-9]{5}").matches(Order.newId())) }

    @Test fun cleansTypedAndPastedNumbers() {
        for (typed in listOf("9876543210", "+91 98765 43210", "919876543210", "09876543210", "98765432109")) {
            assertEquals(typed, "9876543210", Validation.cleanPhone(typed))
        }
        // Numbers that really start with 91, also when one digit too many is typed.
        assertEquals("9123456780", Validation.cleanPhone("9123456780"))
        assertEquals("9123456780", Validation.cleanPhone("91234567801"))
    }

    @Test fun searchFindsProducts() {
        fun ids(q: String) = Catalog.search(q).map { it.id }
        assertEquals(listOf("visiting_card", "marriage_card", "id_card"), ids("card"))
        assertEquals(listOf("flex"), ids("Banners"))
        assertEquals(listOf("marriage_card"), ids("wedding cards "))
        assertEquals(emptyList<String>(), ids("umbrella"))
        for ((typed, id) in listOf("T-shirt" to "tshirt", "tshirts" to "tshirt", "mugs" to "mug", "diaries" to "diary", "corporate gift" to "corporate_gift")) {
            assertTrue(typed, id in ids(typed))
        }
        assertEquals(12, ids("  ").size)
    }
}
