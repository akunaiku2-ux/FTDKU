package com.custom.teldrive.nativeapp

import com.custom.teldrive.nativeapp.data.ConfigToml
import com.custom.teldrive.nativeapp.data.WorkspaceSecrets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ConfigTomlTest {
    @Test
    fun generatedConfigRoundTripsProfileCredentialsWithoutLosingEscapedCharacters() {
        val secrets = WorkspaceSecrets(
            neonDatabaseUrl = "postgresql://user:p%40ss@ep.example.neon.tech/db?sslmode=require&options=x",
            apiId = "13579",
            apiHash = "hash-with-quote-\"-and-backslash-\\",
            jwtSecret = "jwt-secret-value",
            encryptionKey = "base64url-key",
        )
        val config = ConfigToml.generate(
            secrets = secrets,
            profileId = "workspace-1",
            filesDir = "/data/user/0/app/files",
            cacheDir = "/data/user/0/app/cache",
            port = 18763,
        )
        val parsed = ConfigToml.parse(config)

        assertEquals(secrets.copy(enginePort = 18763), parsed)
        assertEquals(true, config.contains("address = \"127.0.0.1:18763\""))
        assertEquals(true, config.contains("auto-migrate-legacy = false"))
    }

    @Test
    fun invalidProfilePathAndPortAreRejected() {
        val secrets = WorkspaceSecrets("postgres://user:pass@host/db", "123", "api-hash")
        assertThrows(IllegalArgumentException::class.java) {
            ConfigToml.generate(secrets, "../escape", "/files", "/cache", 8000)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ConfigToml.generate(secrets, "profile", "/files", "/cache", 0)
        }
    }

    @Test
    fun importedConfigPortIsValidated() {
        val config = ConfigToml.generate(
            WorkspaceSecrets("postgres://user:pass@host/db", "123", "api-hash"),
            "profile",
            "/files",
            "/cache",
            18763,
        )
        assertThrows(IllegalStateException::class.java) {
            ConfigToml.parse(config.replace("127.0.0.1:18763", "127.0.0.1:70000"))
        }
    }

    @Test
    fun malformedOrIncompleteTomlIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { ConfigToml.parse("not = [valid") }
        assertThrows(IllegalStateException::class.java) { ConfigToml.parse("[database]\nurl='postgres://example'") }
    }
}
