package com.example.feature.homework

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.time.DateUtil
import com.example.data.local.HomeworkEntity
import com.example.data.repository.HomeworkRepository
import com.example.data.repository.ScheduleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HomeworkViewModel(
    private val homeworkRepository: HomeworkRepository,
    private val scheduleRepository: ScheduleRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(HomeworkFilter.ALL)
    private val groupMode = MutableStateFlow(HomeworkGroupMode.BY_DATE)
    private val editingItem = MutableStateFlow<HomeworkItemUi?>(null)
    private val draftNote = MutableStateFlow("")

    private val _effects = Channel<HomeworkEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val rawHomeworksFlow = scheduleRepository.observeActiveProfile().flatMapLatest { profile ->
        val pid = profile?.id ?: ScheduleRepository.PLACEHOLDER_PROFILE_ID
        homeworkRepository.observeAllHomeworks(pid)
    }

    private val controlsFlow = combine(query, filter, groupMode, editingItem, draftNote) { q, f, g, edit, draft ->
        Controls(q, f, g, edit, draft)
    }

    val uiState: StateFlow<HomeworkUiState> = combine(rawHomeworksFlow, controlsFlow) { list, ctrl ->
        buildState(list, ctrl)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HomeworkUiState(),
        )

    fun onIntent(intent: HomeworkUiIntent) {
        when (intent) {
            is HomeworkUiIntent.UpdateQuery -> query.value = intent.query
            is HomeworkUiIntent.SelectFilter -> filter.value = intent.filter
            is HomeworkUiIntent.SelectGroupMode -> groupMode.value = intent.mode
            is HomeworkUiIntent.ToggleCompleted -> {
                viewModelScope.launch {
                    homeworkRepository.setCompleted(intent.homeworkId, intent.done)
                }
            }
            is HomeworkUiIntent.OpenNoteEditor -> {
                editingItem.value = intent.item
                draftNote.value = intent.item.personalNote
            }
            is HomeworkUiIntent.UpdateDraftNote -> draftNote.value = intent.text
            HomeworkUiIntent.SaveNote -> {
                val target = editingItem.value ?: return
                val text = draftNote.value
                editingItem.value = null
                viewModelScope.launch {
                    homeworkRepository.updatePersonalNote(target.id, text)
                    _effects.send(
                        HomeworkEffect.ShowMessage(
                            if (text.isBlank()) "Заметка очищена" else "Заметка сохранена",
                        ),
                    )
                }
            }
            HomeworkUiIntent.DismissNoteEditor -> editingItem.value = null
            is HomeworkUiIntent.CopyHomework -> {
                viewModelScope.launch {
                    _effects.send(HomeworkEffect.CopyToClipboard(intent.text))
                    _effects.send(HomeworkEffect.ShowMessage("ДЗ скопировано"))
                }
            }
            is HomeworkUiIntent.OpenLibraryPreview -> {
                viewModelScope.launch {
                    _effects.send(
                        HomeworkEffect.ShowMessage("Библиотека МЭШ (${intent.subject}) откроется после подключения живого токена"),
                    )
                }
            }
        }
    }

    private fun buildState(
        allItems: List<HomeworkEntity>,
        ctrl: Controls,
    ): HomeworkUiState {
        val total = allItems.size
        val completed = allItems.count { it.isCompletedLocal }
        val progress = if (total == 0) 0f else completed.toFloat() / total.toFloat()

        val q = ctrl.query.trim().lowercase()
        val filtered = allItems.filter { item ->
            val matchesFilter = when (ctrl.filter) {
                HomeworkFilter.ALL -> true
                HomeworkFilter.PENDING -> !item.isCompletedLocal
                HomeworkFilter.WITH_FILES -> item.attachmentsCount > 0 || item.hasMeshLink
                HomeworkFilter.TEST_PREP -> item.isTestPrep
            }
            val matchesQuery = q.isEmpty() ||
                item.subject.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.personalNote.lowercase().contains(q)
            matchesFilter && matchesQuery
        }

        val today = DateUtil.todayIso()
        val tomorrow = DateUtil.addDays(today, 1)

        val mapped = filtered.map { entity ->
            val dateLabel = when (entity.lessonDateIso) {
                today -> "Сегодня"
                tomorrow -> "Завтра"
                else -> "${DateUtil.shortWeekday(entity.lessonDateIso)}, ${DateUtil.shortDateHeader(entity.lessonDateIso)}"
            }
            HomeworkItemUi(
                id = entity.id,
                subject = entity.subject,
                dateIso = entity.lessonDateIso,
                dateLabel = dateLabel,
                description = entity.description,
                isCompleted = entity.isCompletedLocal,
                personalNote = entity.personalNote,
                attachmentsCount = entity.attachmentsCount,
                hasMeshLink = entity.hasMeshLink,
                isTestPrep = entity.isTestPrep,
            )
        }

        val sections = when (ctrl.groupMode) {
            HomeworkGroupMode.BY_DATE -> mapped
                .groupBy { it.dateIso }
                .entries
                .sortedBy { it.key }
                .map { (dateIso, group) ->
                    val title = when (dateIso) {
                        today -> "Сегодня"
                        tomorrow -> "Завтра"
                        else -> DateUtil.fullWeekdayAndDate(dateIso)
                    }
                    val pendingCount = group.count { !it.isCompleted }
                    HomeworkSectionUi(
                        key = "date_$dateIso",
                        title = title,
                        subtitle = if (pendingCount == 0) "Всё выполнено" else "Осталось: $pendingCount",
                        items = group,
                    )
                }

            HomeworkGroupMode.BY_SUBJECT -> mapped
                .groupBy { it.subject }
                .entries
                .sortedBy { it.key }
                .map { (subject, group) ->
                    val pendingCount = group.count { !it.isCompleted }
                    HomeworkSectionUi(
                        key = "subj_$subject",
                        title = subject,
                        subtitle = if (pendingCount == 0) "Всё выполнено" else "Осталось: $pendingCount",
                        items = group.sortedBy { it.dateIso },
                    )
                }
        }

        return HomeworkUiState(
            query = ctrl.query,
            filter = ctrl.filter,
            groupMode = ctrl.groupMode,
            totalCount = total,
            completedCount = completed,
            progressFraction = progress,
            sections = sections,
            editingNoteItem = ctrl.editingItem,
            draftNote = ctrl.draftNote,
        )
    }

    private data class Controls(
        val query: String,
        val filter: HomeworkFilter,
        val groupMode: HomeworkGroupMode,
        val editingItem: HomeworkItemUi?,
        val draftNote: String,
    )

    companion object {
        fun factory(
            homeworkRepository: HomeworkRepository,
            scheduleRepository: ScheduleRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeworkViewModel(homeworkRepository, scheduleRepository) as T
            }
        }
    }
}
