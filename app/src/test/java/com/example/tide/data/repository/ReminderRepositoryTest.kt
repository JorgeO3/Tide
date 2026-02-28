package com.example.tide.data.repository

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.example.tide.data.dao.*
import com.example.tide.data.entity.ReminderEntity
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.ScheduleEntity
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.scheduler.TideScheduler
import io.kotest.matchers.shouldBe
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalTime

class ReminderRepositoryTest {

    private val context = mockk<Context>(relaxed = true)
    private val reminderDao = mockk<ReminderDao>()
    private val checklistItemDao = mockk<ChecklistItemDao>(relaxed = true)
    private val reminderAttachmentDao = mockk<ReminderAttachmentDao>(relaxed = true)
    private val scheduleDao = mockk<ScheduleDao>()
    private val templateDao = mockk<TemplateDao>()
    private val scheduledInstanceDao = mockk<ScheduledInstanceDao>()
    private val cadencePresetDao = mockk<CadencePresetDao>()
    private val eventLogDao = mockk<EventLogDao>()
    private val workManager = mockk<WorkManager>()
    private val scheduler = mockk<TideScheduler>(relaxed = true)
    
    private lateinit var repository: ReminderRepository

    @Before
    fun setup() {
        repository = ReminderRepository(
            context = context,
            database = null,
            reminderDao = reminderDao,
            checklistItemDao = checklistItemDao,
            reminderAttachmentDao = reminderAttachmentDao,
            scheduleDao = scheduleDao,
            templateDao = templateDao,
            scheduledInstanceDao = scheduledInstanceDao,
            cadencePresetDao = cadencePresetDao,
            eventLogDao = eventLogDao,
            workManager = workManager,
            scheduler = scheduler
        )
    }

    @Test
    fun `when saveReminder is called with new recurring reminder, then entities are inserted and sync is triggered`() = runTest {
        val now = Instant.now()
        val draft = ReminderDraft(
            id = null,
            title = "Test Recurring",
            notes = "Notes",
            category = "Work",
            type = ReminderType.RECURRING,
            priority = ReminderPriority.IMPORTANT,
            recurrenceRule = null, // Simplified for test
            timeOfDay = LocalTime.of(10, 0),
            scheduledStartAt = now,
            timezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL
        )

        coEvery { reminderDao.getByIdSync(any()) } returns null
        coEvery { reminderDao.insert(any()) } returns Unit
        coEvery { scheduleDao.insert(any()) } returns Unit
        every { workManager.enqueueUniqueWork(any<String>(), any<ExistingWorkPolicy>(), any<androidx.work.OneTimeWorkRequest>()) } returns mockk()

        val id = repository.saveReminder(draft)

        coVerify { 
            reminderDao.insert(match { it.title == "Test Recurring" })
            scheduleDao.insert(match { it.timeOfDay == LocalTime.of(10, 0) })
        }

        verify { workManager.enqueueUniqueWork(any<String>(), any<ExistingWorkPolicy>(), any<androidx.work.OneTimeWorkRequest>()) }
    }

    @Test
    fun `when deleteReminder is called, then all related entities are removed and sync is triggered`() = runTest {
        val reminderId = "to-delete"
        
        coEvery { reminderDao.delete(reminderId) } returns Unit
        coEvery { scheduledInstanceDao.getByReminderIdSync(reminderId) } returns emptyList()
        coEvery { scheduleDao.deleteByReminderId(reminderId) } returns Unit
        coEvery { scheduledInstanceDao.deleteByReminderId(reminderId) } returns Unit
        coEvery { checklistItemDao.deleteByReminderId(reminderId) } returns Unit
        every { workManager.enqueueUniqueWork(any<String>(), any<ExistingWorkPolicy>(), any<androidx.work.OneTimeWorkRequest>()) } returns mockk()

        repository.deleteReminder(reminderId)

        coVerify { 
            reminderDao.delete(reminderId)
            checklistItemDao.deleteByReminderId(reminderId)
            reminderAttachmentDao.deleteByReminderId(reminderId)
            scheduleDao.deleteByReminderId(reminderId)
            scheduledInstanceDao.deleteByReminderId(reminderId)
        }
        
        verify { workManager.enqueueUniqueWork("tide_reconcile", any<ExistingWorkPolicy>(), any<androidx.work.OneTimeWorkRequest>()) }
    }
}
