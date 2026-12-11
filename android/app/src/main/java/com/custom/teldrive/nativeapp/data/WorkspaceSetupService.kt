package com.custom.teldrive.nativeapp.data

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Autosaves credentials/config before a caller starts phone, code, password, or QR authentication. */
class WorkspaceSetupService(
    private val repository: WorkspaceRepository,
    private val filesDir: File,
    private val cacheDir: File,
) {
    suspend fun beginTelegramLogin(
        label: String,
        secrets: WorkspaceSecrets,
        port: Int,
        lanSharing: Boolean = false,
    ): WorkspaceProfile {
        require(port in 1..65535) { "Port must be between 1 and 65535" }
        val profile = repository.saveDraft(label, secrets.copy(enginePort = port))
        val profileRoot = File(filesDir, "profiles/${profile.profileId}").canonicalFile
        try {
            val profilesRoot = File(filesDir, "profiles").canonicalFile
            require(profileRoot.toPath().startsWith(profilesRoot.toPath())) { "Profile path escaped app storage" }
            val imageCache = File(cacheDir, "profiles/${profile.profileId}/images")
            val diskCache = File(cacheDir, "profiles/${profile.profileId}/disk")
            listOf(profileRoot, File(profileRoot, "telegram"), imageCache, diskCache).forEach { directory ->
                check(directory.isDirectory || directory.mkdirs()) { "Could not create private workspace directory" }
            }

            val savedSecrets = requireNotNull(repository.readSecrets(profile.profileId)) { "Saved workspace secrets are missing" }
            val config = ConfigToml.generate(
                secrets = savedSecrets,
                profileId = profile.profileId,
                filesDir = filesDir.canonicalPath,
                cacheDir = cacheDir.canonicalPath,
                port = port,
                lanSharing = lanSharing,
            )
            val destination = File(profileRoot, "config.toml")
            val temporary = File(profileRoot, "config.toml.tmp")
            temporary.writeText(config, Charsets.UTF_8)
            makeOwnerOnly(temporary)
            Files.move(
                temporary.toPath(),
                destination.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            makeOwnerOnly(destination)
            repository.markTelegramAuthPending(profile.profileId)
            return profile.copy(authState = WorkspaceProfile.PENDING_TELEGRAM_AUTH)
        } catch (failure: Throwable) {
            profileRoot.deleteRecursively()
            File(cacheDir, "profiles/${profile.profileId}").deleteRecursively()
            runCatching { repository.delete(profile.profileId) }
            throw failure
        }
    }

    private fun makeOwnerOnly(file: File) {
        check(file.setReadable(false, false) && file.setWritable(false, false)) { "Could not restrict workspace config file" }
        check(file.setReadable(true, true) && file.setWritable(true, true)) { "Could not secure workspace config file" }
    }
}
