package com.custom.teldrive.nativeapp.data

import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class WorkspaceRepository(
    private val profiles: WorkspaceProfileDao,
    private val secrets: WorkspaceSecretsStore,
) {
    val workspaces: Flow<List<WorkspaceProfile>> = profiles.observeAll()
    val selectedWorkspace: Flow<WorkspaceProfile?> = profiles.observeSelected()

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
        try {
            secrets.save(profile.profileId, securedValues)
        } catch (failure: Throwable) {
            runCatching { profiles.delete(profile.profileId) }
            throw failure
        }
        if (profiles.selected() == null) profiles.select(profile.profileId)
        return profile.copy(isSelected = profiles.selected()?.profileId == profile.profileId)
    }

    suspend fun activate(profileId: String) {
        requireNotNull(profiles.find(profileId)) { "Workspace does not exist" }
        profiles.select(profileId)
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
        val wasSelected = profiles.selected()?.profileId == profileId
        secrets.remove(profileId)
        profiles.delete(profileId)
        if (wasSelected) {
            profiles.observeAll().first().firstOrNull()?.let { profiles.select(it.profileId) }
        }
    }
}
