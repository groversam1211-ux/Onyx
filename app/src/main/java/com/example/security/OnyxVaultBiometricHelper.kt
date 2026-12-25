package com.example.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Hardware/enrollment status for Class 3 Strong biometrics (`BIOMETRIC_STRONG`).
 * Blocks spoofable Class 2 (2D camera) Face Unlock while supporting fingerprint & Class 3 hardware.
 */
enum class VaultBiometricStatus {
    READY,
    NONE_ENROLLED,
    UNAVAILABLE
}

/**
 * Result of preparing the enrollment-invalidation AES-GCM Keystore guard key.
 */
sealed class VaultCryptoPrepResult {
    data class Ready(val cryptoObject: BiometricPrompt.CryptoObject) : VaultCryptoPrepResult()
    data object EnrollmentChanged : VaultCryptoPrepResult()
    data object FallbackWithoutCrypto : VaultCryptoPrepResult()
}

/**
 * Pure, UI-independent biometric & Android Keystore tamper-guard helper for Onyx Private Vault.
 */
object OnyxVaultBiometricHelper {
    const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    const val KEY_ALIAS = "onyx_vault_biometric_guard_v1"
    private const val TRANSFORMATION =
        "${KeyProperties.KEY_ALGORITHM_AES}/${KeyProperties.BLOCK_MODE_GCM}/${KeyProperties.ENCRYPTION_PADDING_NONE}"

    fun checkBiometricStatus(context: Context): VaultBiometricStatus {
        return try {
            val result = BiometricManager.from(context.applicationContext)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            mapBiometricManagerResult(result)
        } catch (_: Throwable) {
            VaultBiometricStatus.UNAVAILABLE
        }
    }

    internal fun mapBiometricManagerResult(code: Int): VaultBiometricStatus {
        return when (code) {
            BiometricManager.BIOMETRIC_SUCCESS -> VaultBiometricStatus.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> VaultBiometricStatus.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> VaultBiometricStatus.UNAVAILABLE
            else -> VaultBiometricStatus.UNAVAILABLE
        }
    }

    /**
     * Initializes an AES-GCM Cipher backed by an Android Keystore key bound to Class 3 biometrics
     * with `setInvalidatedByBiometricEnrollment(true)` so enrolling a new fingerprint invalidates
     * the key and forces the user to re-verify their Vault PIN.
     */
    fun prepareStrongCryptoObject(): VaultCryptoPrepResult {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val secretKey = if (keyStore.containsAlias(KEY_ALIAS)) {
                (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: generateGuardKey()
            } else {
                generateGuardKey()
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            VaultCryptoPrepResult.Ready(BiometricPrompt.CryptoObject(cipher))
        } catch (_: KeyPermanentlyInvalidatedException) {
            clearKeystoreGuard()
            VaultCryptoPrepResult.EnrollmentChanged
        } catch (_: ProviderException) {
            VaultCryptoPrepResult.FallbackWithoutCrypto
        } catch (_: GeneralSecurityException) {
            VaultCryptoPrepResult.FallbackWithoutCrypto
        } catch (_: Throwable) {
            VaultCryptoPrepResult.FallbackWithoutCrypto
        }
    }

    private fun generateGuardKey(): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val specBuilder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            specBuilder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        keyGenerator.init(specBuilder.build())
        return keyGenerator.generateKey()
    }

    /**
     * Deletes the Keystore biometric guard alias (called on enrollment change, biometric disable,
     * or Vault PIN clear/reset). Safe across all Android versions and OEM Keystores.
     */
    fun clearKeystoreGuard() {
        runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    /**
     * Builds an AndroidX Biometric 1.4.0 Class 3 Strong request with strictly ONE custom fallback
     * option (`"Use Vault PIN"`). Never mixes `DeviceCredential` so the phone lockscreen PIN can
     * never bypass Onyx's separate Private Vault PIN.
     */
    fun buildVaultBiometricRequest(
        title: String = "Unlock Private Vault",
        subtitle: String = "Confirm your fingerprint to continue",
        fallbackText: String = "Use Vault PIN",
        cryptoObject: BiometricPrompt.CryptoObject? = null
    ): AuthenticationRequest.Biometric {
        val fallback = AuthenticationRequest.Biometric.Fallback.CustomOption(
            text = fallbackText,
            iconType = AuthenticationRequest.Biometric.Fallback.ICON_TYPE_PASSWORD
        )
        return biometricRequest(
            title = title,
            authFallbacks = arrayOf(fallback)
        ) {
            setSubtitle(subtitle)
            setIsConfirmationRequired(false)
            setMinStrength(
                if (cryptoObject != null) {
                    AuthenticationRequest.Biometric.Strength.Class3(cryptoObject)
                } else {
                    AuthenticationRequest.Biometric.Strength.Class3()
                }
            )
        }
    }
}
