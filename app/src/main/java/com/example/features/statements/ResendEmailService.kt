package com.example.features.statements

import android.content.Context
import android.util.Base64
import android.util.Log
import android.util.Patterns
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface ResendDeliveryResult {
    data class Sent(val recipient: String, val emailId: String, val withPdf: Boolean) : ResendDeliveryResult
    data class NotConfigured(val message: String) : ResendDeliveryResult
    data class Failed(val message: String) : ResendDeliveryResult
}

/**
 * Sends formatted HTML (+ optional A4 PDF attachment) expense statements directly via Resend REST API.
 * Reads RESEND_API_KEY and RESEND_FROM_EMAIL from BuildConfig (populated via Secrets panel / .env).
 */
object ResendEmailService {

    private const val TAG = "ResendEmailService"
    private const val RESEND_EMAILS_ENDPOINT = "https://api.resend.com/emails"
    private const val PLACEHOLDER_KEY = "YOUR_RESEND_API_KEY"
    private const val DEFAULT_FROM = "PaisaFlow <onboarding@resend.dev>"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun isConfigured(): Boolean {
        val key = BuildConfig.RESEND_API_KEY.trim()
        return key.isNotEmpty() && key != PLACEHOLDER_KEY
    }

    suspend fun sendStatementEmail(
        context: Context,
        report: MonthlyStatementReport,
        recipientEmail: String,
        accountName: String?,
        attachPdf: Boolean,
        includeBudgets: Boolean,
        includeTransactions: Boolean
    ): ResendDeliveryResult = withContext(Dispatchers.IO) {
        val cleanRecipient = recipientEmail.trim()
        if (cleanRecipient.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanRecipient).matches()) {
            return@withContext ResendDeliveryResult.Failed(
                "Please enter a valid recipient email address."
            )
        }

        val apiKey = BuildConfig.RESEND_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            return@withContext ResendDeliveryResult.NotConfigured(
                "Resend API key is not set. Add RESEND_API_KEY in the AI Studio Secrets panel, or use 'Share via Email App'."
            )
        }

        val fromAddress = BuildConfig.RESEND_FROM_EMAIL.trim().ifEmpty { DEFAULT_FROM }
        val subject = StatementDispatcher.buildEmailSubject(report)
        val plainText = StatementDispatcher.buildEmailBody(report, accountName, includeBudgets)
        val htmlBody = StatementHtmlTemplate.buildHtml(
            report = report,
            accountName = accountName,
            recipientEmail = cleanRecipient,
            includeBudgets = includeBudgets,
            includeTransactions = includeTransactions,
            pdfAttached = attachPdf
        )

        try {
            val payload = JSONObject().apply {
                put("from", fromAddress)
                put("to", JSONArray().put(cleanRecipient))
                put("subject", subject)
                put("html", htmlBody)
                put("text", plainText)
                if (attachPdf) {
                    val pdfFile = StatementDispatcher.generatePdfStatementFile(
                        context = context,
                        report = report,
                        accountName = accountName,
                        recipientEmail = cleanRecipient,
                        includeBudgets = includeBudgets,
                        includeTransactions = includeTransactions
                    )
                    val encodedPdf = Base64.encodeToString(pdfFile.readBytes(), Base64.NO_WRAP)
                    val attachmentObj = JSONObject().apply {
                        put("filename", pdfFile.name)
                        put("content", encodedPdf)
                    }
                    put("attachments", JSONArray().put(attachmentObj))
                }
            }

            val requestBody = payload.toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(RESEND_EMAILS_ENDPOINT)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val emailId = runCatching {
                        JSONObject(rawBody).optString("id")
                    }.getOrDefault("")
                    ResendDeliveryResult.Sent(
                        recipient = cleanRecipient,
                        emailId = emailId,
                        withPdf = attachPdf
                    )
                } else {
                    val apiMessage = runCatching {
                        JSONObject(rawBody).optString("message")
                    }.getOrDefault("").ifBlank {
                        "Resend request failed (HTTP ${response.code})."
                    }
                    Log.w(TAG, "Resend API error ${response.code}: $apiMessage")
                    ResendDeliveryResult.Failed(apiMessage)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send statement via Resend", e)
            ResendDeliveryResult.Failed(
                e.localizedMessage ?: "Network error while sending email via Resend."
            )
        }
    }
}
