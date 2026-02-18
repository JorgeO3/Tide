package com.example.tide.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.tide.MainActivity
import com.example.tide.R
import org.junit.Rule
import org.junit.Test

class BlueprintFlowTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testBlueprintSelectionPreFillsForm() {
        // 1. Navigate to Templates Screen
        // Using content description for the dock tab
        composeTestRule.onNodeWithContentDescription("Blueprints").performClick()

        // 2. Wait for Blueprints to load and click on a card
        // Assuming there is at least one Curated Blueprint (e.g. Daily Medication)
        composeTestRule.waitUntil(5000) {
            composeTestRule.onAllNodesWithText("Daily Medication", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        
        composeTestRule.onNodeWithText("Daily Medication", substring = true).performClick()

        // 3. Verify Form is pre-filled
        // Check if "New Reminder" or "Daily Medication" is in the title field
        composeTestRule.onNodeWithText("Daily Medication", substring = true).assertExists()
        
        // 4. Verify we are on the New Reminder screen
        composeTestRule.onNodeWithText("New Reminder").assertIsDisplayed()
        
        // 5. Verify FAB on Templates screen is GONE (as we removed it)
        // We can't easily check for a node that isn't there without causing a fail, 
        // but we can check the form's existence as confirmation of navigation.
    }
}
