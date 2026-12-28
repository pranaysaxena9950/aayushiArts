package com.aayushiarts

import com.razorpay.Checkout
import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentResultTest {
    private fun response(reason: String, paymentId: String = "") =
        """{"error":{"code":"BAD_REQUEST_ERROR","reason":"$reason","metadata":{"payment_id":"$paymentId"}}}"""

    private fun check(expected: PaymentResult, code: Int, response: String?) =
        assertEquals(expected, PaymentResult.of(code, response))

    @Test fun closingThePageIsNotAFailure() {
        check(PaymentResult.NOT_PAID, Checkout.PAYMENT_CANCELED, null)
        check(PaymentResult.NOT_PAID, Checkout.PAYMENT_CANCELED, "not json")
        check(PaymentResult.NOT_PAID, Checkout.PAYMENT_CANCELED, response("payment_error"))
    }

    @Test fun closingThePageDuringAPayment() {
        check(PaymentResult.STOPPED, Checkout.PAYMENT_CANCELED, response("payment_cancelled", "pay_1"))
        check(PaymentResult.STOPPED, Checkout.PAYMENT_CANCELED, response("payment_error", "pay_1"))
    }

    @Test fun refusedPaymentFails() {
        check(PaymentResult.FAILED, 5, response("payment_failed", "pay_1"))
        check(PaymentResult.FAILED, Checkout.PAYMENT_CANCELED, response("payment_failed", "pay_1"))
        check(PaymentResult.FAILED, Checkout.TLS_ERROR, null)
    }

    @Test fun unknownResultIsChecked() {
        check(PaymentResult.NO_INTERNET, Checkout.NETWORK_ERROR, null)
        check(PaymentResult.CHECKING, Checkout.NETWORK_ERROR, response("", "pay_1"))
        check(PaymentResult.CHECKING, 5, response("payment_timed_out", "pay_1"))
    }
}
