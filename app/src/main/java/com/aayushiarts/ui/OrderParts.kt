package com.aayushiarts.ui

import com.aayushiarts.data.ShopInfo
import com.aayushiarts.data.PayMethod
import com.aayushiarts.data.OrderStatus
import com.aayushiarts.data.Order
import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aayushiarts.Click
import com.aayushiarts.Events
import com.aayushiarts.R
import com.aayushiarts.Upload
import com.aayushiarts.data.DesignFile
import com.aayushiarts.data.DesignRules
import com.aayushiarts.data.Draft
import com.aayushiarts.data.Quote
import com.aayushiarts.data.rupees
import com.aayushiarts.ui.theme.AppType
import com.aayushiarts.ui.theme.Brand
import com.aayushiarts.ui.theme.ErrorRed
import com.aayushiarts.ui.theme.Ink
import com.aayushiarts.ui.theme.Line
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Muted
import com.aayushiarts.ui.theme.Paper
import com.aayushiarts.ui.theme.Surface

// Parts of the options screen: the total with its price details, and uploading a design.

/** Pay everything now, or a part now and the rest in cash. */
@Composable
fun PaymentChoice(total: Long, courier: Boolean, method: PayMethod, onChange: (PayMethod) -> Unit) = Section("Payment") {
    OptionRow(
        "Pay now", Click.PAY_METHOD, "${rupees(total)} by UPI, card or net banking",
        R.drawable.ic_rupee, method == PayMethod.FULL,
    ) { onChange(PayMethod.FULL) }
    val now = PayMethod.COD.payNow(total)
    OptionRow(
        if (courier) "Cash on delivery" else "Cash at pickup", Click.PAY_METHOD,
        "${ShopInfo.COD_ADVANCE_PERCENT}% now, ${rupees(now)}. ${rupees(total - now)} ${if (courier) "on delivery" else "at pickup"}.",
        if (courier) R.drawable.ic_truck else R.drawable.ic_store, method == PayMethod.COD,
    ) { onChange(PayMethod.COD) }
}

/** What is paid and what is left. Empty for orders without an online payment. */
@Composable
fun PaidRows(order: Order) {
    if (order.payMethod == null || order.paymentId.isEmpty()) return
    ValueRow("Paid online", rupees(order.payNow))
    if (order.payLater > 0 && order.status != OrderStatus.CANCELLED) {
        val done = order.status == OrderStatus.DELIVERED
        ValueRow(
            when {
                done -> "Paid in cash"
                order.courier -> "Pay on delivery"
                else -> "Pay at pickup"
            },
            rupees(order.payLater),
        )
    }
}

/** The total next to Continue. The arrow shows that a tap opens the price details. */
@Composable
fun TotalButton(quote: Quote?, onClick: () -> Unit) {
    val focus = LocalFocusManager.current
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(
            enabled = quote != null, onClickLabel = "See price details", role = Role.Button,
        ) {
            Events.click(Click.PRICE_DETAILS)
            focus.clearFocus()
            onClick()
        }.padding(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            RollingText(quote?.let { rupees(it.total) } ?: "–", AppType.title)
            if (quote != null) {
                AppIcon(R.drawable.ic_up, Ink, 22.dp, modifier = Modifier.background(Mist, CircleShape).padding(2.dp))
            }
        }
        Text(
            if (quote != null && quote.gst > 0) "Total with GST" else "Estimated total",
            style = AppType.caption, color = Muted,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceSheet(draft: Draft, quote: Quote, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = Paper,
) {
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text("Price details", Modifier.semantics { heading() }, style = AppType.title)
            Text(
                (listOf(draft.product.name, draft.sizeText) + draft.choices.map { it.label }).joinToString(", "),
                style = AppType.small, color = Muted,
            )
        }
        PriceCard(quote)
    }
}

/** Button to choose files, and the list of files with their progress. */
@Composable
fun DesignUpload(
    files: List<DesignFile>,
    uploads: List<Upload>,
    onAdd: (List<Uri>) -> Unit,
    onCancel: (Long) -> Unit,
    onRemove: (DesignFile) -> Unit,
) {
    val context = LocalContext.current
    // Phones don't know the CDR type, so all files are shown and checked after choosing.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) onAdd(it)
    }
    files.forEach { file ->
        FileRow(file.name, "Uploaded", removeLabel = "Remove ${file.name}", onRemove = { onRemove(file) })
    }
    uploads.forEach { upload ->
        FileRow(
            upload.name, upload.error ?: "Uploading, ${upload.percent}%",
            percent = if (upload.error == null) upload.percent else null, failed = upload.error != null,
            removeLabel = "Remove ${upload.name}", onRemove = { onCancel(upload.id) },
        )
    }
    if (files.size + uploads.count { it.error == null } < DesignRules.MAX_FILES) {
        BigButton(
            if (files.isEmpty() && uploads.isEmpty()) "Upload design" else "Add another file", Click.UPLOAD_DESIGN,
            {
                try {
                    picker.launch(arrayOf("*/*"))
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, "This phone has no app to choose files", Toast.LENGTH_LONG).show()
                }
            },
            kind = ButtonKind.SECONDARY,
        )
    }
    Text(
        "CDR file is preferred. PDF, AI, PSD, PNG and JPG also work. Up to ${DesignRules.MAX_MB} MB each.",
        style = AppType.small, color = Muted,
    )
}

@Composable
private fun FileRow(
    name: String,
    status: String,
    percent: Int? = null,
    failed: Boolean = false,
    removeLabel: String,
    onRemove: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Surface).border(1.dp, if (failed) ErrorRed else Line, shape)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(if (failed) R.drawable.ic_alert else R.drawable.ic_file, if (failed) ErrorRed else Ink)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(name, style = AppType.smallStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (percent != null) {
                LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth(), color = Brand, trackColor = Line)
            }
            Text(status, style = AppType.small, color = if (failed) ErrorRed else Muted)
        }
        IconButton({ Events.click(Click.REMOVE_DESIGN); onRemove() }) {
            AppIcon(R.drawable.ic_close, Muted, 20.dp, removeLabel)
        }
    }
}
