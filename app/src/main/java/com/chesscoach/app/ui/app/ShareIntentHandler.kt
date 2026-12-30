package com.chesscoach.app.ui.app

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity

/** Extracts PGN/FEN text from incoming ACTION_SEND or ACTION_VIEW intents. */
internal object ShareIntentHandler {
    fun handle(
        activity: ComponentActivity,
        intent: Intent,
        onLoadPgn: (String) -> Unit,
        onInvalid: () -> Unit,
    ): Boolean = when (intent.action) {
        Intent.ACTION_SEND -> {
            val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val streamUri = @Suppress("DEPRECATION") intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            val text = extraText ?: streamUri?.let { readUriText(activity, it) }
            if (!text.isNullOrBlank()) {
                onLoadPgn(text)
                true
            } else {
                if (intent.type != null) onInvalid()
                false
            }
        }
        Intent.ACTION_VIEW -> {
            val uri = intent.data ?: return false
            val text = readUriText(activity, uri)
            if (!text.isNullOrBlank()) {
                onLoadPgn(text)
                true
            } else {
                onInvalid()
                false
            }
        }
        else -> false
    }

    fun readUriText(activity: ComponentActivity, uri: Uri): String? = runCatching {
        activity.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    }.getOrNull()
}
