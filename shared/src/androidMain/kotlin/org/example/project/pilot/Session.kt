package org.example.project.pilot

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.example.project.applicationContext

private val sessionFile get() = File(checkNotNull(applicationContext).noBackupFilesDir, "pilot-session")
private const val alias = "skaj-pilot-session"

private fun key(): SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(alias, null) as? SecretKey)?.let { return it }
    val params = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .build()
    return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply { init(params) }.generateKey()
}

internal actual fun storedSession(): String? {
    if (!sessionFile.exists()) return null
    val data = sessionFile.readBytes()
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
    cipher.updateAAD(pilotOrigin.toByteArray())
    return cipher.doFinal(data, 12, data.size - 12).decodeToString()
}

internal actual fun storeSession(value: String?) {
    if (value == null) {
        if (sessionFile.exists()) check(sessionFile.delete())
        return
    }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key())
    cipher.updateAAD(pilotOrigin.toByteArray())
    val temp = File(sessionFile.parentFile, "pilot-session.tmp")
    temp.writeBytes(cipher.iv + cipher.doFinal(value.toByteArray()))
    check(temp.renameTo(sessionFile))
}
