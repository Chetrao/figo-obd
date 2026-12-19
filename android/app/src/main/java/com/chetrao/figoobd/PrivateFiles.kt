package com.chetrao.figoobd

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal fun atomicWrite(file: File, bytes: ByteArray) {
    val target = AtomicFile(file)
    val out = target.startWrite()
    try {
        out.write(bytes)
        target.finishWrite(out)
    } catch (e: Throwable) {
        target.failWrite(out)
        throw e
    }
}

/** Keystore creates each AES key on this phone. Bind encrypted files to their names. */
internal object PrivateFiles {
    const val API = "openai"
    private fun alias(name: String) = if (name == API) "carpulse.api.1" else "carpulse.vault.1"
    private fun file(c: Context, name: String): AtomicFile {
        require(name.matches(Regex("[a-zA-Z0-9_-]{1,100}")))
        return AtomicFile(File(c.noBackupFilesDir, "$name.enc"))
    }
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun key(name: String, create: Boolean): SecretKey {
        val existing = store().getKey(alias(name), null) as? SecretKey
        if (existing != null) return existing
        check(create)
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias(name), KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun exists(c: Context, name: String) = file(c, name).baseFile.exists()

    @Synchronized fun save(c: Context, name: String, bytes: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(name, true))
        cipher.updateAAD(name.toByteArray())
        check(cipher.iv.size == 12)
        atomicWrite(file(c, name).baseFile, cipher.iv + cipher.doFinal(bytes))
    }
    @Synchronized fun read(c: Context, name: String): ByteArray {
        val bytes = file(c, name).readFully()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(name, false), GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(name.toByteArray())
        return cipher.doFinal(bytes, 12, bytes.size - 12)
    }
    @Synchronized fun remove(c: Context, name: String) {
        file(c, name).delete()
        if (name == API) store().deleteEntry(alias(name))
        check(!exists(c, name))
    }
}
