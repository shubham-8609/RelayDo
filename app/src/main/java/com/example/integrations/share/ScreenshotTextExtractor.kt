package com.example.integrations.share

import android.content.Context
import android.net.Uri
import com.example.domain.share.ParsedSharePayload
import com.example.domain.share.SharePayloadParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/**
 * Offline, on-device ML Kit Text Recognition helper for shared screenshots.
 * Uses unbundled Play Services ML Kit (`play-services-mlkit-text-recognition`) so APK size stays small.
 */
object ScreenshotTextExtractor {

    suspend fun extractTaskText(context: Context, imagePath: String): Result<ParsedSharePayload> {
        val file = File(imagePath)
        if (!file.exists() || file.length() <= 0L) {
            return Result.failure(IllegalArgumentException("Screenshot file is no longer available."))
        }
        return runCatching {
            val image = InputImage.fromFilePath(context.applicationContext, Uri.fromFile(file))
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val recognizedText = suspendCancellableCoroutine<String> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        runCatching { recognizer.close() }
                        if (cont.isActive) cont.resume(result.text.orEmpty())
                    }
                    .addOnFailureListener { err ->
                        runCatching { recognizer.close() }
                        if (cont.isActive) cont.resumeWith(Result.failure(err))
                    }
                cont.invokeOnCancellation {
                    runCatching { recognizer.close() }
                }
            }
            if (recognizedText.isBlank()) {
                ParsedSharePayload(title = "", description = "")
            } else {
                SharePayloadParser.parseText(recognizedText)
            }
        }
    }
}
