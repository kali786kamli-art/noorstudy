package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.StudyFileDoc
import com.example.data.StudyFolderDoc
import com.example.ui.components.EmeraldCard
import com.example.ui.components.EmeraldTextField
import com.example.ui.components.GoldButton
import com.example.ui.components.HeroEmeraldCard
import com.example.ui.theme.NoorStudyThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val FILTER_ALL_FOLDERS = "__ALL__"

@Composable
fun StudyFoldersScreen(
    folders: List<StudyFolderDoc>,
    files: List<StudyFileDoc>,
    onAddFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onAddFile: (
        folderName: String,
        title: String,
        fileType: String,
        uriOrUrl: String,
        localPath: String
    ) -> Unit,
    onDeleteFile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFolderName by rememberSaveable { mutableStateOf(FILTER_ALL_FOLDERS) }
    var newFolderInput by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var showAddLinkDialog by remember { mutableStateOf(false) }
    var viewingNoteFile by remember { mutableStateOf<StudyFileDoc?>(null) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var openErrorNotice by remember { mutableStateOf<String?>(null) }

    val activeFolderName = remember(folders, selectedFolderName) {
        if (selectedFolderName != FILTER_ALL_FOLDERS &&
            folders.any { it.name.equals(selectedFolderName, ignoreCase = true) }
        ) {
            selectedFolderName
        } else {
            folders.firstOrNull()?.name ?: StudyFileDoc.DEFAULT_FOLDER
        }
    }

    LaunchedEffect(openErrorNotice) {
        if (!openErrorNotice.isNullOrBlank()) {
            delay(3000L)
            openErrorNotice = null
        }
    }

    val openFailText = stringResource(R.string.folders_open_error)

    // Zero-permission PDF / Document Picker
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveDocumentDisplayName(context, uri)
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            val fileType = if (mime.contains("pdf", ignoreCase = true) ||
                displayName.endsWith(".pdf", ignoreCase = true)
            ) {
                StudyFileDoc.TYPE_PDF
            } else {
                StudyFileDoc.TYPE_DOC
            }
            onAddFile(
                activeFolderName,
                displayName.ifBlank { "Study Document" },
                fileType,
                uri.toString(),
                ""
            )
        }
    }

    // Zero-permission Android Photo Picker (copied into app-private storage so it stays accessible)
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    copyImageUriToFolderStorage(context, uri)
                }
                if (savedPath != null) {
                    val displayName = resolveDocumentDisplayName(context, uri)
                        .ifBlank { "Study Note Image" }
                    onAddFile(
                        activeFolderName,
                        displayName,
                        StudyFileDoc.TYPE_IMAGE,
                        "",
                        savedPath
                    )
                }
            }
        }
    }

    val fileCountByFolder = remember(files) {
        files.groupingBy { it.folderName.lowercase(Locale.US) }.eachCount()
    }

    val filteredFiles = remember(files, selectedFolderName, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        files.filter { file ->
            val matchesFolder = selectedFolderName == FILTER_ALL_FOLDERS ||
                file.folderName.equals(selectedFolderName, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                file.title.lowercase(Locale.US).contains(q) ||
                file.folderName.lowercase(Locale.US).contains(q) ||
                file.uriOrUrl.lowercase(Locale.US).contains(q) ||
                file.fileType.lowercase(Locale.US).contains(q)
            matchesFolder && matchesQuery
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Folder Bar & Creation Hero Card
        HeroEmeraldCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.folders_header_title),
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = stringResource(R.string.folders_header_subtitle, folders.size, files.size),
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Add New Folder Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmeraldTextField(
                    value = newFolderInput,
                    onValueChange = { newFolderInput = it },
                    placeholder = stringResource(R.string.placeholder_new_folder),
                    singleLine = true,
                    minHeight = 46.dp,
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_folder_input")
                )
                GoldButton(
                    onClick = {
                        val trimmed = newFolderInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddFolder(trimmed)
                            newFolderInput = ""
                        }
                    },
                    cornerRadius = 12.dp,
                    minHeight = 46.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("add_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.folders_add_button),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Folder Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FolderFilterChip(
                    label = stringResource(R.string.folders_filter_all, files.size),
                    selected = selectedFolderName == FILTER_ALL_FOLDERS,
                    onClick = { selectedFolderName = FILTER_ALL_FOLDERS },
                    onDelete = null,
                    modifier = Modifier.testTag("folder_chip_all")
                )

                folders.forEach { folder ->
                    val count = fileCountByFolder[folder.name.lowercase(Locale.US)] ?: 0
                    FolderFilterChip(
                        label = "${folder.name} ($count)",
                        selected = selectedFolderName.equals(folder.name, ignoreCase = true),
                        onClick = { selectedFolderName = folder.name },
                        onDelete = if (folders.size > 1) {
                            {
                                if (selectedFolderName.equals(folder.name, ignoreCase = true)) {
                                    selectedFolderName = FILTER_ALL_FOLDERS
                                }
                                onDeleteFolder(folder.id)
                            }
                        } else {
                            null
                        },
                        modifier = Modifier.testTag("folder_chip_${folder.id}")
                    )
                }
            }
        }

        // Quick Upload & Save Actions Card
        EmeraldCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = stringResource(R.string.folders_saving_to_label, activeFolderName),
                color = colors.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FolderActionButton(
                    icon = Icons.Outlined.Description,
                    label = stringResource(R.string.folders_action_note),
                    accentColor = colors.amber,
                    accentBg = colors.amberSurface,
                    onClick = { showAddNoteDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("folder_add_note_button")
                )
                FolderActionButton(
                    icon = Icons.Outlined.UploadFile,
                    label = stringResource(R.string.folders_action_pdf_doc),
                    accentColor = Color(0xFFBE185D),
                    accentBg = Color(0xFFFCE7F3),
                    onClick = {
                        runCatching {
                            docPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "text/plain"
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("folder_upload_doc_button")
                )
                FolderActionButton(
                    icon = Icons.Outlined.Image,
                    label = stringResource(R.string.folders_action_image),
                    accentColor = colors.emerald,
                    accentBg = colors.checkFill,
                    onClick = {
                        runCatching {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("folder_upload_image_button")
                )
                FolderActionButton(
                    icon = Icons.Outlined.Link,
                    label = stringResource(R.string.folders_action_link),
                    accentColor = colors.gold,
                    accentBg = colors.goldBadgeFill,
                    onClick = { showAddLinkDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("folder_add_link_button")
                )
            }
        }

        if (!openErrorNotice.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.amberSurface)
                    .border(1.dp, colors.amberBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = openErrorNotice.orEmpty(),
                    color = colors.amber,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Search & Saved Files List
        EmeraldCard(contentPadding = PaddingValues(16.dp)) {
            EmeraldTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(R.string.placeholder_search_files),
                singleLine = true,
                minHeight = 46.dp,
                cornerRadius = 12.dp,
                leadingContent = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search_files),
                        tint = colors.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingContent = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier.testTag("search_study_files_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (filteredFiles.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.deepInset)
                        .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .testTag("study_files_empty_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = Color(0xFFBE185D),
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = stringResource(R.string.folders_empty_title),
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.folders_empty_subtitle),
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredFiles.forEach { item ->
                        StudyFileRow(
                            item = item,
                            onOpen = {
                                val imagePath = item.localPath.ifBlank { item.uriOrUrl }
                                when {
                                    item.uriOrUrl.startsWith(INLINE_NOTE_PREFIX) -> {
                                        viewingNoteFile = item
                                    }
                                    item.fileType == StudyFileDoc.TYPE_IMAGE &&
                                        imagePath.isNotBlank() &&
                                        File(imagePath).exists() -> {
                                        previewImagePath = imagePath
                                    }
                                    else -> {
                                        val opened = openStudyFileExternal(context, item)
                                        if (!opened) {
                                            openErrorNotice = openFailText
                                        }
                                    }
                                }
                            },
                            onDelete = { onDeleteFile(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddNoteDialog) {
        AddFolderNoteDialog(
            folders = folders,
            initialFolderName = activeFolderName,
            onDismiss = { showAddNoteDialog = false },
            onConfirm = { folderName, title, body ->
                onAddFile(
                    folderName,
                    title,
                    StudyFileDoc.TYPE_DOC,
                    "$INLINE_NOTE_PREFIX$body",
                    ""
                )
                showAddNoteDialog = false
            }
        )
    }

    val activeNote = viewingNoteFile
    if (activeNote != null) {
        AlertDialog(
            onDismissRequest = { viewingNoteFile = null },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textBody,
            title = {
                Column {
                    Text(
                        text = activeNote.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = activeNote.folderName,
                        color = colors.gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            text = {
                Text(
                    text = activeNote.uriOrUrl.removePrefix(INLINE_NOTE_PREFIX),
                    color = colors.textBody,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { viewingNoteFile = null }) {
                    Text(
                        text = stringResource(R.string.cd_close),
                        color = colors.gold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    if (showAddLinkDialog) {
        AddStudyLinkDialog(
            folders = folders,
            initialFolderName = activeFolderName,
            onDismiss = { showAddLinkDialog = false },
            onConfirm = { folderName, title, url ->
                onAddFile(
                    folderName,
                    title,
                    StudyFileDoc.TYPE_LINK,
                    url,
                    ""
                )
                showAddLinkDialog = false
            }
        )
    }

    val activePreview = previewImagePath
    if (activePreview != null) {
        StudyImagePreviewDialog(
            imagePath = activePreview,
            onDismiss = { previewImagePath = null }
        )
    }
}

@Composable
private fun FolderFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.gold else colors.buttonSurface)
            .border(
                width = 1.dp,
                color = if (selected) colors.goldBright else colors.buttonBorder,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = if (onDelete != null) 6.dp else 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) colors.textOnGold else colors.textBody,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (onDelete != null) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_delete_folder),
                    tint = if (selected) colors.textOnGold.copy(alpha = 0.85f) else colors.textMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun FolderActionButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    accentBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoorStudyThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.deepInset)
            .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 76.dp)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudyFileRow(
    item: StudyFileDoc,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val (typeIcon, typeColor, typeBg) = when (item.fileType) {
        StudyFileDoc.TYPE_PDF -> Triple(Icons.Outlined.PictureAsPdf, Color(0xFFBE185D), Color(0xFFFCE7F3))
        StudyFileDoc.TYPE_IMAGE -> Triple(Icons.Outlined.Image, colors.emerald, colors.checkFill)
        StudyFileDoc.TYPE_LINK -> Triple(Icons.Outlined.Link, colors.gold, colors.goldBadgeFill)
        else -> Triple(Icons.Outlined.Description, colors.amber, colors.amberSurface)
    }

    val imageCandidatePath = item.localPath.ifBlank { item.uriOrUrl }
    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = imageCandidatePath, key2 = item.fileType) {
        value = if (item.fileType == StudyFileDoc.TYPE_IMAGE &&
            imageCandidatePath.isNotBlank() &&
            File(imageCandidatePath).exists()
        ) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeFile(imageCandidatePath, opts)
                }.getOrNull()
            }
        } else {
            null
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.deepInset)
            .border(1.dp, colors.insetBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)
            .testTag("study_file_item_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val thumbBitmap = thumbnail
        if (thumbBitmap != null) {
            Image(
                bitmap = thumbBitmap.asImageBitmap(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(11.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(typeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = typeIcon,
                    contentDescription = item.fileType,
                    tint = typeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(typeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.fileType,
                        color = typeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = item.folderName,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.fileType == StudyFileDoc.TYPE_LINK && item.uriOrUrl.isNotBlank()) {
                Text(
                    text = item.uriOrUrl.removePrefix("https://").removePrefix("http://"),
                    color = colors.gold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (item.uriOrUrl.startsWith(INLINE_NOTE_PREFIX)) {
                Text(
                    text = item.uriOrUrl.removePrefix(INLINE_NOTE_PREFIX).replace('\n', ' '),
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onOpen,
            modifier = Modifier
                .size(40.dp)
                .testTag("study_file_open_${item.id}")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = stringResource(R.string.cd_open_file),
                tint = colors.gold,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(40.dp)
                .testTag("study_file_delete_${item.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.cd_delete_file),
                tint = colors.danger,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private const val INLINE_NOTE_PREFIX = "note://"

@Composable
private fun AddFolderNoteDialog(
    folders: List<StudyFolderDoc>,
    initialFolderName: String,
    onDismiss: () -> Unit,
    onConfirm: (folderName: String, title: String, body: String) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var chosenFolderName by remember {
        mutableStateOf(
            folders.firstOrNull { it.name.equals(initialFolderName, ignoreCase = true) }?.name
                ?: folders.firstOrNull()?.name
                ?: StudyFileDoc.DEFAULT_FOLDER
        )
    }
    val canSave = title.isNotBlank() && body.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.dialog_add_folder_note_title),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EmeraldTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = stringResource(R.string.placeholder_folder_note_title),
                    modifier = Modifier.testTag("dialog_folder_note_title_input")
                )
                EmeraldTextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = stringResource(R.string.placeholder_folder_note_body),
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.testTag("dialog_folder_note_body_input")
                )
                if (folders.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        folders.forEach { folder ->
                            val selected = folder.name.equals(chosenFolderName, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.gold else colors.deepInset)
                                    .border(
                                        1.dp,
                                        if (selected) colors.goldBright else colors.insetBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { chosenFolderName = folder.name }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = folder.name,
                                    color = if (selected) colors.textOnGold else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (canSave) {
                        onConfirm(chosenFolderName, title.trim(), body.trim())
                    }
                },
                enabled = canSave,
                modifier = Modifier.testTag("dialog_folder_note_save_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save),
                    color = if (canSave) colors.gold else colors.textMuted,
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

@Composable
private fun AddStudyLinkDialog(
    folders: List<StudyFolderDoc>,
    initialFolderName: String,
    onDismiss: () -> Unit,
    onConfirm: (folderName: String, title: String, url: String) -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var chosenFolderName by remember {
        mutableStateOf(
            folders.firstOrNull { it.name.equals(initialFolderName, ignoreCase = true) }?.name
                ?: folders.firstOrNull()?.name
                ?: StudyFileDoc.DEFAULT_FOLDER
        )
    }

    val normalizedUrl = url.trim().let { raw ->
        if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            raw
        } else if (raw.isNotBlank()) {
            "https://$raw"
        } else {
            ""
        }
    }
    val canSave = title.isNotBlank() && normalizedUrl.length > 10

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.dialog_add_link_title),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EmeraldTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = stringResource(R.string.placeholder_link_title),
                    modifier = Modifier.testTag("dialog_link_title_input")
                )
                EmeraldTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = stringResource(R.string.placeholder_link_url),
                    modifier = Modifier.testTag("dialog_link_url_input")
                )

                if (folders.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        folders.forEach { folder ->
                            val selected = folder.name.equals(chosenFolderName, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.gold else colors.deepInset)
                                    .border(
                                        1.dp,
                                        if (selected) colors.goldBright else colors.insetBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { chosenFolderName = folder.name }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = folder.name,
                                    color = if (selected) colors.textOnGold else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (canSave) {
                        onConfirm(
                            chosenFolderName,
                            title.trim(),
                            normalizedUrl
                        )
                    }
                },
                enabled = canSave,
                modifier = Modifier.testTag("dialog_link_save_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_save),
                    color = if (canSave) colors.gold else colors.textMuted,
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

@Composable
private fun StudyImagePreviewDialog(
    imagePath: String,
    onDismiss: () -> Unit
) {
    val colors = NoorStudyThemeTokens.colors
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = imagePath) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(imagePath) }.getOrNull()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.textPrimary.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_open_file),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                )
            } else {
                CircularProgressIndicator(color = colors.gold)
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.cardSurface)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = colors.textPrimary
                )
            }
        }
    }
}

private fun resolveDocumentDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull()?.trim().orEmpty()
}

private fun copyImageUriToFolderStorage(context: Context, uri: Uri): String? {
    return runCatching {
        val dir = File(context.filesDir, "study_folder_images").apply { mkdirs() }
        val target = File(dir, "study_img_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        target.absolutePath
    }.getOrNull()
}

private fun openStudyFileExternal(context: Context, item: StudyFileDoc): Boolean {
    val target = item.uriOrUrl.ifBlank { item.localPath }
    if (target.isBlank()) return false
    return runCatching {
        val parsed = Uri.parse(target)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            if (item.fileType == StudyFileDoc.TYPE_PDF && parsed.scheme == "content") {
                setDataAndType(parsed, "application/pdf")
            } else {
                data = parsed
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
