package com.custom.teldrive.nativeapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.custom.teldrive.nativeapp.ui.TeldriveRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NativeTabsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun fivePrimaryTabsRenderAndFilesTabCanBeSelected() {
        compose.setContent { TeldriveRoot() }

        listOf("Home", "Files", "Gallery", "Transfers", "Settings").forEach { label ->
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNodeWithText("Files").performClick()
        compose.onNodeWithText("Browse folders and files from your connected drive.").assertIsDisplayed()
    }
}
