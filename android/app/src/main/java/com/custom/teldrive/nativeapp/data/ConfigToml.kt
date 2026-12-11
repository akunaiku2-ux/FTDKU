package com.custom.teldrive.nativeapp.data

import org.tomlj.Toml

/** Generates profile-isolated server configuration without persisting secrets in source control. */
object ConfigToml {
    fun generate(
        secrets: WorkspaceSecrets,
        profileId: String,
        filesDir: String,
        cacheDir: String,
        port: Int,
        lanSharing: Boolean = false,
    ): String {
        require(profileId.matches(Regex("[A-Za-z0-9._-]{1,80}")) && profileId != "." && profileId != "..") {
            "Invalid profile ID"
        }
        require(port in 1..65535) { "Port must be between 1 and 65535" }
        val appId = secrets.apiId.toLongOrNull()?.takeIf { it > 0 } ?: error("Telegram API ID must be a positive integer")
        require(secrets.apiHash.isNotBlank()) { "Telegram API hash is required" }
        require(secrets.neonDatabaseUrl.startsWith("postgres://") || secrets.neonDatabaseUrl.startsWith("postgresql://")) {
            "Database URL must use PostgreSQL"
        }
        val profileRoot = "$filesDir/profiles/$profileId"
        val host = if (lanSharing) "0.0.0.0" else "127.0.0.1"
        return """
            [http]
            address = ${tomlString("$host:$port")}

            [database]
            schema = "teldrive"
            url = ${tomlString(secrets.neonDatabaseUrl)}
            auto-migrate-legacy = false

            [telegram]
            backend = "remote"
            app-id = $appId
            app-hash = ${tomlString(secrets.apiHash)}
            local-root = ${tomlString("$profileRoot/telegram")}
            upload-threads = 4
            download-read-parallel = 4
            download-bots = 0

            [security]
            signing-key = ${tomlString(secrets.jwtSecret)}
            data-key = ${tomlString(secrets.encryptionKey)}
            issuer = "teldrive-android"

            [cache.images]
            directory = ${tomlString("$cacheDir/profiles/$profileId/images")}

            [cache.disk]
            directory = ${tomlString("$cacheDir/profiles/$profileId/disk")}
        """.trimIndent() + "\n"
    }

    fun parse(content: String): WorkspaceSecrets {
        val parsed = Toml.parse(content)
        require(!parsed.hasErrors()) {
            "Invalid TOML: ${parsed.errors().joinToString { it.toString() }}"
        }
        val databaseUrl = parsed.getString("database.url")?.takeIf { it.isNotBlank() }
            ?: error("Missing database.url")
        val appId = parsed.getLong("telegram.app-id")?.takeIf { it > 0 }
            ?: error("Missing or invalid telegram.app-id")
        val appHash = parsed.getString("telegram.app-hash")?.takeIf { it.isNotBlank() }
            ?: error("Missing telegram.app-hash")
        val address = parsed.getString("http.address")
        val enginePort = if (address == null) {
            8080
        } else {
            address.substringAfterLast(':').toIntOrNull()?.takeIf { it in 1..65535 }
                ?: error("http.address must include a valid port")
        }
        return WorkspaceSecrets(
            neonDatabaseUrl = databaseUrl,
            apiId = appId.toString(),
            apiHash = appHash,
            jwtSecret = parsed.getString("security.signing-key") ?: "",
            encryptionKey = parsed.getString("security.data-key") ?: "",
            enginePort = enginePort,
        )
    }

    private fun tomlString(value: String): String = buildString(value.length + 2) {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(char)
            }
        }
        append('"')
    }
}
