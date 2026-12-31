package com.aayushiarts

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.aayushiarts.ui.theme.AayushiArtsTheme
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always dark icons: the app has light screens even when the phone is in dark mode.
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        Payment.prepare(this)
        setContent {
            AayushiArtsTheme { App(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.backFromPayment()
    }

    // Razorpay calls these two by name.
    override fun onPaymentSuccess(paymentId: String?, data: PaymentData?) {
        if (paymentId.isNullOrEmpty()) vm.notPaid(PaymentResult.CHECKING) else vm.paid(paymentId)
    }

    override fun onPaymentError(code: Int, response: String?, data: PaymentData?) {
        if (BuildConfig.DEBUG) Log.d("AayushiArtsPayment", "code=$code response=$response")
        vm.notPaid(PaymentResult.of(code, response))
    }

    fun onTestPayment(paymentId: String?) =
        if (paymentId != null) vm.paid(paymentId) else vm.notPaid(PaymentResult.NOT_PAID)
}
