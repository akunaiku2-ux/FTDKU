package com.custom.teldrive.nativeapp

import android.app.Application
import androidx.room.Room
import com.custom.teldrive.nativeapp.data.WorkspaceDatabase

class TeldriveApplication : Application() {
    val database: WorkspaceDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Room.databaseBuilder(this, WorkspaceDatabase::class.java, "workspace-local.db")
            .fallbackToDestructiveMigration(false)
            .build()
    }
}
