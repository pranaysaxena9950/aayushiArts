package com.aayushiarts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.aayushiarts.data.ShopInfo

object WhatsApp {
    // Normal WhatsApp and WhatsApp Business. Also listed under <queries> in the manifest.
    private val PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    private fun installed(context: Context) =
        PACKAGES.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    fun isInstalled(context: Context) = installed(context) != null

    /** Opens the chat with the shop, with [text] already typed. */
    fun send(context: Context, text: String) {
        val app = installed(context) ?: return get(context)
        val link = Uri.parse("https://wa.me/${ShopInfo.WHATSAPP_NUMBER}").buildUpon()
            .appendQueryParameter("text", text).build()
        open(context, Intent(Intent.ACTION_VIEW, link).setPackage(app))
    }

    /** Opens the Play Store page of WhatsApp. */
    private fun get(context: Context) {
        val page = "https://play.google.com/store/apps/details?id=${PACKAGES[0]}"
        open(context, Intent(Intent.ACTION_VIEW, Uri.parse(page)))
    }

    private fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Please install WhatsApp to message us", Toast.LENGTH_LONG).show()
        }
    }
}
