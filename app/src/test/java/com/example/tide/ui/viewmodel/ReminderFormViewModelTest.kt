package com.example.tide.ui.viewmodel

import android.app.Application
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.QuickActionType
import com.example.tide.data.entity.ReminderSound
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.TemplateEntity
import com.example.tide.data.repository.ReminderRepository
import com.example.tide.data.repository.SettingsRepository
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.domain.cadence.CadenceOffsetCodec
import com.example.tide.util.MainDispatcherRule
import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalTime

class ReminderFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application = mockk<Application>(relaxed = true)
    private val reminderRepository = mockk<ReminderRepository>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    
    private lateinit var viewModel: ReminderFormViewModel

    @Before
    fun setup() {
        mockkObject(TideServiceLocator)
        every { TideServiceLocator.reminderRepository(any()) } returns reminderRepository
        every { TideServiceLocator.settingsRepository(any()) } returns settingsRepository
        
        // Default settings mocks
        every { settingsRepository.defaultOneShotCadence } returns flowOf("normal")
        every { settingsRepository.defaultMonthlyCadence } returns flowOf("normal")
        every { settingsRepository.defaultYearlyCadence } returns flowOf("strict")
        every { settingsRepository.use24HourFormat } returns flowOf(false)
        every { settingsRepository.customOneShotCadenceOffsets } returns flowOf(CadenceOffsetCodec.DEFAULT_ONE_SHOT)
        every { settingsRepository.customMonthlyCadenceOffsets } returns flowOf(CadenceOffsetCodec.DEFAULT_MONTHLY)
        every { settingsRepository.customYearlyCadenceOffsets } returns flowOf(CadenceOffsetCodec.DEFAULT_YEARLY)

        viewModel = ReminderFormViewModel(application)
    }

    @Test
    fun `when initialized with templateId, then form is pre-filled with template data`() = runTest {
        val templateId = "test_template"
        val template = TemplateEntity(
            id = templateId,
            name = "Test Blueprint",
            title = "Water Plants",
            notes = "Use filtered water",
            type = ReminderType.ONE_SHOT,
            category = "Home",
            recurrenceRule = null,
            cadencePresetId = "normal",
            isBuiltIn = false
        )

        coEvery { reminderRepository.getTemplateSync(templateId) } returns template

        viewModel.initialize(mode = "create", reminderId = null, templateId = templateId)

        // Wait for coroutine to complete if needed, though runTest/UnconfinedTestDispatcher handles it
        
        val state = viewModel.uiState.value
        state.title shouldBe "Water Plants"
        state.notes shouldBe "Use filtered water"
        state.category shouldBe "Home"
        state.type shouldBe ReminderType.ONE_SHOT
    }

    @Test
    fun `when initialized with recurring template, then form uses default time from settings`() = runTest {
        val templateId = "recurring_template"
        val template = TemplateEntity(
            id = templateId,
            name = "Morning Meds",
            title = "Take Meds",
            notes = null,
            type = ReminderType.RECURRING,
            category = "Health",
            recurrenceRule = null,
            cadencePresetId = "normal",
            isBuiltIn = true
        )

        val defaultUserTime = LocalTime.of(9, 0)
        every { settingsRepository.defaultTimeOfDay } returns flowOf(defaultUserTime)
        coEvery { reminderRepository.getTemplateSync(templateId) } returns template

        viewModel.initialize(mode = "create", reminderId = null, templateId = templateId)

        val state = viewModel.uiState.value
        state.title shouldBe "Take Meds"
        state.type shouldBe ReminderType.RECURRING
        state.scheduledTime shouldBe "09:00"
    }

    @Test
    fun `when title is empty and save is called, then error message is emitted`() = runTest {
        viewModel.initialize(mode = "create", reminderId = null)
        viewModel.updateTitle("")
        
        viewModel.events.test {
            viewModel.save()
            val event = awaitItem()
            (event is ReminderFormEvent.Message && (event as ReminderFormEvent.Message).value == "Title required") shouldBe true
        }
    }

    @Test
    fun `when save fails with exception, then isSaving becomes false and error message is emitted`() = runTest {
        viewModel.initialize(mode = "create", reminderId = null)
        viewModel.updateTitle("Faulty Reminder")
        
        coEvery { reminderRepository.saveReminder(any()) } throws RuntimeException("Database error")

        viewModel.events.test {
            viewModel.save()
            
            // First verifying isSaving=true might be tricky in a test without pauses, 
            // but we can verify it ends up false
            
            val event = awaitItem()
            (event is ReminderFormEvent.Message && event.value.contains("Database error")) shouldBe true
            
            viewModel.uiState.value.isSaving shouldBe false
        }
    }

    @Test
    fun `when saving enriched reminder, draft contains tags sticky quick action sound and checklist`() = runTest {
        viewModel.initialize(mode = "create", reminderId = null)
        viewModel.updateTitle("Plan trip")
        viewModel.updateTagsInput("travel, urgent")
        viewModel.updateSticky(true)
        viewModel.updateQuickActionType(QuickActionType.URL)
        viewModel.updateQuickActionData("https://example.com")
        viewModel.updateNotificationSound(ReminderSound.BELL)
        viewModel.updateChecklistInput("Book flights")
        viewModel.addChecklistItem()
        viewModel.addAttachment(
            contentUri = "content://demo/doc",
            displayName = "doc.pdf",
            mimeType = "application/pdf",
            sizeBytes = 2048L
        )

        coEvery { reminderRepository.saveReminder(any()) } returns "saved-id"

        viewModel.save()

        coVerify {
            reminderRepository.saveReminder(
                match {
                    it.tags == listOf("travel", "urgent") &&
                        it.isSticky == true &&
                        it.quickActionType == QuickActionType.URL &&
                        it.quickActionData == "https://example.com" &&
                        it.notificationSound == ReminderSound.BELL &&
                        it.checklistItems.size == 1 &&
                        it.checklistItems.first().title == "Book flights" &&
                        it.attachments.size == 1 &&
                        it.attachments.first().displayName == "doc.pdf"
                }
            )
        }
    }
}
