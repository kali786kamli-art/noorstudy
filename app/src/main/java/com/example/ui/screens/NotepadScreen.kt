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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.ui.components.NoorButton
import com.example.ui.components.NoorCard
import com.example.ui.components.NoorCardTitle
import com.example.ui.components.NoorTextField
import com.example.ui.theme.NoorStudyThemeTokens
import java.util.Locale

@Composable
fun NotepadScreen(
    categories: List<String>,
    notes: List<NoteEntity>,
    activeFilter: String,
    onSelectFilter: (String) -> Unit,
    onAddCategory: (String) -> Unit,
    onAddNote: (category: String, text: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    var selectedCategory by rememberSaveable { mutableStateOf(categories.firstOrNull() ?: "General") }
    var noteText by rememberSaveable { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var newFolderInput by remember { mutableStateOf("") }

    LaunchedEffect(categories) {
        if (categories.isNotEmpty() && selectedCategory !in categories) {
            selectedCategory = categories.first()
        }
    }

    val filteredNotes = remember(notes, activeFilter) {
        if (activeFilter == "All") notes else notes.filter { it.category == activeFilter }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Add New Note Card
        NoorCard {
            NoorCardTitle(text = stringResource(R.string.add_new_note_title))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.bgInput)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable { dropdownExpanded = true }
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("note_category_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedCategory,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = stringResource(R.string.cd_select_category),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        containerColor = colors.bgCard
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = cat,
                                        color = if (cat == selectedCategory) colors.accent else colors.textPrimary,
                                        fontWeight = if (cat == selectedCategory) FontWeight.SemiBold else FontWeight.Normal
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

                NoorButton(
                    onClick = {
                        newFolderInput = ""
                        showAddFolderDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("add_folder_button")
                ) {
                    Text(
                        text = stringResource(R.string.btn_add_folder),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            NoorTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = stringResource(R.string.placeholder_note_content),
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.testTag("note_content_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            NoorButton(
                onClick = {
                    val trimmed = noteText.trim()
                    if (trimmed.isNotEmpty()) {
                        onAddNote(selectedCategory, trimmed)
                        noteText = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_note_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save_note),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Category Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryPill(
                label = stringResource(R.string.filter_all),
                active = activeFilter == "All",
                onClick = { onSelectFilter("All") },
                modifier = Modifier.testTag("filter_pill_all")
            )
            categories.forEach { cat ->
                CategoryPill(
                    label = cat,
                    active = activeFilter == cat,
                    onClick = { onSelectFilter(cat) },
                    modifier = Modifier.testTag("filter_pill_${cat.lowercase(Locale.US).replace(" ", "_")}")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Notes List or Empty State
        if (filteredNotes.isEmpty()) {
            Text(
                text = stringResource(R.string.empty_notes_message),
                color = colors.textSecondary,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
                    .testTag("empty_notes_message")
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                filteredNotes.forEach { note ->
                    NoteItemCard(
                        note = note,
                        onDelete = { onDeleteNote(note.id) }
                    )
                }
            }
        }
    }

    if (showAddFolderDialog) {
        AlertDialog(
            onDismissRequest = { showAddFolderDialog = false },
            containerColor = colors.bgCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = stringResource(R.string.dialog_new_folder_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.dialog_new_folder_prompt),
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                    NoorTextField(
                        value = newFolderInput,
                        onValueChange = { newFolderInput = it },
                        placeholder = "Ct 3 - Maths",
                        modifier = Modifier.testTag("new_folder_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newFolderInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddCategory(trimmed)
                            selectedCategory = trimmed
                        }
                        showAddFolderDialog = false
                    },
                    modifier = Modifier.testTag("confirm_add_folder")
                ) {
                    Text(stringResource(R.string.action_add), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFolderDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun CategoryPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val bgColor = if (active) colors.accent else colors.bgInput
    val textColor = if (active) colors.onAccent else colors.textSecondary
    val borderColor = if (active) colors.accent else colors.border

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 36.dp)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun NoteItemCard(
    note: NoteEntity,
    onDelete: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgInput)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(14.dp)
            .testTag("note_card_${note.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = note.category.uppercase(Locale.US),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.btn_delete_note),
                fontSize = 13.5.sp,
                color = colors.danger,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("delete_note_${note.id}")
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = note.text,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = colors.textPrimary
        )
    }
}
