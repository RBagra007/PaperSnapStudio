package com.papersnap.studio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.papersnap.studio.core.ParsedBusinessCard

@Composable
fun BusinessCardDialog(
    initialCard: ParsedBusinessCard,
    onDismiss: () -> Unit,
    onSaveToContacts: (ParsedBusinessCard) -> Unit,
    onShareVCard: (ParsedBusinessCard) -> Unit
) {
    var name by remember(initialCard) { mutableStateOf(initialCard.name) }
    var jobTitle by remember(initialCard) { mutableStateOf(initialCard.jobTitle) }
    var company by remember(initialCard) { mutableStateOf(initialCard.company) }
    var phonesText by remember(initialCard) { mutableStateOf(initialCard.phones.joinToString(", ")) }
    var emailsText by remember(initialCard) { mutableStateOf(initialCard.emails.joinToString(", ")) }
    var website by remember(initialCard) { mutableStateOf(initialCard.website) }
    var address by remember(initialCard) { mutableStateOf(initialCard.address) }

    fun buildCard() = ParsedBusinessCard(
        name = name.trim(),
        jobTitle = jobTitle.trim(),
        company = company.trim(),
        phones = phonesText.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        emails = emailsText.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        website = website.trim(),
        address = address.trim()
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Visiting Card Contact") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!initialCard.hasAnyField) {
                    Text(
                        "Run OCR first for auto-fill, or enter contact details manually below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = jobTitle,
                    onValueChange = { jobTitle = it },
                    label = { Text("Job Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = company,
                    onValueChange = { company = it },
                    label = { Text("Company") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phonesText,
                    onValueChange = { phonesText = it },
                    label = { Text("Phone(s) — comma separated") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emailsText,
                    onValueChange = { emailsText = it },
                    label = { Text("Email(s) — comma separated") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = website,
                    onValueChange = { website = it },
                    label = { Text("Website") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onShareVCard(buildCard()) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Share .vcf")
                    }
                    Button(
                        onClick = { onSaveToContacts(buildCard()) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Contact")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
