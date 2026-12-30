package com.example.feature.homework

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.KlawdEMotion
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape

@Composable
fun HomeworkScreen(
    viewModel: HomeworkViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeworkEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is HomeworkEffect.CopyToClipboard -> {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Домашнее задание", effect.text))
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp),
        ) {
            item(key = "hw_header", contentType = "header") {
                HomeworkHeader(
                    state = state,
                    onToggleGroupMode = { viewModel.onIntent(HomeworkUiIntent.SelectGroupMode(it)) },
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }

            item(key = "hw_search", contentType = "search") {
                HomeworkSearchBar(
                    query = state.query,
                    onQueryChange = { viewModel.onIntent(HomeworkUiIntent.UpdateQuery(it)) },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 4.dp, bottom = 10.dp),
                )
            }

            item(key = "hw_filters", contentType = "filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 14.dp),
                ) {
                    items(
                        items = HomeworkFilter.entries,
                        key = { it.name },
                        contentType = { "filter_chip" },
                    ) { chip ->
                        val selected = chip == state.filter
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.onIntent(HomeworkUiIntent.SelectFilter(chip)) },
                            label = {
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            border = null,
                            modifier = Modifier.testTag("hw_filter_${chip.name.lowercase()}"),
                        )
                    }
                }
            }

            if (state.sections.isEmpty()) {
                item(key = "hw_empty", contentType = "empty") {
                    HomeworkEmptyState(
                        hasFilter = state.filter != HomeworkFilter.ALL || state.query.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                    )
                }
            } else {
                state.sections.forEach { section ->
                    item(key = "sec_${section.key}", contentType = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(top = 12.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = section.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    itemsIndexed(
                        items = section.items,
                        key = { _, item -> "${section.key}_${item.id}" },
                        contentType = { _, _ -> "hw_card" },
                    ) { index, item ->
                        HomeworkCard(
                            item = item,
                            index = index,
                            totalCount = section.items.size,
                            showDateBadge = state.groupMode == HomeworkGroupMode.BY_SUBJECT,
                            onToggleDone = {
                                viewModel.onIntent(
                                    HomeworkUiIntent.ToggleCompleted(item.id, !item.isCompleted),
                                )
                            },
                            onCopy = { viewModel.onIntent(HomeworkUiIntent.CopyHomework(item.description)) },
                            onEditNote = { viewModel.onIntent(HomeworkUiIntent.OpenNoteEditor(item)) },
                            onOpenLibrary = { viewModel.onIntent(HomeworkUiIntent.OpenLibraryPreview(item.subject)) },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = if (index == section.items.lastIndex) 4.dp else 4.dp),
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            )
        }

        state.editingNoteItem?.let { item ->
            HomeworkNoteBottomSheet(
                subject = item.subject,
                draftNote = state.draftNote,
                onDraftChange = { viewModel.onIntent(HomeworkUiIntent.UpdateDraftNote(it)) },
                onSave = { viewModel.onIntent(HomeworkUiIntent.SaveNote) },
                onDismiss = { viewModel.onIntent(HomeworkUiIntent.DismissNoteEditor) },
            )
        }
    }
}

@Composable
private fun HomeworkHeader(
    state: HomeworkUiState,
    onToggleGroupMode: (HomeworkGroupMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction,
        animationSpec = KlawdEMotion.EffectsFloat,
        label = "hwProgress",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Домашние задания",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onBackground,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Выполнено ${state.completedCount} из ${state.totalCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            // Segmented group-mode switch
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceContainerHigh,
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    HomeworkGroupMode.entries.forEach { mode ->
                        val selected = mode == state.groupMode
                        val bg by animateColorAsState(
                            targetValue = if (selected) colors.primaryContainer else Color.Transparent,
                            label = "grpBg",
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(bg)
                                .clickable { onToggleGroupMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("hw_group_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (mode == HomeworkGroupMode.BY_DATE) "Дата" else "Предмет",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Expressive progress capsule
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = colors.surfaceContainerHighest,
                size = size,
                cornerRadius = radius,
            )
            if (animatedProgress > 0f) {
                drawRoundRect(
                    color = semantic.liveAccent,
                    size = Size(
                        width = (size.width * animatedProgress).coerceAtLeast(size.height),
                        height = size.height,
                    ),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
private fun HomeworkSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = "Поиск по предмету, тексту или заметке",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Очистить поиск",
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        } else {
            null
        },
        shape = RoundedCornerShape(22.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedContainerColor = colors.surfaceContainer,
            focusedBorderColor = colors.primary.copy(alpha = 0.6f),
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hw_search_input"),
    )
}

@Composable
private fun HomeworkCard(
    item: HomeworkItemUi,
    index: Int,
    totalCount: Int,
    showDateBadge: Boolean,
    onToggleDone: () -> Unit,
    onCopy: () -> Unit,
    onEditNote: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current
    val shape = segmentedCardShape(index, totalCount, outerRadius = 26.dp, innerRadius = 6.dp)

    Surface(
        shape = shape,
        color = colors.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hw_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (item.isCompleted) 0.68f else 1f)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleDone()
                    },
                    modifier = Modifier.testTag("hw_check_${item.id}"),
                ) {
                    Icon(
                        imageVector = if (item.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (item.isCompleted) "Снять отметку" else "Отметить выполненным",
                        tint = if (item.isCompleted) semantic.grade5Content else colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.subject,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (showDateBadge) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.surfaceContainerHighest)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = item.dateLabel,
                                    style = TabularTimerStyle.copy(fontSize = 10.sp),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        if (item.isTestPrep) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(semantic.cancelledContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "К/Р",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.cancelledContent,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (item.isCompleted) colors.onSurfaceVariant else colors.onSurface,
                    )

                    if (item.personalNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onEditNote),
                        ) {
                            Text(
                                text = "Заметка: ${item.personalNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }

                    // Bottom chips & action icons
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (item.attachmentsCount > 0) {
                            SmallInfoPill(
                                icon = Icons.Rounded.AttachFile,
                                label = "${item.attachmentsCount} файл.",
                                bg = colors.surfaceContainerHighest,
                                fg = colors.onSurfaceVariant,
                            )
                        }
                        if (item.hasMeshLink) {
                            SmallInfoPill(
                                icon = Icons.Rounded.AutoStories,
                                label = "МЭШ",
                                bg = colors.primaryContainer.copy(alpha = 0.55f),
                                fg = colors.onPrimaryContainer,
                                onClick = onOpenLibrary,
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEditNote()
                            },
                            modifier = Modifier.testTag("hw_note_btn_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = "Личная заметка",
                                tint = if (item.personalNote.isNotBlank()) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(21.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCopy()
                            },
                            modifier = Modifier.testTag("hw_copy_btn_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Скопировать задание",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallInfoPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    bg: Color,
    fg: Color,
    onClick: (() -> Unit)? = null,
) {
    val base = Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(bg)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 8.dp, vertical = 4.dp)

    Row(
        modifier = base,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
        )
    }
}

@Composable
private fun HomeworkEmptyState(
    hasFilter: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (hasFilter) "Ничего не найдено" else "Заданий пока нет",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (hasFilter) "Попробуйте сбросить фильтр или изменить запрос" else "Отличное время передохнуть",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeworkNoteBottomSheet(
    subject: String,
    draftNote: String,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Личная заметка",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
            )
            Text(
                text = "$subject • хранится только локально",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = draftNote,
                onValueChange = onDraftChange,
                minLines = 3,
                maxLines = 6,
                placeholder = {
                    Text("Например: уточнить №18.21 у учителя, принести чертёжную бумагу")
                },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hw_note_editor_input"),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("hw_note_save_button"),
                ) {
                    Text("Сохранить")
                }
            }
        }
    }
}
