package com.example.feature.homework

import androidx.compose.runtime.Immutable

enum class HomeworkFilter(val label: String) {
    ALL("Все"),
    PENDING("Невыполненные"),
    WITH_FILES("С файлами"),
    TEST_PREP("Контрольные"),
}

enum class HomeworkGroupMode(val label: String) {
    BY_DATE("По дате"),
    BY_SUBJECT("По предмету"),
}

@Immutable
data class HomeworkItemUi(
    val id: String,
    val subject: String,
    val dateIso: String,
    val dateLabel: String,
    val description: String,
    val isCompleted: Boolean,
    val personalNote: String,
    val attachmentsCount: Int,
    val hasMeshLink: Boolean,
    val isTestPrep: Boolean,
)

@Immutable
data class HomeworkSectionUi(
    val key: String,
    val title: String,
    val subtitle: String,
    val items: List<HomeworkItemUi>,
)

@Immutable
data class HomeworkUiState(
    val query: String = "",
    val filter: HomeworkFilter = HomeworkFilter.ALL,
    val groupMode: HomeworkGroupMode = HomeworkGroupMode.BY_DATE,
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val progressFraction: Float = 0f,
    val sections: List<HomeworkSectionUi> = emptyList(),
    val editingNoteItem: HomeworkItemUi? = null,
    val draftNote: String = "",
)

sealed interface HomeworkUiIntent {
    data class UpdateQuery(val query: String) : HomeworkUiIntent
    data class SelectFilter(val filter: HomeworkFilter) : HomeworkUiIntent
    data class SelectGroupMode(val mode: HomeworkGroupMode) : HomeworkUiIntent
    data class ToggleCompleted(val homeworkId: String, val done: Boolean) : HomeworkUiIntent
    data class OpenNoteEditor(val item: HomeworkItemUi) : HomeworkUiIntent
    data class UpdateDraftNote(val text: String) : HomeworkUiIntent
    data object SaveNote : HomeworkUiIntent
    data object DismissNoteEditor : HomeworkUiIntent
    data class CopyHomework(val text: String) : HomeworkUiIntent
    data class OpenLibraryPreview(val subject: String) : HomeworkUiIntent
}

sealed interface HomeworkEffect {
    data class CopyToClipboard(val text: String) : HomeworkEffect
    data class ShowMessage(val message: String) : HomeworkEffect
}
