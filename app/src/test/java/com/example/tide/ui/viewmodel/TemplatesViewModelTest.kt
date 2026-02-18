package com.example.tide.ui.viewmodel

import android.app.Application
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.TemplateEntity
import com.example.tide.data.repository.ReminderRepository
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.util.MainDispatcherRule
import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TemplatesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application = mockk<Application>(relaxed = true)
    private val reminderRepository = mockk<ReminderRepository>(relaxed = true)
    
    private lateinit var viewModel: TemplatesViewModel

    @Before
    fun setup() {
        mockkObject(TideServiceLocator)
        every { TideServiceLocator.reminderRepository(any()) } returns reminderRepository
        
        val builtIn = listOf(
            TemplateEntity("1", "Daily Meds", "Take meds", null, ReminderType.RECURRING, "Health", null, "normal", true)
        )
        val custom = listOf(
            TemplateEntity("2", "Gym", "Workout", null, ReminderType.RECURRING, "Fitness", null, "normal", false)
        )
        
        every { reminderRepository.builtInTemplates() } returns flowOf(builtIn)
        every { reminderRepository.customTemplates() } returns flowOf(custom)

        viewModel = TemplatesViewModel(application)
    }

    @Test
    fun `when initialized, then uiState contains templates from repository`() = runTest {
        viewModel.uiState.test {
            val state = awaitItem()
            state.builtInTemplates.size shouldBe 1
            state.builtInTemplates[0].name shouldBe "Daily Meds"
            state.customTemplates.size shouldBe 1
            state.customTemplates[0].name shouldBe "Gym"
        }
    }

    @Test
    fun `when deleteTemplate is called, then repository delete is invoked and message emitted`() = runTest {
        val template = TemplateEntity("2", "Gym", "Workout", null, ReminderType.RECURRING, "Fitness", null, "normal", false)
        coEvery { reminderRepository.deleteTemplate(template.id) } just Runs

        viewModel.messages.test {
            viewModel.deleteTemplate(template)
            awaitItem() shouldBe "Blueprint 'Gym' removed"
        }
        
        coVerify { reminderRepository.deleteTemplate(template.id) }
    }
}
