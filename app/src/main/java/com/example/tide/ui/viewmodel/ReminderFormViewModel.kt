package com.example.tide.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tide.data.entity.AdvancedRecurrenceType
import com.example.tide.data.entity.CadencePresetType
import com.example.tide.data.entity.DayOfWeek
import com.example.tide.data.entity.RecurrenceRule
import com.example.tide.data.entity.RecurrenceUnit
import com.example.tide.data.entity.QuickActionType
import com.example.tide.data.entity.ReminderPriority
import com.example.tide.data.entity.ReminderSound
import com.example.tide.data.entity.ReminderType
import com.example.tide.data.entity.TimezonePolicy
import com.example.tide.data.repository.AttachmentDraft
import com.example.tide.data.repository.ChecklistItemDraft
import com.example.tide.data.entity.converters.RecurrenceRuleConverter
import com.example.tide.data.repository.ReminderDraft
import com.example.tide.data.repository.TideServiceLocator
import com.example.tide.domain.cadence.CadenceEngine
import com.example.tide.domain.cadence.CadenceOffsetCodec
import com.example.tide.domain.recurrence.RecurrenceEngine
import com.example.tide.util.TagCodec
import com.example.tide.util.VoiceReminderParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

class ReminderFormViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TideServiceLocator.reminderRepository(application)
    private val settingsRepository = TideServiceLocator.settingsRepository(application)
    private val recurrenceEngine = RecurrenceEngine()
    private val cadenceEngine = CadenceEngine()

    private val _uiState = MutableStateFlow(ReminderFormUiState())
    val uiState: StateFlow<ReminderFormUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ReminderFormEvent>()
    val events: SharedFlow<ReminderFormEvent> = _events.asSharedFlow()

    private var loadedReminderId: String? = null
    private var loadedTemplateId: String? = null

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.defaultOneShotCadence,
                settingsRepository.defaultMonthlyCadence,
                settingsRepository.defaultYearlyCadence,
                settingsRepository.use24HourFormat
            ) { oneShot, monthly, yearly, use24h ->
                Quadruple(oneShot, monthly, yearly, use24h)
            }.flowOn(Dispatchers.Default).collect { (oneShot, monthly, yearly, use24h) ->
                updateStateWithPreviews {
                    it.copy(
                        defaultOneShotCadence = oneShot,
                        defaultMonthlyCadence = monthly,
                        defaultYearlyCadence = yearly,
                        use24HourFormat = use24h
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(
                settingsRepository.customOneShotCadenceOffsets,
                settingsRepository.customMonthlyCadenceOffsets,
                settingsRepository.customYearlyCadenceOffsets
            ) { oneShot, monthly, yearly ->
                Triple(oneShot, monthly, yearly)
            }.flowOn(Dispatchers.Default).collect { (oneShot, monthly, yearly) ->
                updateStateWithPreviews {
                    it.copy(
                        customOneShotCadenceOffsets = oneShot,
                        customMonthlyCadenceOffsets = monthly,
                        customYearlyCadenceOffsets = yearly
                    )
                }
            }
        }
    }

    fun initialize(mode: String, reminderId: String?, initialType: String? = null, templateId: String? = null) {
        val editMode = mode.equals("edit", ignoreCase = true)
        if (loadedReminderId == reminderId && loadedTemplateId == templateId && _uiState.value.isEditMode == editMode && initialType == null) return
        loadedReminderId = reminderId
        loadedTemplateId = templateId
        
        val startType = initialType?.let {
            runCatching { ReminderType.valueOf(it.uppercase()) }.getOrNull()
        } ?: ReminderType.ONE_SHOT

        _uiState.value = newState(isEditMode = editMode, type = startType)

        if (editMode && !reminderId.isNullOrBlank()) {
            viewModelScope.launch {
                val reminder = repository.getReminderSync(reminderId) ?: return@launch
                val schedule = repository.getScheduleSync(reminderId)
                val checklist = repository.getChecklistItemsSync(reminderId)
                val attachments = repository.getReminderAttachmentsSync(reminderId)
                val scheduledAt = reminder.dueAt ?: reminder.createdAt
                val tags = TagCodec.deserialize(reminder.tags)
                updateStateWithPreviews {
                    it.copy(
                        isEditMode = true,
                        reminderId = reminder.id,
                        title = reminder.title,
                        notes = reminder.notes.orEmpty(),
                        category = reminder.category,
                        type = reminder.type,
                        priority = reminder.priority,
                        timezonePolicy = reminder.timezonePolicy,
                        recurrenceUnit = schedule?.recurrenceRule?.unit ?: RecurrenceUnit.MONTHLY,
                        recurrenceInterval = schedule?.recurrenceRule?.interval?.toString() ?: "1",
                        advancedRecurrenceType = schedule?.recurrenceRule?.advancedType,
                        nthWeek = schedule?.recurrenceRule?.nthWeek ?: 1,
                        nthWeekday = schedule?.recurrenceRule?.nthWeekday ?: DayOfWeek.MONDAY,
                        scheduledDate = formatDate(scheduledAt),
                        scheduledTime = formatTime(scheduledAt),
                        tags = tags,
                        tagsInput = tags.joinToString(", "),
                        isSticky = reminder.isSticky,
                        quickActionType = reminder.quickActionType,
                        quickActionData = reminder.quickActionData.orEmpty(),
                        notificationSound = reminder.notificationSound ?: ReminderSound.DEFAULT,
                        checklistItems = checklist.map { item ->
                            ChecklistItemDraft(
                                id = item.id,
                                title = item.title,
                                isDone = item.isDone,
                                createdAt = item.createdAt
                            )
                        },
                        attachments = attachments.map { attachment ->
                            AttachmentDraft(
                                id = attachment.id,
                                contentUri = attachment.contentUri,
                                displayName = attachment.displayName,
                                mimeType = attachment.mimeType,
                                sizeBytes = attachment.sizeBytes,
                                createdAt = attachment.createdAt
                            )
                        }
                    )
                }
            }
        } else if (!editMode && !templateId.isNullOrBlank()) {
            viewModelScope.launch {
                val template = repository.getTemplateSync(templateId) ?: return@launch
                val recurrenceRule = template.recurrenceRule?.let { 
                    RecurrenceRuleConverter().toRecurrenceRule(it)
                }
                
                val defaultTime = if (template.type == ReminderType.RECURRING) {
                    settingsRepository.defaultTimeOfDay.first()
                } else {
                    null
                }
                
                updateStateWithPreviews {
                    it.copy(
                        title = template.title,
                        notes = template.notes.orEmpty(),
                        category = template.category,
                        type = template.type,
                        priority = ReminderPriority.NORMAL,
                        recurrenceUnit = recurrenceRule?.unit ?: it.recurrenceUnit,
                        recurrenceInterval = recurrenceRule?.interval?.toString() ?: it.recurrenceInterval,
                        advancedRecurrenceType = recurrenceRule?.advancedType,
                        nthWeek = recurrenceRule?.nthWeek ?: it.nthWeek,
                        nthWeekday = recurrenceRule?.nthWeekday ?: it.nthWeekday,
                        scheduledTime = defaultTime?.format(TIME_FORMATTER) ?: it.scheduledTime
                    )
                }
            }
        }
    }

    fun updateTitle(value: String) = updateState { it.copy(title = value) }
    fun updateNotes(value: String) = updateState { it.copy(notes = value) }
    fun updateCategory(value: String) = updateState { it.copy(category = value) }
    fun updateType(value: ReminderType) = updateStateWithPreviews { it.copy(type = value) }
    fun updatePriority(value: ReminderPriority) = updateState { it.copy(priority = value) }
    fun updateTimezonePolicy(value: TimezonePolicy) = updateStateWithPreviews { it.copy(timezonePolicy = value) }
    fun updateRecurrenceUnit(value: RecurrenceUnit) = updateStateWithPreviews { it.copy(recurrenceUnit = value) }
    fun updateAdvancedRecurrenceType(value: AdvancedRecurrenceType?) = updateStateWithPreviews {
        val adjustedUnit = when (value) {
            AdvancedRecurrenceType.LAST_DAY_OF_MONTH,
            AdvancedRecurrenceType.LAST_BUSINESS_DAY,
            AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH -> RecurrenceUnit.MONTHLY
            AdvancedRecurrenceType.WEEKDAYS_ONLY -> {
                if (it.recurrenceUnit == RecurrenceUnit.MONTHLY || it.recurrenceUnit == RecurrenceUnit.YEARLY) {
                    RecurrenceUnit.DAILY
                } else {
                    it.recurrenceUnit
                }
            }
            null -> it.recurrenceUnit
        }
        it.copy(
            advancedRecurrenceType = value,
            recurrenceUnit = adjustedUnit
        )
    }
    fun updateNthWeek(value: Int) = updateStateWithPreviews { it.copy(nthWeek = value.coerceIn(1, 5)) }
    fun updateNthWeekday(value: DayOfWeek) = updateStateWithPreviews { it.copy(nthWeekday = value) }
    fun updateRecurrenceInterval(value: String) = updateStateWithPreviews { it.copy(recurrenceInterval = value) }
    fun updateScheduledDate(value: String) = updateStateWithPreviews { it.copy(scheduledDate = value) }
    fun updateScheduledTime(value: String) = updateStateWithPreviews { it.copy(scheduledTime = value) }
    fun updateTagsInput(value: String) = updateState {
        it.copy(
            tagsInput = value,
            tags = TagCodec.fromInput(value)
        )
    }
    fun updateSticky(value: Boolean) = updateState { it.copy(isSticky = value) }
    fun updateQuickActionType(value: QuickActionType?) = updateState {
        it.copy(
            quickActionType = value,
            quickActionData = if (value == null) "" else it.quickActionData
        )
    }
    fun updateQuickActionData(value: String) = updateState { it.copy(quickActionData = value) }
    fun updateNotificationSound(value: ReminderSound) = updateState { it.copy(notificationSound = value) }
    fun updateChecklistInput(value: String) = updateState { it.copy(checklistInput = value) }

    fun addChecklistItem() {
        val title = _uiState.value.checklistInput.trim()
        if (title.isBlank()) return
        updateState {
            it.copy(
                checklistItems = it.checklistItems + ChecklistItemDraft(title = title),
                checklistInput = ""
            )
        }
    }

    fun removeChecklistItem(index: Int) = updateState {
        if (index !in it.checklistItems.indices) return@updateState it
        it.copy(checklistItems = it.checklistItems.toMutableList().also { list -> list.removeAt(index) })
    }

    fun updateChecklistItemTitle(index: Int, value: String) = updateState {
        if (index !in it.checklistItems.indices) return@updateState it
        val updated = it.checklistItems.toMutableList()
        updated[index] = updated[index].copy(title = value)
        it.copy(checklistItems = updated)
    }

    fun toggleChecklistItem(index: Int, checked: Boolean) = updateState {
        if (index !in it.checklistItems.indices) return@updateState it
        val updated = it.checklistItems.toMutableList()
        updated[index] = updated[index].copy(isDone = checked)
        it.copy(checklistItems = updated)
    }

    fun addAttachment(
        contentUri: String,
        displayName: String,
        mimeType: String?,
        sizeBytes: Long?
    ) = updateState {
        val normalizedUri = contentUri.trim()
        if (normalizedUri.isBlank()) return@updateState it
        val exists = it.attachments.any { attachment -> attachment.contentUri == normalizedUri }
        if (exists) return@updateState it
        it.copy(
            attachments = it.attachments + AttachmentDraft(
                contentUri = normalizedUri,
                displayName = displayName.ifBlank { "Attachment" },
                mimeType = mimeType,
                sizeBytes = sizeBytes
            )
        )
    }

    fun removeAttachment(index: Int) = updateState {
        if (index !in it.attachments.indices) return@updateState it
        it.copy(attachments = it.attachments.toMutableList().also { list -> list.removeAt(index) })
    }

    fun applyVoiceTranscript(transcript: String) {
        val parsed = VoiceReminderParser.parse(transcript)
        if (parsed.title.isBlank()) {
            return
        }
        updateStateWithPreviews {
            it.copy(
                title = parsed.title,
                scheduledDate = parsed.scheduledDate?.toString() ?: it.scheduledDate,
                scheduledTime = parsed.scheduledTime?.format(TIME_FORMATTER) ?: it.scheduledTime
            )
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.title.isBlank()) {
            viewModelScope.launch { _events.emit(ReminderFormEvent.Message("Title required")) }
            return
        }

        val scheduledAt = parseScheduledInstant(state.scheduledDate, state.scheduledTime)
        if (scheduledAt == null) {
            viewModelScope.launch {
                _events.emit(ReminderFormEvent.Message("Invalid schedule"))
            }
            return
        }
        if (state.quickActionType != null && state.quickActionType != QuickActionType.SET_TIMER &&
            state.quickActionData.isBlank()
        ) {
            viewModelScope.launch {
                _events.emit(ReminderFormEvent.Message("Action data required for this quick action"))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val recurrenceRule = buildRecurrenceRule(state, scheduledAt)
            val referenceZone = when (state.timezonePolicy) {
                TimezonePolicy.WALL_CLOCK_LOCAL -> ZoneId.systemDefault()
                TimezonePolicy.ABSOLUTE_INSTANT -> ZoneOffset.UTC
            }

            runCatching {
                repository.saveReminder(
                    ReminderDraft(
                        id = state.reminderId,
                        title = state.title,
                        notes = state.notes,
                        category = state.category,
                        type = state.type,
                        priority = state.priority,
                        recurrenceRule = recurrenceRule,
                        timeOfDay = scheduledAt.atZone(referenceZone).toLocalTime(),
                        scheduledStartAt = scheduledAt,
                        timezonePolicy = state.timezonePolicy,
                        tags = state.tags,
                        isSticky = state.isSticky,
                        quickActionType = state.quickActionType,
                        quickActionData = state.quickActionData.trim().ifBlank { null },
                        notificationSound = state.notificationSound,
                        checklistItems = state.checklistItems,
                        attachments = state.attachments
                    )
                )
            }.onSuccess { savedId ->
                _uiState.update { it.copy(isSaving = false, reminderId = savedId) }
                _events.emit(ReminderFormEvent.Saved(isNewReminder = !state.isEditMode, reminderId = savedId))
            }.onFailure { throwable ->
                _uiState.update { it.copy(isSaving = false) }
                _events.emit(ReminderFormEvent.Message("Save failed: ${throwable.message ?: "Unknown error"}"))
            }
        }
    }

    private fun newState(isEditMode: Boolean, type: ReminderType = ReminderType.ONE_SHOT): ReminderFormUiState {
        val defaultScheduledAt = defaultScheduledAt()
        return withPreviews(
            ReminderFormUiState(
                isEditMode = isEditMode,
                type = type,
                scheduledDate = formatDate(defaultScheduledAt),
                scheduledTime = formatTime(defaultScheduledAt)
            )
        )
    }

    private fun updateStateWithPreviews(transform: (ReminderFormUiState) -> ReminderFormUiState) {
        _uiState.update { withPreviews(transform(it)) }
    }

    private fun updateState(transform: (ReminderFormUiState) -> ReminderFormUiState) {
        _uiState.update { transform(it) }
    }

    private fun withPreviews(state: ReminderFormUiState): ReminderFormUiState {
        val scheduledAt = parseScheduledInstant(state.scheduledDate, state.scheduledTime)
            ?: return state.copy(
                nextOccurrencesPreview = emptyList(),
                cadencePreview = emptyList(),
                selectedCadenceLabel = "",
                previewError = "Set a valid date and time to preview."
            )

        val cadenceType = cadenceTypeForState(state)
        val customOffsets = cadenceCustomOffsetsForState(state)
        val selectedCadenceLabel = cadenceType.name.lowercase().replaceFirstChar { it.uppercase() }
        val cadenceTimes = cadenceEngine
            .generateNotificationTimes(scheduledAt, cadenceType, customOffsets)
            .distinct()
            .sorted()

        val cadencePreview = cadenceTimes.map { instant ->
            val label = if (instant == scheduledAt) "Due" else "Alert"
            "$label | ${formatPreviewInstant(instant, state.use24HourFormat)}"
        }

        val recurrenceRule = buildRecurrenceRule(state, scheduledAt)
        val occurrences = if (state.type == ReminderType.ONE_SHOT || recurrenceRule == null) {
            listOf(formatPreviewInstant(scheduledAt, state.use24HourFormat))
        } else {
            val referenceZone = when (state.timezonePolicy) {
                TimezonePolicy.WALL_CLOCK_LOCAL -> ZoneId.systemDefault()
                TimezonePolicy.ABSOLUTE_INSTANT -> ZoneOffset.UTC
            }
            val previewOccurrences = recurrenceEngine.generateOccurrences(
                startDate = scheduledAt.atZone(referenceZone).toLocalDate(),
                recurrenceRule = recurrenceRule,
                timezonePolicy = state.timezonePolicy,
                timeOfDay = scheduledAt.atZone(referenceZone).toLocalTime(),
                count = 5
            )
            previewOccurrences.map { formatPreviewInstant(it.toInstant(), state.use24HourFormat) }
        }

        return state.copy(
            selectedCadenceLabel = selectedCadenceLabel,
            nextOccurrencesPreview = occurrences,
            cadencePreview = cadencePreview,
            previewError = null
        )
    }

    private fun cadenceTypeForState(state: ReminderFormUiState): CadencePresetType {
        val raw = when {
            state.type == ReminderType.ONE_SHOT -> state.defaultOneShotCadence
            state.recurrenceUnit == RecurrenceUnit.YEARLY -> state.defaultYearlyCadence
            else -> state.defaultMonthlyCadence
        }.trim()
        return when (raw.lowercase()) {
            "gentle" -> CadencePresetType.GENTLE
            "strict" -> CadencePresetType.STRICT
            "custom" -> CadencePresetType.CUSTOM
            else -> CadencePresetType.NORMAL
        }
    }

    private fun cadenceCustomOffsetsForState(state: ReminderFormUiState): List<Long>? {
        val raw = when {
            state.type == ReminderType.ONE_SHOT -> state.customOneShotCadenceOffsets
            state.recurrenceUnit == RecurrenceUnit.YEARLY -> state.customYearlyCadenceOffsets
            else -> state.customMonthlyCadenceOffsets
        }
        return CadenceOffsetCodec.parse(raw)
    }

    private fun buildRecurrenceRule(
        state: ReminderFormUiState,
        scheduledAt: Instant
    ): RecurrenceRule? {
        if (state.type != ReminderType.RECURRING) return null

        val interval = state.recurrenceInterval.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val referenceZone = when (state.timezonePolicy) {
            TimezonePolicy.WALL_CLOCK_LOCAL -> ZoneId.systemDefault()
            TimezonePolicy.ABSOLUTE_INSTANT -> ZoneOffset.UTC
        }
        val scheduledLocalDate = scheduledAt.atZone(referenceZone).toLocalDate()
        return RecurrenceRule(
            interval = interval,
            unit = state.recurrenceUnit,
            byDay = if (state.recurrenceUnit == RecurrenceUnit.WEEKLY) {
                listOf(mapDayOfWeek(scheduledLocalDate.dayOfWeek))
            } else {
                null
            },
            dayOfMonth = when (state.recurrenceUnit) {
                RecurrenceUnit.MONTHLY, RecurrenceUnit.YEARLY -> scheduledLocalDate.dayOfMonth
                else -> null
            },
            monthOfYear = if (state.recurrenceUnit == RecurrenceUnit.YEARLY) {
                scheduledLocalDate.monthValue
            } else {
                null
            },
            endDate = null,
            advancedType = state.advancedRecurrenceType,
            nthWeekday = state.nthWeekday,
            nthWeek = if (state.advancedRecurrenceType == AdvancedRecurrenceType.NTH_WEEKDAY_OF_MONTH) {
                state.nthWeek
            } else {
                null
            }
        )
    }

    private fun defaultScheduledAt(): Instant {
        return Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES)
    }

    private fun formatDate(value: Instant): String {
        return value.atZone(ZoneId.systemDefault()).toLocalDate().toString()
    }

    private fun formatTime(value: Instant): String {
        return value.atZone(ZoneId.systemDefault()).toLocalTime().format(TIME_FORMATTER)
    }

    private fun formatPreviewInstant(value: Instant, use24h: Boolean): String {
        val pattern = if (use24h) "EEE, MMM d yyyy HH:mm" else "EEE, MMM d yyyy h:mm a"
        return value
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    private fun parseScheduledInstant(date: String, time: String): Instant? {
        return runCatching {
            val parsedDate = LocalDate.parse(date.trim())
            val parsedTime = LocalTime.parse(time.trim(), TIME_FORMATTER)
            parsedDate.atTime(parsedTime).atZone(ZoneId.systemDefault()).toInstant()
        }.getOrNull()
    }

    private fun mapDayOfWeek(day: java.time.DayOfWeek): DayOfWeek {
        return when (day) {
            java.time.DayOfWeek.MONDAY -> DayOfWeek.MONDAY
            java.time.DayOfWeek.TUESDAY -> DayOfWeek.TUESDAY
            java.time.DayOfWeek.WEDNESDAY -> DayOfWeek.WEDNESDAY
            java.time.DayOfWeek.THURSDAY -> DayOfWeek.THURSDAY
            java.time.DayOfWeek.FRIDAY -> DayOfWeek.FRIDAY
            java.time.DayOfWeek.SATURDAY -> DayOfWeek.SATURDAY
            java.time.DayOfWeek.SUNDAY -> DayOfWeek.SUNDAY
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

data class ReminderFormUiState(
    val isEditMode: Boolean = false,
    val reminderId: String? = null,
    val title: String = "",
    val notes: String = "",
    val category: String = "Other",
    val type: ReminderType = ReminderType.ONE_SHOT,
    val priority: ReminderPriority = ReminderPriority.NORMAL,
    val timezonePolicy: TimezonePolicy = TimezonePolicy.WALL_CLOCK_LOCAL,
    val recurrenceUnit: RecurrenceUnit = RecurrenceUnit.MONTHLY,
    val advancedRecurrenceType: AdvancedRecurrenceType? = null,
    val nthWeek: Int = 1,
    val nthWeekday: DayOfWeek = DayOfWeek.MONDAY,
    val recurrenceInterval: String = "1",
    val scheduledDate: String = LocalDate.now().toString(),
    val scheduledTime: String = LocalTime.now().withSecond(0).withNano(0).format(DateTimeFormatter.ofPattern("HH:mm")),
    val tags: List<String> = emptyList(),
    val tagsInput: String = "",
    val isSticky: Boolean = false,
    val quickActionType: QuickActionType? = null,
    val quickActionData: String = "",
    val notificationSound: ReminderSound = ReminderSound.DEFAULT,
    val checklistInput: String = "",
    val checklistItems: List<ChecklistItemDraft> = emptyList(),
    val attachments: List<AttachmentDraft> = emptyList(),
    val defaultOneShotCadence: String = "normal",
    val defaultMonthlyCadence: String = "normal",
    val defaultYearlyCadence: String = "strict",
    val customOneShotCadenceOffsets: String = CadenceOffsetCodec.DEFAULT_ONE_SHOT,
    val customMonthlyCadenceOffsets: String = CadenceOffsetCodec.DEFAULT_MONTHLY,
    val customYearlyCadenceOffsets: String = CadenceOffsetCodec.DEFAULT_YEARLY,
    val selectedCadenceLabel: String = "",
    val nextOccurrencesPreview: List<String> = emptyList(),
    val cadencePreview: List<String> = emptyList(),
    val previewError: String? = null,
    val isSaving: Boolean = false,
    val use24HourFormat: Boolean = false
)

sealed interface ReminderFormEvent {
    data class Saved(val isNewReminder: Boolean, val reminderId: String) : ReminderFormEvent
    data class Message(val value: String) : ReminderFormEvent
}
