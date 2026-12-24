package com.biskyt.myplexplayer.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.ui.theme.bd
import com.biskyt.myplexplayer.ui.theme.showsQrCodes

/**
 * A web page as a QR code to scan with a phone (paying or reading on a TV isn't for everyone), with its address, an
 * optional [note], and a way to open it here. A phone or tablet shows no QR code, also on a page drawn as on a TV.
 */
@Composable
fun LinkPanel(title: String, url: String, note: String? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var problem by remember { mutableStateOf<String?>(null) }
    BoardPanel(onDismiss, gap = 10.bd) {
        BoardPanelTitle(title)
        // On a phone or tablet, no QR code to scan with the same device (the owner, 2026-11-25).
        if (showsQrCodes()) {
            BoardPanelSubtitle(stringResource(R.string.common_link_scan_hint))
            QrCode(url, Modifier.size(240.dp).align(Alignment.CenterHorizontally))
        }
        BoardPanelText(url.removePrefix("https://"))
        note?.let { BoardPanelSubtitle(it) }
        PillButton(stringResource(R.string.common_link_open_here), { problem = openLink(context, url) }, rememberFirstFocus())
        problem?.let { BoardPanelSubtitle(it) }
    }
}

/** Opens [url] in a browser on this device; what went wrong, for the user, if it couldn't. */
fun openLink(context: Context, url: String, start: (Intent) -> Unit = context::startActivity): String? = try {
    start(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    null
} catch (_: ActivityNotFoundException) {
    appString(R.string.common_link_no_browser)
} catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
    // Some TVs refuse in other ways (e.g. a browser that's switched off): never a crash.
    appString(R.string.common_link_open_failed, e.javaClass.simpleName)
}
