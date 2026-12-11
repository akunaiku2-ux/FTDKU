package com.custom.teldrive.nativeapp.data

import java.util.UUID
import kotlinx.coroutines.flow.Flow

class WorkspaceRepository(
    private val profiles: WorkspaceProfileDao,
    private val secrets: WorkspaceSecretsStore,
) {
    val workspaces: Flow<List<WorkspaceProfile>> = profiles.observeAll()

    /** Persist a draft and its encrypted credentials before starting a remote auth attempt. */
    suspend fun saveDraft(label: String, values: WorkspaceSecrets): WorkspaceProfile {
        require(label.isNotBlank()) { "Workspace label must not be blank" }
        val profile = WorkspaceProfile(
            profileId = UUID.randomUUID().toString(),
            displayLabel = label.trim(),
            authState = WorkspaceProfile.DRAFT_CONFIG,
        )
        val securedValues = values.withGeneratedRuntimeKeys()
        profiles.upsert(profile)
        secrets.save(profile.profileId, securedValues)
        return profile
    }

    suspend fun readSecrets(profileId: String): WorkspaceSecrets? = secrets.get(profileId)

    suspend fun saveAuthTokens(profileId: String, accessToken: String, refreshToken: String) {
        require(accessToken.isNotBlank() && refreshToken.isNotBlank()) { "Both authentication tokens are required" }
        val current = requireNotNull(secrets.get(profileId)) { "Workspace credentials are missing" }
        secrets.save(profileId, current.copy(accessToken = accessToken, refreshToken = refreshToken))
    }

    suspend fun completeTelegramAuth(profileId: String, tokens: TelegramAuthTokens, telegramUserLabel: String?) {
        saveAuthTokens(profileId, tokens.accessToken, tokens.refreshToken)
        markReady(profileId, telegramUserLabel)
    }

    suspend fun markTelegramAuthPending(profileId: String) {
        val existing = requireNotNull(profiles.find(profileId)) { "Workspace does not exist" }
        requireNotNull(secrets.get(profileId)) { "Workspace credentials are missing" }
        profiles.upsert(existing.copy(authState = WorkspaceProfile.PENDING_TELEGRAM_AUTH, updatedAtEpochMillis = System.currentTimeMillis()))
    }

    suspend fun markReady(profileId: String, telegramUserLabel: String?) {
        val existing = requireNotNull(profiles.find(profileId)) { "Workspace does not exist" }
        profiles.upsert(
            existing.copy(
                authState = WorkspaceProfile.READY,
                telegramUserLabel = telegramUserLabel,
                updatedAtEpochMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun delete(profileId: String) {
        secrets.remove(profileId)
        profiles.delete(profileId)
    }
}
