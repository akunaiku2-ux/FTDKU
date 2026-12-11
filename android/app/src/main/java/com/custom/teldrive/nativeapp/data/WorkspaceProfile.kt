package com.custom.teldrive.nativeapp.data

import androidx.annotation.Keep
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import java.security.SecureRandom
import java.util.Base64
import kotlinx.coroutines.flow.Flow

@Keep
@Entity(tableName = "workspace_profiles")
data class WorkspaceProfile(
    @PrimaryKey val profileId: String,
    val displayLabel: String,
    val authState: String = DRAFT_CONFIG,
    val telegramUserLabel: String? = null,
    val lastSelectedChannelId: String? = null,
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
) {
    companion object {
        const val DRAFT_CONFIG = "DRAFT_CONFIG"
        const val PENDING_TELEGRAM_AUTH = "PENDING_TELEGRAM_AUTH"
        const val READY = "READY"
        const val REAUTH_REQUIRED = "REAUTH_REQUIRED"
    }
}

@Dao
interface WorkspaceProfileDao {
    @Query("SELECT * FROM workspace_profiles ORDER BY updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<WorkspaceProfile>>

    @Query("SELECT * FROM workspace_profiles WHERE profileId = :profileId LIMIT 1")
    suspend fun find(profileId: String): WorkspaceProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: WorkspaceProfile)

    @Query("DELETE FROM workspace_profiles WHERE profileId = :profileId")
    suspend fun delete(profileId: String)
}

@Database(entities = [WorkspaceProfile::class], version = 1, exportSchema = true)
abstract class WorkspaceDatabase : RoomDatabase() {
    abstract fun workspaceProfiles(): WorkspaceProfileDao
}

data class WorkspaceSecrets(
    val neonDatabaseUrl: String,
    val apiId: String,
    val apiHash: String,
    val jwtSecret: String = "",
    val encryptionKey: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
)

fun WorkspaceSecrets.withGeneratedRuntimeKeys(random: SecureRandom = SecureRandom()): WorkspaceSecrets = copy(
    jwtSecret = jwtSecret.ifBlank { randomKey(random) },
    encryptionKey = encryptionKey.ifBlank { randomKey(random) },
)

private fun randomKey(random: SecureRandom): String = ByteArray(32)
    .also(random::nextBytes)
    .let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
