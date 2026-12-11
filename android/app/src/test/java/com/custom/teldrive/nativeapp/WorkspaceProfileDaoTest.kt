package com.custom.teldrive.nativeapp

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.custom.teldrive.nativeapp.data.WorkspaceDatabase
import com.custom.teldrive.nativeapp.data.WorkspaceProfile
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkspaceProfileDaoTest {
    private lateinit var database: WorkspaceDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            WorkspaceDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun selectionIsExclusiveAndCanBeChanged() = runBlocking {
        val dao = database.workspaceProfiles()
        val first = WorkspaceProfile(profileId = "first", displayLabel = "First")
        val second = WorkspaceProfile(profileId = "second", displayLabel = "Second")
        dao.upsert(first)
        dao.upsert(second)

        dao.select(first.profileId)
        assertEquals(first.profileId, dao.selected()?.profileId)
        assertTrue(requireNotNull(dao.find(first.profileId)).isSelected)
        assertFalse(requireNotNull(dao.find(second.profileId)).isSelected)

        dao.select(second.profileId)
        assertEquals(second.profileId, dao.selected()?.profileId)
        assertFalse(requireNotNull(dao.find(first.profileId)).isSelected)
        assertTrue(requireNotNull(dao.find(second.profileId)).isSelected)
    }
}
