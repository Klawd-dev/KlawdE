package com.example.feature.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.time.DateUtil
import com.example.data.local.AppPreferences
import com.example.data.local.BellSlotEntity
import com.example.data.local.CampusSnapshot
import com.example.data.local.GradeEntity
import com.example.data.local.HomeworkEntity
import com.example.data.local.LessonEntity
import com.example.data.repository.DayScheduleSnapshot
import com.example.data.repository.ScheduleRepository
import com.example.data.repository.SyncOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModel(
    private val repository: ScheduleRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val todayIso = DateUtil.todayIso()
    private val selectedDateIso = MutableStateFlow(todayIso)
    private val expandedLessonIds = MutableStateFlow<Set<String>>(emptySet())
    private val isSyncing = MutableStateFlow(false)
    private val offlineMessage = MutableStateFlow<String?>(null)
    private val showBellSheet = MutableStateFlow(false)

    private val _effects = Channel<ScheduleEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var refreshJob: Job? = null

    /** Emits current seconds-of-day every second for jitter-free tabular countdowns. */
    private val clockTicker = flow {
        while (true) {
            emit(DateUtil.currentSecondsOfDay())
            delay(1_000L)
        }
    }

    private val daySnapshotFlow = selectedDateIso.flatMapLatest { dateIso ->
        repository.observeActiveProfile().flatMapLatest { profile ->
            val pid = profile?.id ?: ScheduleRepository.PLACEHOLDER_PROFILE_ID
            repository.observeDaySchedule(pid, dateIso)
        }
    }

    private val campusSnapshotFlow = repository.observeActiveProfile()
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) {
                flowOf(CampusSnapshot() to false)
            } else {
                combine(
                    repository.observeCampusSnapshot(pid),
                    repository.observeBillingSynced(pid),
                ) { snap, synced -> snap to synced }
            }
        }

    private val auxFlow = combine(
        expandedLessonIds,
        isSyncing,
        offlineMessage,
        showBellSheet,
        repository.observeBellSlots(),
    ) { expanded, syncing, offline, bellVisible, bells ->
        AuxUiBundle(expanded, syncing, offline, bellVisible, bells)
    }

    val uiState: StateFlow<ScheduleUiState> = combine(
        selectedDateIso,
        daySnapshotFlow,
        clockTicker,
        auxFlow,
        campusSnapshotFlow,
    ) { dateIso, snapshot, nowSeconds, aux, (campus, billingSynced) ->
        buildUiState(
            selectedDateIso = dateIso,
            snapshot = snapshot,
            nowSeconds = nowSeconds,
            aux = aux,
            campus = campus,
            billingSynced = billingSynced,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ScheduleUiState(
            selectedDateIso = todayIso,
            headerTitle = "Сегодня",
            headerSubtitle = DateUtil.fullWeekdayAndDate(todayIso),
            weekDays = buildWeekChips(todayIso),
        ),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeededForColdStart(todayIso)
            triggerSync(todayIso, force = false)
        }
        viewModelScope.launch {
            repository.observeActiveProfile()
                .map { it?.id }
                .distinctUntilChanged()
                .collect { pid ->
                    if (!pid.isNullOrBlank() && pid != ScheduleRepository.PLACEHOLDER_PROFILE_ID) {
                        runCatching { repository.fetchCampusData(pid, todayIso) }
                    }
                }
        }
    }

    fun onIntent(intent: ScheduleUiIntent) {
        when (intent) {
            is ScheduleUiIntent.SelectDate -> {
                selectedDateIso.value = intent.dateIso
                expandedLessonIds.value = emptySet()
                triggerSync(intent.dateIso, force = false)
            }
            ScheduleUiIntent.JumpToToday -> {
                val nowToday = DateUtil.todayIso()
                selectedDateIso.value = nowToday
                expandedLessonIds.value = emptySet()
                triggerSync(nowToday, force = false)
            }
            is ScheduleUiIntent.ShiftWeek -> {
                val nextDate = DateUtil.addDays(selectedDateIso.value, intent.deltaWeeks * 7)
                selectedDateIso.value = nextDate
                expandedLessonIds.value = emptySet()
                triggerSync(nextDate, force = false, fullWeek = true)
            }
            is ScheduleUiIntent.ToggleLessonExpanded -> {
                expandedLessonIds.update { current ->
                    if (intent.lessonId in current) current - intent.lessonId else current + intent.lessonId
                }
            }
            is ScheduleUiIntent.ToggleHomeworkDone -> {
                viewModelScope.launch {
                    repository.toggleHomeworkCompleted(intent.homeworkId, intent.done)
                }
            }
            is ScheduleUiIntent.CopyHomeworkText -> {
                viewModelScope.launch {
                    _effects.send(ScheduleEffect.CopyToClipboard(intent.text))
                    _effects.send(ScheduleEffect.ShowMessage("ДЗ скопировано"))
                }
            }
            ScheduleUiIntent.Refresh -> {
                triggerSync(selectedDateIso.value, force = true, fullWeek = true)
            }
            is ScheduleUiIntent.SetBellSheetVisible -> {
                showBellSheet.value = intent.visible
            }
        }
    }

    private fun triggerSync(dateIso: String, force: Boolean, fullWeek: Boolean = false) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            isSyncing.value = true
            try {
                val pid = repository.getActiveProfileIdOrDefault()
                val outcome = if (fullWeek) {
                    repository.refreshWeek(pid, dateIso, force = force)
                } else {
                    repository.refreshDay(pid, dateIso, force = force)
                }
                when (outcome) {
                    is SyncOutcome.Updated -> {
                        offlineMessage.value = null
                        if (force) {
                            _effects.send(ScheduleEffect.ShowMessage("Расписание недели обновлено"))
                        }
                    }
                    is SyncOutcome.OfflineFallback -> {
                        offlineMessage.value = outcome.reason
                    }
                    SyncOutcome.SkippedFresh -> {
                        offlineMessage.value = null
                    }
                }
            } finally {
                isSyncing.value = false
            }
        }
    }

    private fun buildUiState(
        selectedDateIso: String,
        snapshot: DayScheduleSnapshot,
        nowSeconds: Int,
        aux: AuxUiBundle,
        campus: CampusSnapshot,
        billingSynced: Boolean,
    ): ScheduleUiState {
        val currentToday = DateUtil.todayIso()
        val isToday = selectedDateIso == currentToday
        val hwByLesson = snapshot.homeworks.associateBy(HomeworkEntity::lessonId)
        val gradesByLesson = snapshot.grades.groupBy(GradeEntity::lessonId)

        val lessonsUi = snapshot.lessons.map { entity ->
            val startSec = entity.startMinutes * 60
            val endSec = entity.endMinutes * 60
            val timing = when {
                !isToday -> if (selectedDateIso < currentToday) LessonTimingState.PAST else LessonTimingState.UPCOMING
                nowSeconds >= endSec -> LessonTimingState.PAST
                nowSeconds in startSec until endSec -> LessonTimingState.LIVE
                else -> LessonTimingState.UPCOMING
            }
            val status = when (entity.status) {
                "SUBSTITUTED" -> LessonStatusUi.SUBSTITUTED
                "CANCELLED" -> LessonStatusUi.CANCELLED
                else -> LessonStatusUi.NORMAL
            }
            val hw = hwByLesson[entity.id]?.let {
                HomeworkPreviewUi(
                    id = it.id,
                    description = it.description,
                    isCompleted = it.isCompletedLocal,
                    attachmentsCount = it.attachmentsCount,
                    hasMeshLink = it.hasMeshLink,
                    isTestPrep = it.isTestPrep,
                )
            }
            val gradeBadges = gradesByLesson[entity.id].orEmpty().map { g ->
                GradeBadgeUi(
                    id = g.id,
                    value = g.value,
                    weight = g.weight,
                    workType = g.workType,
                    teacherComment = g.teacherComment,
                )
            }
            LessonItemUi(
                id = entity.id,
                orderNumber = entity.orderNumber,
                subject = entity.subject,
                shortSubject = entity.shortSubject,
                teacher = entity.teacher,
                room = entity.room,
                building = entity.building,
                topic = entity.topic,
                startTimeFormatted = DateUtil.formatMinutes(entity.startMinutes),
                endTimeFormatted = DateUtil.formatMinutes(entity.endMinutes),
                startMinutes = entity.startMinutes,
                endMinutes = entity.endMinutes,
                status = status,
                statusNote = entity.statusNote,
                timingState = timing,
                isControlWork = entity.isControlWork,
                hasMeshLibraryMaterial = entity.hasMeshLibraryMaterial,
                homework = hw,
                grades = gradeBadges,
                isExpanded = entity.id in aux.expandedIds,
            )
        }

        val liveHero = if (isToday) buildLiveHero(snapshot.lessons, nowSeconds) else null

        val headerTitle = when (selectedDateIso) {
            currentToday -> "Сегодня"
            DateUtil.addDays(currentToday, 1) -> "Завтра"
            DateUtil.addDays(currentToday, -1) -> "Вчера"
            else -> DateUtil.shortDateHeader(selectedDateIso)
        }

        val bellsUi = aux.bellSlots.map { slot ->
            val breakLabel = if (slot.breakMinutesAfter > 0) {
                "Перемена ${slot.breakMinutesAfter} мин"
            } else {
                "Конец учебного дня"
            }
            BellSlotUi(
                orderNumber = slot.orderNumber,
                timeRangeFormatted = "${DateUtil.formatMinutes(slot.startMinutes)} – ${DateUtil.formatMinutes(slot.endMinutes)}",
                breakCaption = breakLabel,
            )
        }

        val activeDayLessons = snapshot.lessons.filter { it.status != "CANCELLED" }
        val timeSpan = if (activeDayLessons.isNotEmpty()) {
            val firstStart = activeDayLessons.minOf { it.startMinutes }
            val lastEnd = activeDayLessons.maxOf { it.endMinutes }
            "${DateUtil.formatMinutes(firstStart)}–${DateUtil.formatMinutes(lastEnd)}"
        } else {
            "—"
        }
        val hwDone = snapshot.homeworks.count { it.isCompletedLocal }
        val hwTotal = snapshot.homeworks.size

        val profile = snapshot.profile
        val avgVal = profile?.averageGrade ?: 0f
        val effectiveBalance = campus.balanceRub ?: profile?.moskvenokBalanceRub ?: 0
        val hasBalance = campus.balanceRub != null || billingSynced || (profile?.moskvenokBalanceRub ?: 0) != 0
        val menuDaysCount = campus.canteenMenu.map { it.dateIso }.filter { it.isNotBlank() }.distinct().size
        return ScheduleUiState(
            selectedDateIso = selectedDateIso,
            headerTitle = headerTitle,
            headerSubtitle = DateUtil.fullWeekdayAndDate(selectedDateIso),
            profileShortName = profile?.shortName ?: "МЭШ",
            classLabel = profile?.className?.substringBefore(" •") ?: "Аккаунт",
            averageGradeFormatted = if (avgVal > 0f) String.format(Locale.US, "%.2f", avgVal) else "—",
            isSyncing = aux.isSyncing,
            offlineBannerMessage = aux.offlineMessage,
            lastSyncTimeFormatted = DateUtil.formatClockFromEpoch(snapshot.syncMeta?.lastSyncedEpochMs ?: 0L),
            isTodaySelected = isToday,
            campusBalanceRub = effectiveBalance,
            campusBalanceLoaded = hasBalance,
            campusMenuCount = campus.canteenMenu.size,
            campusMenuDaysCount = menuDaysCount,
            weekDays = buildWeekChips(selectedDateIso),
            liveHero = liveHero,
            lessons = lessonsUi,
            dayHomeworkDone = hwDone,
            dayHomeworkTotal = hwTotal,
            dayTimeSpanLabel = timeSpan,
            bellSlots = bellsUi,
            showBellSheet = aux.showBellSheet,
        )
    }

    private fun buildLiveHero(lessons: List<LessonEntity>, nowSeconds: Int): LiveLessonHeroUi? {
        val activeLessons = lessons.filter { it.status != "CANCELLED" }
        val live = activeLessons.firstOrNull { nowSeconds in (it.startMinutes * 60) until (it.endMinutes * 60) }
        if (live != null) {
            val startSec = live.startMinutes * 60
            val endSec = live.endMinutes * 60
            val total = (endSec - startSec).coerceAtLeast(1)
            val progress = ((nowSeconds - startSec).toFloat() / total).coerceIn(0f, 1f)
            val afterLive = activeLessons.firstOrNull { it.startMinutes >= live.endMinutes }
            return LiveLessonHeroUi(
                lessonId = live.id,
                badgeLabel = "ИДЁТ СЕЙЧАС",
                subject = live.shortSubject,
                room = live.room,
                building = live.building,
                topic = live.topic,
                timeRangeFormatted = "${DateUtil.formatMinutes(live.startMinutes)}–${DateUtil.formatMinutes(live.endMinutes)}",
                countdownFormatted = DateUtil.formatCountdown(endSec - nowSeconds),
                countdownCaption = "до звонка",
                progress = progress,
                isLiveNow = true,
                nextLessonHint = afterLive?.let { "Далее: ${it.shortSubject} • ${DateUtil.formatMinutes(it.startMinutes)}" },
            )
        }

        val upcoming = activeLessons.firstOrNull { nowSeconds < it.startMinutes * 60 } ?: return null
        val waitSec = upcoming.startMinutes * 60 - nowSeconds
        val afterUpcoming = activeLessons.firstOrNull { it.startMinutes >= upcoming.endMinutes }
        return LiveLessonHeroUi(
            lessonId = upcoming.id,
            badgeLabel = "СЛЕДУЮЩИЙ",
            subject = upcoming.shortSubject,
            room = upcoming.room,
            building = upcoming.building,
            topic = upcoming.topic,
            timeRangeFormatted = "${DateUtil.formatMinutes(upcoming.startMinutes)}–${DateUtil.formatMinutes(upcoming.endMinutes)}",
            countdownFormatted = DateUtil.formatCountdown(waitSec),
            countdownCaption = "до начала",
            progress = 0f,
            isLiveNow = false,
            nextLessonHint = afterUpcoming?.let { "Потом: ${it.shortSubject} • ${DateUtil.formatMinutes(it.startMinutes)}" },
        )
    }

    private fun buildWeekChips(selectedDateIso: String): List<DayChipUi> {
        val currentToday = DateUtil.todayIso()
        return DateUtil.weekDatesAround(selectedDateIso).mapIndexed { index, iso ->
            DayChipUi(
                dateIso = iso,
                weekdayShort = DateUtil.shortWeekday(iso),
                dayNumber = DateUtil.dayNumber(iso),
                isSelected = iso == selectedDateIso,
                isToday = iso == currentToday,
                isWeekend = index >= 5,
            )
        }
    }

    private data class AuxUiBundle(
        val expandedIds: Set<String>,
        val isSyncing: Boolean,
        val offlineMessage: String?,
        val showBellSheet: Boolean,
        val bellSlots: List<BellSlotEntity>,
    )

    companion object {
        fun factory(
            repository: ScheduleRepository,
            preferences: AppPreferences,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ScheduleViewModel(repository, preferences) as T
            }
        }
    }
}
