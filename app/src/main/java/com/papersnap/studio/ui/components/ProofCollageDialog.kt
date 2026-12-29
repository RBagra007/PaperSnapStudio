package com.papersnap.studio.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.papersnap.studio.core.CollageLayout
import com.papersnap.studio.core.DocumentPage

@Composable
fun ProofCollageDialog(
    availablePages: List<Pair<String, DocumentPage>>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreateCollage: (List<DocumentPage>, CollageLayout, Boolean) -> Unit
) {
    var layout by remember { mutableStateOf(CollageLayout.TWO_STACKED) }
    var showLabels by remember { mutableStateOf(true) }
    val selectedKeys = remember {
        mutableStateListOf<String>().apply {
            availablePages.take(2).forEach { (label, p) -> add("$label:${p.id}:${p.fileName}") }
        }
    }
    val maxAllowed = when (layout) {
        CollageLayout.TWO_STACKED, CollageLayout.TWO_SIDE_BY_SIDE -> 2
        CollageLayout.THREE_PROOF -> 3
        CollageLayout.FOUR_GRID -> 4
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("A4 Proof Collage Sheet") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Layout", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CollageLayout.entries.forEach { option ->
                        FilterChip(
                            selected = layout == option,
                            onClick = {
                                layout = option
                                val cap = when (option) {
                                    CollageLayout.TWO_STACKED, CollageLayout.TWO_SIDE_BY_SIDE -> 2
                                    CollageLayout.THREE_PROOF -> 3
                                    CollageLayout.FOUR_GRID -> 4
                                }
                                while (selectedKeys.size > cap) selectedKeys.removeAt(selectedKeys.lastIndex)
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { showLabels = !showLabels }
                ) {
                    Checkbox(checked = showLabels, onCheckedChange = { showLabels = it })
                    Text("Print page labels below each slot", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Pick 2–$maxAllowed pages (${selectedKeys.size}/$maxAllowed selected)",
                    style = MaterialTheme.typography.labelMedium
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    availablePages.forEach { (docTitle, page) ->
                        val key = "$docTitle:${page.id}:${page.fileName}"
                        val checked = key in selectedKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) {
                                        selectedKeys.remove(key)
                                    } else if (selectedKeys.size < maxAllowed) {
                                        selectedKeys.add(key)
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { want ->
                                    if (!want) selectedKeys.remove(key)
                                    else if (selectedKeys.size < maxAllowed && key !in selectedKeys) selectedKeys.add(key)
                                }
                            )
                            Text(
                                "$docTitle · ${page.name}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && selectedKeys.size >= 2,
                onClick = {
                    val picked = selectedKeys.mapNotNull { key ->
                        availablePages.firstOrNull { (d, p) -> "$d:${p.id}:${p.fileName}" == key }?.second
                    }
                    if (picked.size >= 2) onCreateCollage(picked, layout, showLabels)
                }
            ) {
                Text(if (isBusy) "Building…" else "Create A4 Sheet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
