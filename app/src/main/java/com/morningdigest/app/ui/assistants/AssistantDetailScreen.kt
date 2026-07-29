package com.morningdigest.app.ui.assistants

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.morningdigest.app.MorningDigestApp
import com.morningdigest.app.data.facts.AssistantDetailLine
import com.morningdigest.app.data.facts.AssistantReportBuilder
import com.morningdigest.app.data.model.DigestReport
import com.morningdigest.app.data.prefs.MascotCharacter
import com.morningdigest.app.data.remote.PoliceIncidentFetcher
import com.morningdigest.app.ui.mascot.AnimatedMascotIllustration
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The dedicated per-character report screen - a fuller version of that
 * analyst's briefing (multiple headlines/movers, not just one line), with
 * its own refresh button. Still no chat, no interaction beyond refresh.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantDetailScreen(characterId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val container = (context.applicationContext as MorningDigestApp).container
    val character = MascotCharacter.fromId(characterId) ?: MascotCharacter.PANDA
    var report by remember { mutableStateOf<DigestReport?>(null) }
    var policeIncidents by remember { mutableStateOf<List<PoliceIncidentFetcher.Incident>>(emptyList()) }
    var policeMunicipality by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(characterId) {
        report = container.digestRepository.getLatestReport()
        if (character == MascotCharacter.MAX) {
            val settings = container.settingsRepository.currentSettings()
            policeMunicipality = settings.policeMunicipality
            policeIncidents = runCatching {
                val dismissed = container.settingsRepository.getPoliceDismissedIds()
                container.policeIncidentFetcher.fetch(settings.policeMunicipality, settings.policeCategories, limit = 30)
                    .filter { it.id !in dismissed }
                    .take(20)
            }.getOrDefault(emptyList())
        }
    }

    fun refresh() {
        scope.launch {
            isRefreshing = true
            runCatching {
                val settings = container.settingsRepository.currentSettings()
                when (character) {
                    MascotCharacter.PANDA -> container.digestRepository.refreshBusinessSection(settings)
                    MascotCharacter.OWL -> container.digestRepository.refreshWorldNewsSection(settings)
                    MascotCharacter.BULL, MascotCharacter.BEAR, MascotCharacter.FOX ->
                        container.digestRepository.refreshMarketsSection(settings)
                    MascotCharacter.CAT -> container.digestRepository.refreshPoliticsSection(settings)
                    MascotCharacter.MAX -> {
                        val dismissed = container.settingsRepository.getPoliceDismissedIds()
                        policeIncidents = container.policeIncidentFetcher
                            .fetch(settings.policeMunicipality, settings.policeCategories, limit = 30)
                            .filter { it.id !in dismissed }
                            .take(20)
                        null
                    }
                }
            }.getOrNull()?.let { report = it }
            isRefreshing = false
        }
    }

    val accent = Color(character.accentColorArgb)
    val lines = remember(report, character) { AssistantReportBuilder.buildDetailLines(character, report) }
    val uriHandler = LocalUriHandler.current
    var selectedPolice by remember { mutableStateOf<PoliceIncidentFetcher.Incident?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(character.displayName, style = MaterialTheme.typography.titleMedium, color = accent)
                        Text(character.role, style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(12.dp))
                    } else {
                        IconButton(onClick = { refresh() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 16.dp, start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainerHigh)
                            )
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedMascotIllustration(character, modifier = Modifier.size(60.dp), size = 60.dp)
                    }
                    Spacer(Modifier.size(14.dp))
                    Column {
                        Text(character.description, style = MaterialTheme.typography.bodyMedium)
                        report?.let {
                            Spacer(Modifier.size(6.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.18f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    "Updated ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.timestampMillis))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
            if (character == MascotCharacter.MAX) {
                item {
                    Text(
                        "Police Reports — ${policeMunicipality.ifBlank { "Selected Municipality" }}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Newest first · maximum 20 reports · English", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(policeIncidents) { incident ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { selectedPolice = incident }
                            .padding(14.dp)
                    ) {
                        Text("${incident.categoryEn} · ${incident.area.ifBlank { incident.municipality }}", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(incident.englishText, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(
                            SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.ENGLISH).format(Date(incident.createdMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(lines) { line ->
                val isLink = line.link != null
                val moveTint = when {
                    line.text.contains("▲") -> Color(0xFF2ECC71)
                    line.text.contains("▼") -> Color(0xFFE53935)
                    else -> null
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .then(
                            if (isLink) Modifier.clickable {
                                runCatching { uriHandler.openUri(line.link!!) }
                            } else Modifier
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        line.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = moveTint ?: MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isLink) {
                        Spacer(Modifier.size(8.dp))
                        Icon(
                            Icons.Filled.OpenInNew,
                            contentDescription = "Open article",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        selectedPolice?.let { incident ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { selectedPolice = null },
                title = { Text("${incident.categoryEn} · ${incident.area.ifBlank { incident.municipality }}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(incident.englishText)
                        Text("Municipality: ${incident.municipality}", style = MaterialTheme.typography.bodySmall)
                        Text(if (incident.isActive) "Status: Active" else "Status: Closed", style = MaterialTheme.typography.bodySmall)
                        Text("Translated from Norwegian", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { selectedPolice = null }) { Text("Close") } }
            )
        }
        }
    }
}
