package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.NoteCategoryDoc
import com.example.data.StudyNoteDoc
import com.example.ui.components.EmeraldCard
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.theme.NoorStudyThemeTokens
import com.example.util.IndiaTime
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NotepadScreen(
    categories: List<NoteCategoryDoc>,
    notes: List<StudyNoteDoc>,
    activeFilter: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (NoteCategoryDoc) -> Unit,
    onSaveNote: (existingId: String?, category: String, title: String, text: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    var inlineCategoryInput by rememberSaveable { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<StudyNoteDoc?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }

    val categoryNames = remember(categories) { categories.map { it.name } }

    val noteCountsByCategory = remember(notes) {
        notes.groupingBy { it.category }.eachCount()
    }

    val filteredNotes = remember(notes, activeFilter, searchQuery) {
        val byCat = if (activeFilter == "All") notes else notes.filter { it.category == activeFilter }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            byCat
        } else {
            byCat.filter { note ->
                note.title.contains(q, ignoreCase = true) ||
                    note.text.contains(q, ignoreCase = true) ||
                    note.category.contains(q, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Search Bar + "+ New Note" CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmeraldTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = stringResource(R.string.placeholder_search_notes),
                cornerRadius = 14.dp,
                minHeight = 48.dp,
                backgroundColor = colors.cardSurface,
                borderColor = colors.cardBorder,
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_notes_input"),
                leadingContent = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search_notes),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingContent = if (searchQuery.isNotEmpty()) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onSearchQueryChange("") }
                        )
                    }
                } else {
                    null
                }
            )

            GoldButton(
                onClick = {
                    editingNote = null
                    showNoteDialog = true
                },
                cornerRadius = 14.dp,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.testTag("new_note_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.btn_new_note),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Categories Card (Inline Add + Filter Pills with counts & close icon)
        EmeraldCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_categories),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )

                EmeraldTextField(
                    value = inlineCategoryInput,
                    onValueChange = { inlineCategoryInput = it },
                    placeholder = stringResource(R.string.placeholder_new_category),
                    cornerRadius = 10.dp,
                    minHeight = 40.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inline_category_input")
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.buttonSurface)
                        .border(1.dp, colors.buttonBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            val trimmed = inlineCategoryInput.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddCategory(trimmed)
                                inlineCategoryInput = ""
                            }
                        }
                        .defaultMinSize(minHeight = 40.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("inline_add_category_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.btn_add_short),
                        color = colors.gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryFilterPill(
                    label = stringResource(R.string.filter_all_notes, notes.size),
                    active = activeFilter == "All",
                    onClick = { onSelectFilter("All") },
                    onRemove = null,
                    modifier = Modifier.testTag("filter_pill_all")
                )

                categories.forEach { cat ->
                    val count = noteCountsByCategory[cat.name] ?: 0
                    CategoryFilterPill(
                        label = "${cat.name} ($count)",
                        active = activeFilter == cat.name,
                        onClick = { onSelectFilter(cat.name) },
                        onRemove = { onDeleteCategory(cat) },
                        modifier = Modifier.testTag(
                            "filter_pill_${cat.name.lowercase(Locale.US).replace(" ", "_")}"
                        )
                    )
                }
            }
        }

        // Dashed Empty State or Notes List
        if (filteredNotes.isEmpty()) {
            DashedEmptyNotesBox(
                modifier = Modifier.testTag("empty_notes_message")
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                filteredNotes.forEach { note ->
                    NoteItemCard(
                        note = note,
                        onEdit = {
                            editingNote = note
                            showNoteDialog = true
                        },
                        onDelete = { onDeleteNote(note.id) }
                    )
                }
            }
        }
    }

    if (showNoteDialog) {
        val defaultCat = when {
            editingNote != null -> editingNote!!.category
            activeFilter != "All" && activeFilter in categoryNames -> activeFilter
            else -> categoryNames.firstOrNull() ?: "General"
        }
        NoteEditorDialog(
            existingNote = editingNote,
            categories = categoryNames.ifEmpty { listOf("General") },
            initialCategory = defaultCat,
            onDismiss = { showNoteDialog = false },
            onSave = { cat, title, body ->
                onSaveNote(editingNote?.id, cat, title, body)
                showNoteDialog = false
            }
        )
    }
}

