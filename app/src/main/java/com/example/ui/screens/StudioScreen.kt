package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssistantPersona
import com.example.data.CURATED_STARTER_PROMPTS
import com.example.data.PROMPT_CATEGORIES
import com.example.data.SavedPrompt
import com.example.data.UiState
import com.example.ui.components.LiquidGlassPillButton
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MotionTilt
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassStrokeSubtle
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianElevated

@Composable
fun StudioScreen(
    savedPromptsState: UiState<List<SavedPrompt>>,
    tilt: MotionTilt,
    lightingIntensity: Float,
    onLaunchPrompt: (String, AssistantPersona) -> Unit,
    onSavePrompt: (promptId: String?, title: String, body: String, category: String) -> Unit,
    onDeletePrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var editingPrompt by remember { mutableStateOf<SavedPrompt?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val savedPrompts = (savedPromptsState as? UiState.Success)?.data.orEmpty()
    val filteredSaved = if (selectedCategory == "All") {
        savedPrompts
    } else {
        savedPrompts.filter { it.category == selectedCategory }
    }
    val filteredStarters = if (selectedCategory == "All") {
        CURATED_STARTER_PROMPTS
    } else {
        CURATED_STARTER_PROMPTS.filter { it.category == selectedCategory }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Prompt Studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HoloIce
                )
                Text(
                    text = "Launch curated flows or craft your own",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            LiquidGlassPillButton(
                onClick = { showCreateDialog = true },
                tilt = tilt,
                lightingIntensity = lightingIntensity,
                modifier = Modifier.testTag("create_prompt_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New prompt",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "New",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // Category Filter Row
        val categories = remember { listOf("All") + PROMPT_CATEGORIES }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            items(categories) { category ->
                val isSelected = selectedCategory == category
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedCategory = category },
                    label = { Text(category) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0x14FFFFFF),
                        labelColor = InkSecondary,
                        selectedContainerColor = HoloCyan.copy(alpha = 0.24f),
                        selectedLabelColor = HoloIce
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = GlassStrokeSubtle,
                        selectedBorderColor = HoloCyan.copy(alpha = 0.65f)
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredSaved.isNotEmpty()) {
                item {
                    Text(
                        text = "YOUR SAVED PROMPTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloCyan,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }

                items(items = filteredSaved, key = { "saved_${it.id}" }) { prompt ->
                    LiquidGlassSurface(
                        onClick = { onLaunchPrompt(prompt.body, AssistantPersona.GENERAL) },
                        tilt = tilt,
                        lightingIntensity = lightingIntensity,
                        accentColor = HoloViolet,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                            .background(HoloViolet.copy(alpha = 0.22f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = prompt.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HoloViolet
                                        )
                                    }
                                    Text(
                                        text = prompt.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = HoloIce,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row {
                                    IconButton(onClick = { editingPrompt = prompt }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit prompt",
                                            tint = InkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDeletePrompt(prompt.id) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete prompt",
                                            tint = ErrorCrimson.copy(alpha = 0.85f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = prompt.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (filteredStarters.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "CURATED BLUEPRINTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloCyan,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                items(items = filteredStarters, key = { it.id }) { starter ->
                    LiquidGlassSurface(
                        onClick = { onLaunchPrompt(starter.body, starter.suggestedPersona) },
                        tilt = tilt,
                        lightingIntensity = lightingIntensity,
                        accentColor = HoloCyan,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(HoloCyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = HoloCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = starter.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = InkPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = starter.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HoloCyan
                                    )
                                }
                                Text(
                                    text = starter.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (filteredSaved.isEmpty() && filteredStarters.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "No prompts in $selectedCategory yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkSecondary
                        )
                        Text(
                            text = "Tap New above to save your first reusable template.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingPrompt != null) {
        PromptEditorDialog(
            existing = editingPrompt,
            onDismiss = {
                showCreateDialog = false
                editingPrompt = null
            },
            onConfirm = { title, body, category ->
                onSavePrompt(editingPrompt?.id, title, body, category)
                showCreateDialog = false
                editingPrompt = null
            }
        )
    }
}

@Composable
private fun PromptEditorDialog(
    existing: SavedPrompt?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, body: String, category: String) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var body by remember(existing) { mutableStateOf(existing?.body.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "Custom") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        titleContentColor = HoloIce,
        textContentColor = InkPrimary,
        title = {
            Text(if (existing == null) "New Prompt Template" else "Edit Prompt Template")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HoloCyan,
                        unfocusedBorderColor = GlassStrokeSubtle,
                        focusedLabelColor = HoloCyan,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(4000) },
                    label = { Text("Prompt instructions") },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HoloCyan,
                        unfocusedBorderColor = GlassStrokeSubtle,
                        focusedLabelColor = HoloCyan,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PROMPT_CATEGORIES) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, body, category) },
                enabled = title.isNotBlank() && body.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = HoloCyan,
                    contentColor = Color(0xFF041021)
                )
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        }
    )
}
