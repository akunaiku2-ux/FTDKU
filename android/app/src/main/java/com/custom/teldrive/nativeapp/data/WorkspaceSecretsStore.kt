package com.custom.teldrive.nativeapp.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Profile secrets are AES-GCM encrypted with an Android Keystore key before DataStore writes them. */
class WorkspaceSecretsStore(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore: DataStore<ByteArray> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DataStoreFactory.create(
            serializer = ByteArraySerializer,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { File(appContext.filesDir, "workspace-secrets.pb") },
        )
    }

    suspend fun get(profileId: String): WorkspaceSecrets? = decode(dataStore.data.first())[profileId]

    suspend fun save(profileId: String, secrets: WorkspaceSecrets) {
        require(profileId.isNotBlank()) { "profileId must not be blank" }
        dataStore.updateData { current ->
            val profiles = decode(current).toMutableMap()
            profiles[profileId] = secrets
            encode(profiles)
        }
    }

    suspend fun remove(profileId: String) {
        dataStore.updateData { current ->
            val profiles = decode(current).toMutableMap()
            profiles.remove(profileId)
            encode(profiles)
        }
    }

    private fun encode(profiles: Map<String, WorkspaceSecrets>): ByteArray {
        val root = JSONObject()
        profiles.forEach { (id, secret) ->
            root.put(
                id,
                JSONObject()
                    .put("neonDatabaseUrl", secret.neonDatabaseUrl)
                    .put("apiId", secret.apiId)
                    .put("apiHash", secret.apiHash)
                    .put("jwtSecret", secret.jwtSecret)
                    .put("encryptionKey", secret.encryptionKey)
                    .put("accessToken", secret.accessToken)
                    .put("refreshToken", secret.refreshToken)
                    .put("enginePort", secret.enginePort),
            )
        }
        val plain = root.toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        return ByteBuffer.allocate(1 + iv.size + encrypted.size)
            .put(FORMAT_VERSION)
            .put(iv)
            .put(encrypted)
            .array()
    }

    private fun decode(payload: ByteArray): Map<String, WorkspaceSecrets> {
        if (payload.isEmpty()) return emptyMap()
        require(payload.size > HEADER_SIZE && payload[0] == FORMAT_VERSION) { "Unsupported workspace secret format" }
        val iv = payload.copyOfRange(1, HEADER_SIZE)
        val encrypted = payload.copyOfRange(HEADER_SIZE, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
        val root = JSONObject(cipher.doFinal(encrypted).toString(Charsets.UTF_8))
        val profiles = mutableMapOf<String, WorkspaceSecrets>()
        val keys: JSONArray = root.names() ?: return emptyMap()
        for (i in 0 until keys.length()) {
            val id = keys.getString(i)
            val value = root.getJSONObject(id)
            profiles[id] = WorkspaceSecrets(
                neonDatabaseUrl = value.getString("neonDatabaseUrl"),
                apiId = value.getString("apiId"),
                apiHash = value.getString("apiHash"),
                jwtSecret = value.optString("jwtSecret"),
                encryptionKey = value.optString("encryptionKey"),
                accessToken = value.optString("accessToken"),
                refreshToken = value.optString("refreshToken"),
                enginePort = value.optInt("enginePort", 8080).takeIf { it in 1..65535 } ?: 8080,
            )
        }
        return profiles
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "teldrive.workspace-secrets.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_LENGTH_BITS = 128
        const val IV_LENGTH_BYTES = 12
        const val HEADER_SIZE = 1 + IV_LENGTH_BYTES
        const val FORMAT_VERSION: Byte = 1
    }
}

private object ByteArraySerializer : Serializer<ByteArray> {
    override val defaultValue: ByteArray = byteArrayOf()

    override suspend fun readFrom(input: InputStream): ByteArray = input.readBytes()

    override suspend fun writeTo(t: ByteArray, output: OutputStream) {
        output.write(t)
    }
}