@Composable
private fun CategoryFilterPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val shape = RoundedCornerShape(12.dp)
    val bg = if (active) colors.gold else colors.deepInset
    val border = if (active) colors.gold else colors.insetBorder
    val contentColor = if (active) colors.textOnGold else colors.textPrimary

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 38.dp)
            .padding(
                start = 14.dp,
                end = if (onRemove != null) 10.dp else 14.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
        if (onRemove != null) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_delete_category),
                tint = if (active) colors.textOnGold.copy(alpha = 0.8f) else colors.textSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable(onClick = onRemove)
            )
        }
    }
}

@Composable
private fun DashedEmptyNotesBox(modifier: Modifier = Modifier) {
    val colors = NoorStudyThemeTokens.colors
    val borderColor = colors.heroBorder
    val cornerRadiusDp = 18.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadiusDp))
            .background(colors.deepInset.copy(alpha = 0.7f))
            .drawBehind {
                val stroke = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(cornerRadiusDp.toPx(), cornerRadiusDp.toPx()),
                    style = stroke
                )
            }
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.empty_notes_title),
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_notes_subtitle),
            color = colors.textSecondary,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NoteItemCard(
    note: StudyNoteDoc,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val dateLabel = remember(note.createdAt) {
        val date = note.createdAt?.toDate()
        if (date == null) {
            "Just now"
        } else {
            SimpleDateFormat("d MMM, h:mm a", Locale.US).apply {
                timeZone = IndiaTime.TIME_ZONE
            }.format(date)
                .replace("AM", "am")
                .replace("PM", "pm")
        }
    }

    EmeraldCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier
            .clickable(onClick = onEdit)
            .testTag("note_card_${note.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.goldBadgeFill)
                        .border(1.dp, colors.goldBadgeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = note.category,
                        color = colors.goldBright,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = dateLabel,
                    color = colors.textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_note),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("delete_note_${note.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_delete_note),
                        tint = colors.danger,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (note.title.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note.title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (note.text.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = note.text,
                color = colors.textBody,
                fontSize = 14.5.sp,
                lineHeight = 21.sp
            )
        }
    }
}

@Composable
private fun NoteEditorDialog(
    existingNote: StudyNoteDoc?,
    categories: List<String>,
    initialCategory: String,
    onDismiss: () -> Unit,
    onSave: (category: String, title: String, content: String) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var titleInput by remember { mutableStateOf(existingNote?.title ?: "") }
    var contentInput by remember { mutableStateOf(existingNote?.text ?: "") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        title = {
            Text(
                text = if (existingNote == null) {
                    stringResource(R.string.dialog_new_note_title)
                } else {
                    stringResource(R.string.dialog_edit_note_title)
                },
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.deepInset)
                            .border(1.dp, colors.insetBorder, RoundedCornerShape(12.dp))
                            .clickable { dropdownExpanded = true }
                            .defaultMinSize(minHeight = 46.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("note_category_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedCategory,
                            color = colors.textPrimary,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = stringResource(R.string.cd_select_category),
                            tint = colors.gold,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        containerColor = colors.cardSurface
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = cat,
                                        color = if (cat == selectedCategory) colors.gold else colors.textPrimary,
                                        fontWeight = if (cat == selectedCategory) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    selectedCategory = cat
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                EmeraldTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    placeholder = stringResource(R.string.placeholder_note_title),
                    modifier = Modifier.testTag("note_title_input")
                )

                EmeraldTextField(
                    value = contentInput,
                    onValueChange = { contentInput = it },
                    placeholder = stringResource(R.string.placeholder_note_content),
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.testTag("note_content_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (titleInput.isNotBlank() || contentInput.isNotBlank()) {
                        onSave(selectedCategory, titleInput, contentInput)
                    }
                },
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save_note),
                    color = colors.gold,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colors.textSecondary
                )
            }
        }
    )
}
