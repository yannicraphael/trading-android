package ch.privat.chartcraft.data.market

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val PROVIDER = "AndroidKeyStore"
private const val ALIAS = "bitpanda"
private const val VALUE = "bitpandaKey"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val IV_BYTES = 12
private const val TAG_BITS = 128

/** [UNREADABLE]: Es ist einer gespeichert, das Gerät kann ihn aber nicht mehr entschlüsseln. */
enum class KeyStatus { NONE, PRESENT, UNREADABLE }

/**
 * Bewahrt den Bitpanda-Schlüssel verschlüsselt auf. Der Schlüssel zum Entschlüsseln liegt im Android Keystore und
 * verlässt das Gerät nie. In die Sicherungsdatei kommt nichts davon.
 */
class ApiKeyStore(private val preferences: SharedPreferences) {

    fun status(): KeyStatus = when {
        !preferences.contains(VALUE) -> KeyStatus.NONE
        read() == null -> KeyStatus.UNREADABLE
        else -> KeyStatus.PRESENT
    }

    /** null, wenn kein Schlüssel hinterlegt oder er nicht mehr lesbar ist. */
    fun read(): String? {
        val stored = preferences.getString(VALUE, null) ?: return null
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: ProviderException) {
            // Kommt vom Schlüsselspeicher des Geräts und ist keine GeneralSecurityException.
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** @throws GeneralSecurityException wenn das Gerät nicht verschlüsseln kann */
    fun save(apiKey: String) {
        val bytes = try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            cipher.iv + cipher.doFinal(apiKey.encodeToByteArray())
        } catch (e: ProviderException) {
            throw GeneralSecurityException(e)
        }
        preferences.edit().putString(VALUE, Base64.encodeToString(bytes, Base64.NO_WRAP)).apply()
    }

    fun remove() = preferences.edit().remove(VALUE).apply()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }
}
