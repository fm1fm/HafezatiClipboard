package com.hafezati.clipboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/**
 * Receives text shared from other apps and stores it in Hafezati.
 *
 * This is the reliable Android-supported capture path when background
 * clipboard reads are restricted by the operating system.
 */
class ShareReceiverActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = when (intent?.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                } else null
            }
            else -> null
        }

        if (!sharedText.isNullOrBlank()) {
            runCatching {
                NotesDB(this).save(sharedText)
            }.onSuccess {
                Toast.makeText(this, "تم حفظ النص في حافظتي", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(this, "تعذر حفظ النص", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "لم يتم استلام نص", Toast.LENGTH_SHORT).show()
        }

        finish()
    }
}
