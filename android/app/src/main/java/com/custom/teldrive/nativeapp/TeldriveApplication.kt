package com.custom.teldrive.nativeapp

import android.app.Application
import androidx.room.Room
import com.custom.teldrive.nativeapp.data.WorkspaceDatabase
import com.custom.teldrive.nativeapp.data.WorkspaceRepository
import com.custom.teldrive.nativeapp.data.WorkspaceSecretsStore
import com.custom.teldrive.nativeapp.data.WorkspaceSetupService

class TeldriveApplication : Application() {
    val database: WorkspaceDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Room.databaseBuilder(this, WorkspaceDatabase::class.java, "workspace-local.db")
            .addMigrations(WorkspaceDatabase.MIGRATION_1_2)
            .build()
    }

    val workspaceRepository: WorkspaceRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WorkspaceRepository(database.workspaceProfiles(), WorkspaceSecretsStore(this))
    }

    val workspaceSetupService: WorkspaceSetupService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WorkspaceSetupService(workspaceRepository, filesDir, cacheDir)
    }
}
