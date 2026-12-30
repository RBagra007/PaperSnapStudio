package com.papersnap.studio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentFolder
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.core.SavedDocument
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors

val FolderColorPalette = listOf(
    0xFF146B57,
    0xFF1D4ED8,
    0xFFB45309,
    0xFF9D174D,
    0xFF6D28D9,
    0xFF0F766E
)

/**
 * Dialog to list, edit (rename/recolor), delete, and create document folders.
 * Deleting a folder never deletes documents; they safely move back to All (No folder).
 */
@Composable
fun ManageFoldersDialog(
    folders: List<DocumentFolder>,
    documents: List<SavedDocument>,
    onCreateFolder: () -> Unit,
    onEditFolder: (DocumentFolder) -> Unit,
    onDeleteFolder: (DocumentFolder) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<DocumentFolder?>(null) }

    pendingDelete?.let { target ->
        val docCount = documents.count { !it.isTrashed && it.folderId == target.id }
        DeleteFolderConfirmDialog(
            folder = target,
            docCount = docCount,
            onConfirm = {
                pendingDelete = null
                onDeleteFolder(target)
            },
            onDismiss = { pendingDelete = null }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Manage Folders",
                    fontWeight = FontWeight.Bold,
                    color = PaperSnapColors.InkPrimary
                )
                TextButton(onClick = onCreateFolder) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = PaperSnapColors.BrandGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        "New",
                        color = PaperSnapColors.BrandGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Edit or delete any folder below (Bills, IDs, Notes, Receipts, or custom folders). Built-in views like All, Starred, Vault & Trash cannot be deleted.",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = PaperSnapColors.InkMuted
                )
                if (folders.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = PaperSnapColors.CardAlt,
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Text(
                            "No folders yet. Tap + New to create a folder.",
                            fontSize = 12.sp,
                            color = PaperSnapColors.InkMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    folders.forEach { folder ->
                        val docCount = documents.count { !it.isTrashed && !it.isLocked && it.folderId == folder.id }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(11.dp),
                            color = PaperSnapColors.CardAlt,
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(folder.colorHex))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaperSnapColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$docCount doc(s)",
                                        fontSize = 11.sp,
                                        color = PaperSnapColors.InkMuted
                                    )
                                }
                                IconButton(
                                    onClick = { onEditFolder(folder) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Edit ${folder.name}",
                                        tint = PaperSnapColors.BrandGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDelete = folder },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${folder.name}",
                                        tint = PaperSnapColors.DangerRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = onDismiss
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Edit dialog for renaming a folder, changing its dot color, or deleting it.
 * Opened either from Manage Folders or directly by long-pressing any folder chip.
 */
@Composable
fun EditFolderDialog(
    folder: DocumentFolder,
    allFolders: List<DocumentFolder>,
    docCount: Int,
    currentNamingTemplate: String = "",
    onSaveNamingTemplate: (String) -> Unit = {},
    onSave: (newName: String, colorHex: Long) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    var selectedColor by remember(folder.id) { mutableLongStateOf(folder.colorHex) }
    var namingDraft by remember(folder.id, currentNamingTemplate) { mutableStateOf(currentNamingTemplate) }
    var showDeleteConfirm by remember(folder.id) { mutableStateOf(false) }
    var showRgbPicker by remember(folder.id) { mutableStateOf(false) }

    val trimmed = name.trim()
    val isDuplicate = DocumentLibraryCodec.folderNameExists(
        folders = allFolders,
        rawName = trimmed,
        excludeFolderId = folder.id
    )
    val canSave = trimmed.isNotEmpty() && !isDuplicate

    if (showRgbPicker) {
        RgbColorPickerDialog(
            title = "Folder RGB Color",
            initialColorArgb = selectedColor,
            onConfirm = { picked -> selectedColor = picked; showRgbPicker = false },
            onDismiss = { showRgbPicker = false }
        )
    }

    if (showDeleteConfirm) {
        DeleteFolderConfirmDialog(
            folder = folder,
            docCount = docCount,
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Edit folder", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    singleLine = true,
                    label = { Text("Folder name") },
                    isError = isDuplicate,
                    supportingText = if (isDuplicate) {
                        { Text("A folder with this name already exists") }
                    } else null,
                    shape = RoundedCornerShape(10.dp),
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = namingDraft,
                    onValueChange = { namingDraft = it.take(60) },
                    singleLine = true,
                    label = { Text("Auto naming rule (optional)") },
                    placeholder = { Text("e.g. {category}_{date}_{title}", fontSize = 11.sp) },
                    supportingText = { Text("Tokens: {category} {date} {title} {ref} {seq}", fontSize = 10.sp) },
                    shape = RoundedCornerShape(10.dp),
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FolderColorPalette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedColor == hex) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    RgbSwatchButton(
                        selectedColorArgb = selectedColor,
                        onClick = { showRgbPicker = true }
                    )
                }
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = PaperSnapColors.DangerRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        "Delete folder",
                        color = PaperSnapColors.DangerRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSaveNamingTemplate(namingDraft.trim())
                    onSave(trimmed, selectedColor)
                }
            ) {
                Text(
                    "Save",
                    color = if (canSave) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PaperSnapColors.InkPrimary)
            }
        }
    )
}

@Composable
private fun DeleteFolderConfirmDialog(
    folder: DocumentFolder,
    docCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = {
            Text(
                "Delete \"${folder.name}\"?",
                fontWeight = FontWeight.Bold,
                color = PaperSnapColors.InkPrimary
            )
        },
        text = {
            Text(
                text = if (docCount > 0) {
                    "Only the folder will be removed. Its $docCount document(s) will stay safe under All (No folder)."
                } else {
                    "This empty folder will be removed from your folder list."
                },
                fontSize = 12.5.sp,
                color = PaperSnapColors.InkMuted
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = PaperSnapColors.DangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PaperSnapColors.InkPrimary)
            }
        }
    )
}
