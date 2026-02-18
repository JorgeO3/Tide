package com.example.tide.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.tide.MainActivity
import org.junit.Rule
import org.junit.Test

class ReminderEditTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testEditingReminderDoesNotRevertToTemplate() {
        // 1. Create a reminder from a blueprint first
        composeTestRule.onNodeWithContentDescription("Blueprints").performClick()
        
        // Wait for list
        composeTestRule.waitUntil(5000) {
            composeTestRule.onAllNodesWithText("Daily Medication", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        
        composeTestRule.onNodeWithText("Daily Medication", substring = true).performClick()
        
        // 2. Change the title to something unique
        val uniqueTitle = "My Special Meds"
        composeTestRule.onNodeWithText("Take Meds").performTextClearance()
        composeTestRule.onNodeWithText("Reminder Title").performTextInput(uniqueTitle)
        
        // 3. Save it
        composeTestRule.onNodeWithText("Create").performClick()
        
        // 4. Verify it appears in the list (we are taken to Reminders screen usually, or back to Blueprints)
        // Let's go to Schedule tab to be sure
        composeTestRule.onNodeWithContentDescription("Schedule").performClick()
        
        composeTestRule.waitUntil(5000) {
            composeTestRule.onAllNodesWithText(uniqueTitle).fetchSemanticsNodes().isNotEmpty()
        }
        
        // 5. Open it for editing
        composeTestRule.onNodeWithText(uniqueTitle).performClick()
        
        // 6. Verify the title is STILL the custom one, not the template one
        composeTestRule.onNodeWithText(uniqueTitle).assertExists()
        composeTestRule.onNodeWithText("Take Meds").assertDoesNotExist()
    }
}
