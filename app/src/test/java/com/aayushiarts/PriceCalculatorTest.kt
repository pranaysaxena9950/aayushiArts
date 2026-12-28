package com.aayushiarts

import com.aayushiarts.data.Choice
import com.aayushiarts.data.PriceCalculator
import com.aayushiarts.data.Pricing
import com.aayushiarts.data.Product
import com.aayushiarts.data.Slab
import com.aayushiarts.data.Validation
import com.aayushiarts.data.rupees
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceCalculatorTest {
    private val cards = product(Pricing.PerPiece(listOf(Slab(100, 2_00), Slab(500, 1_00)), 2.0))
    private val flex = product(Pricing.PerSqFt(15_00, minSqFt = 6.0, gramsPerSqFt = 30.0))

    private fun product(pricing: Pricing) = Product("x", "x", "", "", pricing, emptyList(), 150_00)

    private fun printing(p: Product, size: Double, vararg c: Choice) =
        PriceCalculator.quote(p, size, c.toList(), needsDesign = false, courier = false).printing

    @Test fun usesSlabRate() {
        assertEquals(200_00, printing(cards, 100.0))
        assertEquals(600_00, printing(cards, 600.0))
    }

    @Test fun smallerOrderNeverCostsMoreThanNextSlab() = assertEquals(500_00, printing(cards, 490.0))

    @Test fun addsOptionPercentages() =
        assertEquals(310_00, printing(cards, 100.0, Choice("a", 40), Choice("b", 15)))

    @Test fun flexUsesAreaWithMinimum() {
        assertEquals(180_00, printing(flex, 12.0))
        assertEquals(90_00, printing(flex, 2.0))
    }

    @Test fun addsDesignAndCourierByWeight() {
        // 600 cards x 2 g = 1200 g = 3 steps of 500 g
        val q = PriceCalculator.quote(cards, 600.0, emptyList(), needsDesign = true, courier = true)
        assertEquals(150_00, q.design)
        assertEquals(140_00, q.delivery)
        assertEquals(890_00, q.beforeGst)
        assertEquals(160_00, q.gst) // 18% is 160.20
        assertEquals(1050_00, q.total)
    }

    @Test fun formatsIndianRupees() {
        assertEquals("₹999", rupees(999_00))
        assertEquals("₹1,000", rupees(1000_00))
        assertEquals("₹1,23,456", rupees(123456_00))
        assertEquals("₹1.50", rupees(1_50))
    }

    @Test fun validatesPhoneAndPin() {
        assertTrue(Validation.phone("9876543210"))
        assertFalse(Validation.phone("+919876543210"))
        assertTrue(Validation.pinCode("110001"))
        assertFalse(Validation.pinCode("010001"))
    }
}
