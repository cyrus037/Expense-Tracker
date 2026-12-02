package com.example.features.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuth"

private fun Context.findActivityForPhoneAuth(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Formats a country dialing code (e.g. "+91") and local digits into a strict E.164 phone number
 * (e.g. "+919876543210"). Returns null if invalid.
 */
fun formatE164PhoneNumber(countryCodeInput: String, localNumberInput: String): String? {
    val codeDigits = countryCodeInput.filter { it.isDigit() }
    val localDigits = localNumberInput.filter { it.isDigit() }.trimStart('0')
    val combined = codeDigits + localDigits
    if (codeDigits.isEmpty() || codeDigits.length > 4) return null
    if (localDigits.length < 6 || combined.length !in 8..15) return null
    return "+$combined"
}

/**
 * Starts Firebase Phone Number verification (SMS OTP or instant auto-verification).
 */
fun sendPhoneOtp(
    context: Context,
    e164PhoneNumber: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivityForPhoneAuth()
    if (activity == null) {
        onError("Unable to start phone verification from this screen.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAutoVerified()
                } catch (e: Exception) {
                    Log.e(PHONE_AUTH_TAG, "Auto phone credential sign-in failed", e)
                    onError(e.localizedMessage ?: "Phone sign-in failed. Please try again.")
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(PHONE_AUTH_TAG, "Phone verification failed: ${e.message}", e)
            val rawMessage = e.localizedMessage.orEmpty()
            val friendly = when {
                rawMessage.contains("SMS unable to be sent until this region enabled", ignoreCase = true) ->
                    "SMS is not enabled for this country in Firebase. Enable your region under Authentication → Settings → SMS region policy, or use a Firebase test phone number."
                e is FirebaseAuthInvalidCredentialsException ->
                    "Invalid phone number format. Include your country code (e.g., +91)."
                e is FirebaseTooManyRequestsException ->
                    "Too many SMS attempts for this device. Please try again later."
                e is FirebaseAuthMissingActivityForRecaptchaException ->
                    "Verification check could not launch. Please try again."
                else -> rawMessage.ifBlank { "Could not send OTP. Check Firebase Phone Auth settings." }
            }
            onError(friendly)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    try {
        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(e164PhoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    } catch (e: Exception) {
        Log.e(PHONE_AUTH_TAG, "verifyPhoneNumber threw exception", e)
        onError(e.localizedMessage ?: "Failed to request OTP.")
    }
}

/**
 * Verifies the 6-digit SMS OTP code and signs the user into Firebase Auth.
 */
fun verifyPhoneOtpCode(
    verificationId: String,
    smsCode: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanCode = smsCode.filter { it.isDigit() }
    if (cleanCode.length != 6) {
        onError("Please enter the 6-digit OTP code.")
        return
    }
    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
            Firebase.auth.signInWithCredential(credential).await()
            onSuccess()
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Log.w(PHONE_AUTH_TAG, "Invalid OTP entered", e)
            onError("Incorrect or expired OTP. Please check the code and try again.")
        } catch (e: Exception) {
            Log.e(PHONE_AUTH_TAG, "OTP verification failed", e)
            onError(e.localizedMessage ?: "Verification failed. Please try again.")
        }
    }
}
