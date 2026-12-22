package com.example.integrations.share

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.example.MainActivity
import com.example.domain.share.SharePayloadParser

/**
 * Lightweight Share-Sheet trampoline ("Relay This").
 * Immediately parses shared text/URLs and copies any shared image into private cache while
 * FLAG_GRANT_READ_URI_PERMISSION is valid, stores the draft, then launches MainActivity cleanly.
 */
class ShareRelayActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShareIntent(intent)
        val launchMain = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_HAS_SHARE_DRAFT, true)
        }
        startActivity(launchMain)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        finish()
    }

    private fun handleShareIntent(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_SEND) return
        val mime = incoming.type?.lowercase().orEmpty()
        val rawText = incoming.getStringExtra(Intent.EXTRA_TEXT)
        val rawSubject = incoming.getStringExtra(Intent.EXTRA_SUBJECT)
        val parsed = SharePayloadParser.parseText(rawText = rawText, rawSubject = rawSubject)

        val imagePath = if (mime.startsWith("image/")) {
            val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                incoming.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                incoming.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            }
            streamUri?.let { ShareDraftStore.copySharedImageToCache(this, it) }
        } else null

        val draft = ShareTaskDraft(
            title = parsed.title.ifBlank { if (imagePath != null) "Review screenshot" else "" },
            description = parsed.description,
            imagePath = imagePath,
            detectedUrl = parsed.detectedUrl
        )
        if (draft.hasContent()) {
            ShareDraftStore.save(this, draft)
        }
    }

    companion object {
        const val EXTRA_HAS_SHARE_DRAFT = "extra_has_share_draft"
    }
}
