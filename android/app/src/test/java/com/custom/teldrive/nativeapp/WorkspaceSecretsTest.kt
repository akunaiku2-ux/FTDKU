package com.custom.teldrive.nativeapp

import com.custom.teldrive.nativeapp.data.WorkspaceSecrets
import com.custom.teldrive.nativeapp.data.withGeneratedRuntimeKeys
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WorkspaceSecretsTest {
    @Test
    fun missingRuntimeKeysAreGeneratedAsIndependentBase64UrlValues() {
        val populated = WorkspaceSecrets("postgres://host/db", "123", "hash").withGeneratedRuntimeKeys()
        val jwt = Base64.getUrlDecoder().decode(populated.jwtSecret)
        val data = Base64.getUrlDecoder().decode(populated.encryptionKey)

        assertEquals(32, jwt.size)
        assertEquals(32, data.size)
        assertNotEquals(populated.jwtSecret, populated.encryptionKey)
    }

    @Test
    fun userProvidedKeysArePreserved() {
        val original = WorkspaceSecrets("postgres://host/db", "123", "hash", "jwt", "data", enginePort = 18763)
        assertEquals(original, original.withGeneratedRuntimeKeys())
    }
}
