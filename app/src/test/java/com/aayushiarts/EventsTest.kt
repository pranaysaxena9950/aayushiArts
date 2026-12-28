package com.aayushiarts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EventsTest {
    /** Google Analytics silently drops events with other names. */
    private val allowed = Regex("aayushiarts_[a-z0-9_]{1,28}")

    @Test fun clickNamesAreAccepted() {
        assertEquals("aayushiarts_click_log_in", Click.LOG_IN.eventName)
        Click.entries.forEach { assertTrue(it.eventName, allowed.matches(it.eventName)) }
    }

    @Test fun pageNamesHaveNoCustomerData() {
        assertEquals("order_details", Events.pageName(Route.order("AA-1234")))
        assertEquals("address", Events.pageName(Route.address(-1)))
        assertEquals("edit_profile", Events.pageName(Route.EDIT_PROFILE))
    }
}
