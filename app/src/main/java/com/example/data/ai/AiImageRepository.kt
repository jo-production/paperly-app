package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.model.AiImageAspectRatio
import com.example.data.model.AiImageStyle
import com.example.security.SafeLog
import com.example.security.SecurityUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException
import kotlin.random.Random

private const val TAG = "AiImageRepository"
private const val WATERMARK_CROP_BOTTOM_PX = 48

data class GeneratedAiImagePayload(
    val bytes: ByteArray,
    val mimeType: String,
    val modelUsed: String
)

private class PollinationsHttpException(
    val statusCode: Int,
    message: String
) : IllegalStateException(message)

class AiImageRepository {

    suspend fun generateImage(
        prompt: String,
        style: AiImageStyle,
        aspectRatio: AiImageAspectRatio
    ): GeneratedAiImagePayload = withTimeout(60_000L) {
        val cleanPrompt = prompt.trim().take(1_000)
        require(cleanPrompt.isNotEmpty()) { "Enter an image prompt first." }

        val styledPrompt = "$cleanPrompt, ${style.promptModifier}"
        val encodedPrompt = withContext(Dispatchers.IO) {
            URLEncoder.encode(styledPrompt, "UTF-8").replace("+", "%20")
        }

        val (width, height) = when (aspectRatio) {
            AiImageAspectRatio.SQUARE -> 1024 to 1024
            AiImageAspectRatio.LANDSCAPE -> 1280 to 720
            AiImageAspectRatio.PORTRAIT -> 720 to 1280
            AiImageAspectRatio.CLASSIC_PORTRAIT -> 896 to 1152
        }
        val requestHeight = height + WATERMARK_CROP_BOTTOM_PX
        val seed = Random.nextInt(100_000, 9_999_999)

        val primaryUrl =
            "https://image.pollinations.ai/prompt/$encodedPrompt?width=$width&height=$requestHeight&model=flux&nologo=true&seed=$seed"

        try {
            return@withTimeout downloadImagePayload(primaryUrl, modelName = "flux")
        } catch (e: CancellationException) {
            throw e
        } catch (e: PollinationsHttpException) {
            SafeLog.w(TAG, "Pollinations flux failed with HTTP ${e.statusCode}, retrying with turbo", e)
            if (e.statusCode in setOf(402, 429, 503)) {
                delay(450L)
                val fallbackUrl =
                    "https://image.pollinations.ai/prompt/$encodedPrompt?width=$width&height=$requestHeight&model=turbo&nologo=true&seed=$seed"
                try {
                    return@withTimeout downloadImagePayload(fallbackUrl, modelName = "turbo")
                } catch (ce: CancellationException) {
                    throw ce
                } catch (fallbackErr: PollinationsHttpException) {
                    SafeLog.w(TAG, "Pollinations turbo fallback failed with HTTP ${fallbackErr.statusCode}", fallbackErr)
                    if (fallbackErr.statusCode in setOf(402, 429, 503)) {
                        throw IllegalStateException("AI image server is busy right now — please tap Generate again in a moment")
                    }
                    throw fallbackErr
                } catch (fallbackErr: Exception) {
                    SafeLog.w(TAG, "Pollinations turbo fallback failed", fallbackErr)
                    throw IllegalStateException("AI image server is busy right now — please tap Generate again in a moment")
                }
            }
            throw e
        } catch (e: Exception) {
            SafeLog.w(TAG, "Pollinations flux attempt failed, retrying with turbo", e)
            delay(500L)
            val fallbackUrl =
                "https://image.pollinations.ai/prompt/$encodedPrompt?width=$width&height=$requestHeight&model=turbo&nologo=true&seed=$seed"
            try {
                return@withTimeout downloadImagePayload(fallbackUrl, modelName = "turbo")
            } catch (ce: CancellationException) {
                throw ce
            } catch (fallbackErr: PollinationsHttpException) {
                if (fallbackErr.statusCode in setOf(402, 429, 503)) {
                    throw IllegalStateException("AI image server is busy right now — please tap Generate again in a moment")
                }
                throw fallbackErr
            } catch (fallbackErr: Exception) {
                throw IllegalStateException(
                    toFriendlyNetworkMessage(fallbackErr)
                )
            }
        }
    }

    private fun toFriendlyNetworkMessage(error: Throwable): String {
        return when (error) {
            is UnknownHostException -> "No internet connection. Connect to Wi-Fi or mobile data to generate AI images."
            is ConnectException -> "Could not reach the AI image server. Check your connection and try again."
            is SocketTimeoutException -> "AI image generation timed out. Please tap Generate again."
            is SSLException -> "Secure connection failed. Please check your network and try again."
            is IOException -> "Network interruption while generating image. Please try again."
            else -> SecurityUtils.toSafeUserMessage(
                error,
                "AI image server is busy right now — please tap Generate again in a moment"
            )
        }
    }

    private suspend fun downloadImagePayload(
        endpointUrl: String,
        modelName: String
    ): GeneratedAiImagePayload =
        withContext(Dispatchers.IO) {
            val url = URL(endpointUrl)
            val connection = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                setRequestProperty("Referer", "https://paperly.app")
                setRequestProperty("Accept", "image/jpeg,image/png,image/webp,image/*;q=0.8")
            }

            try {
                val statusCode = connection.responseCode
                if (statusCode !in 200..299) {
                    throw PollinationsHttpException(
                        statusCode = statusCode,
                        message = "AI image generator returned HTTP $statusCode. Please try again."
                    )
                }

                val contentType = connection.contentType.orEmpty()
                if (contentType.isNotBlank() && !contentType.contains("image", ignoreCase = true) && !contentType.contains("octet-stream", ignoreCase = true)) {
                    throw IllegalStateException("AI generator returned unexpected content type.")
                }
                val rawBytes = connection.inputStream.use {
                    SecurityUtils.readStreamBytesLimited(it, SecurityUtils.MAX_AI_IMAGE_DOWNLOAD_BYTES)
                }
                if (rawBytes.isEmpty()) {
                    throw IllegalStateException("Generated image download was empty.")
                }

                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: throw IllegalStateException("Received invalid image data from generator.")

                val isPng = contentType.contains("png", ignoreCase = true)
                val detectedMime = if (isPng) "image/png" else "image/jpeg"

                val finalBytes = try {
                    if (decoded.height > WATERMARK_CROP_BOTTOM_PX + 64) {
                        val croppedHeight = decoded.height - WATERMARK_CROP_BOTTOM_PX
                        val cropped = Bitmap.createBitmap(decoded, 0, 0, decoded.width, croppedHeight)
                        try {
                            val out = ByteArrayOutputStream()
                            val fmt = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                            cropped.compress(fmt, if (isPng) 100 else 95, out)
                            out.toByteArray()
                        } finally {
                            if (cropped !== decoded && !cropped.isRecycled) {
                                cropped.recycle()
                            }
                        }
                    } else {
                        rawBytes
                    }
                } finally {
                    if (!decoded.isRecycled) {
                        decoded.recycle()
                    }
                }

                GeneratedAiImagePayload(
                    bytes = finalBytes,
                    mimeType = detectedMime,
                    modelUsed = "pollinations-$modelName"
                )
            } finally {
                connection.disconnect()
            }
        }
}
