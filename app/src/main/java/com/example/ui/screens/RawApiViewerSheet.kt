package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.model.ApiDebugLogEntry
import com.example.ui.components.StudioSurfaceCard
import com.example.ui.components.VoxEmptyState
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.LocalVoxMakerColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RawApiViewerSheet(
    logs: List<ApiDebugLogEntry>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalVoxMakerColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Raw API Request & Response Viewer", style = MaterialTheme.typography.titleMedium)
                    Text("API keys are automatically redacted", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onClear) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear logs")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }
            Spacer(Modifier.height(10.dp))

            if (logs.isEmpty()) {
                VoxEmptyState(
                    icon = Icons.Outlined.BugReport,
                    title = "No API Logs Yet",
                    subtitle = "Gateway discovery, enhancement, and TTS HTTP requests will appear here with credentials safely redacted."
                )
            } else {
                logs.forEach { entry ->
                    var expanded by remember(entry.id) { mutableStateOf(false) }
                    val ok = entry.statusCode != null && entry.statusCode in 200..299 && entry.errorMessage == null
                    StudioSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentPadding = PaddingValues(12.dp),
                        onClick = { expanded = !expanded }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.method} ${entry.statusCode ?: "ERR"} • ${entry.durationMs}ms",
                                    style = MonoCodeStyle,
                                    color = if (ok) ext.success else ext.danger
                                )
                                Text(entry.url, style = MonoCodeStyle, maxLines = 2)
                                Text(
                                    text = formatTimestamp(entry.timestamp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                val summary = buildString {
                                    appendLine("${entry.method} ${entry.url}")
                                    appendLine("Status: ${entry.statusCode} (${entry.durationMs}ms)")
                                    entry.requestBody?.let { appendLine("Request:\n$it") }
                                    entry.responseBody?.let { appendLine("Response:\n$it") }
                                    entry.errorMessage?.let { appendLine("Error: $it") }
                                }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("API Log", summary))
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy log", modifier = Modifier.size(18.dp))
                            }
                            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!entry.errorMessage.isNullOrBlank()) {
                                    Text("Error: ${entry.errorMessage}", style = MonoCodeStyle, color = ext.danger)
                                }
                                Text("Headers: ${entry.requestHeaders}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                entry.requestBody?.let {
                                    Text("Request Body:\n$it", style = MonoCodeStyle)
                                }
                                entry.responseBody?.let {
                                    Text("Response Body:\n$it", style = MonoCodeStyle, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
