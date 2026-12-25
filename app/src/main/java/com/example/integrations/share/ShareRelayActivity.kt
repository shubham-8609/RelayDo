package com.example.integrations.share

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.example.MainActivity
import com.example.domain.share.SharePayloadParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight Share-Sheet trampoline ("Relay This").
 * Parses shared text/URLs and copies any shared image into private cache on Dispatchers.IO
 * while keeping the Activity alive until FLAG_GRANT_READ_URI_PERMISSION copy finishes,
 * preventing Main-thread ANRs on slow/cloud content providers.
 */
class ShareRelayActivity : Activity() {

    private val shareScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val incoming = intent
        shareScope.launch {
            withContext(Dispatchers.IO) {
                handleShareIntent(incoming)
            }
            val launchMain = Intent(this@ShareRelayActivity, MainActivity::class.java).apply {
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
    }

    override fun onDestroy() {
        shareScope.cancel()
        super.onDestroy()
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
            streamUri?.let { ShareDraftStore.copySharedImageToCache(applicationContext, it) }
        } else null

        val draft = ShareTaskDraft(
            title = parsed.title.ifBlank { if (imagePath != null) "Review screenshot" else "" },
            description = parsed.description,
            imagePath = imagePath,
            detectedUrl = parsed.detectedUrl,
            isScreenshotOnly = parsed.title.isBlank() && imagePath != null
        )
        if (draft.hasContent()) {
            ShareDraftStore.save(applicationContext, draft)
        }
    }

    companion object {
        const val EXTRA_HAS_SHARE_DRAFT = "extra_has_share_draft"
    }
}
