package com.example.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.local.DataStorePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class PinVerifyResult {
    SUCCESS,
    WRONG_PIN,
    LOCKED_OUT_COOLDOWN,
    REQUIRES_GOOGLE_REAUTH,
    NO_PIN_SET
}

class AppLockManager(private val prefs: DataStorePrefs) {

    suspend fun hasPinConfigured(): Boolean = prefs.getPinCredentials() != null

    suspend fun setPin(pin4Digits: String): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            require(pin4Digits.length == 4 && pin4Digits.all { it.isDigit() }) { "PIN must be exactly 4 digits." }
            val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
            val saltHex = salt.joinToString("") { "%02x".format(it) }
            val hashHex = pbkdf2Hex(pin4Digits, salt)
            prefs.savePinHash(saltHex, hashHex)
        }
    }

    suspend fun verifyPin(pin4Digits: String): Pair<PinVerifyResult, Long> = withContext(Dispatchers.Default) {
        val creds = prefs.getPinCredentials() ?: return@withContext PinVerifyResult.NO_PIN_SET to 0L
        val now = System.currentTimeMillis()
        val (fails, lockedUntil) = prefs.getPinFailState()
        if (fails >= 15) return@withContext PinVerifyResult.REQUIRES_GOOGLE_REAUTH to 0L
        if (lockedUntil > now) {
            return@withContext PinVerifyResult.LOCKED_OUT_COOLDOWN to ((lockedUntil - now) / 1000L + 1L)
        }

        val saltBytes = creds.first.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val candidate = pbkdf2Hex(pin4Digits, saltBytes)
        if (candidate == creds.second) {
            prefs.updatePinFailState(0, 0L)
            prefs.updateLastActiveMs(now)
            PinVerifyResult.SUCCESS to 0L
        } else {
            val newFails = fails + 1
            val cooldownMs = when {
                newFails >= 15 -> Long.MAX_VALUE / 2
                newFails >= 10 -> 300_000L // 5 min
                newFails >= 5 -> 30_000L // 30 sec
                else -> 0L
            }
            val nextLock = if (cooldownMs > 0L) now + cooldownMs else 0L
            prefs.updatePinFailState(newFails, nextLock)
            val res = if (newFails >= 15) PinVerifyResult.REQUIRES_GOOGLE_REAUTH else PinVerifyResult.WRONG_PIN
            res to (cooldownMs / 1000L)
        }
    }

    suspend fun resetAfterGoogleReauth() {
        prefs.updatePinFailState(0, 0L)
    }

    fun isBiometricAvailable(activity: FragmentActivity): Boolean {
        val mgr = BiometricManager.from(activity)
        return mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Unlock Dairy Sathi",
        subtitle: String = "Verify fingerprint or face to continue",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use 4-Digit PIN")
            .build()
        prompt.authenticate(info)
    }

    private fun pbkdf2Hex(pin: String, salt: ByteArray): String {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(pin.toCharArray(), salt, 32_768, 256)
        return factory.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
    }
}
