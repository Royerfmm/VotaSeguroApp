package com.votaseguro.mobile.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.votaseguro.mobile.R
import com.votaseguro.mobile.core.api.dto.ElectionSummary
import com.votaseguro.mobile.ui.common.BannerKind
import com.votaseguro.mobile.ui.common.MessageBanner
import com.votaseguro.mobile.ui.common.errorMessage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy",
    Locale.forLanguageTag("es-EC"))

/**
 * Main screen after sign in: the open and scheduled elections, each with its candidates, and the way to the
 * polling place and "Mis datos". With no elections it shows only a welcome text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenCandidates: (electionId: String) -> Unit,
    onOpenPollingPlace: () -> Unit,
    onOpenProfile: () -> Unit,
    onSignOut: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val controller = viewModel.controller
    val state by controller.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            onSessionExpired()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    TextButton(onClick = onSignOut) { Text(stringResource(R.string.profile_sign_out)) }
                },
            )
        },
    ) { padding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenPollingPlace) { Text(stringResource(R.string.home_polling_place)) }
                    OutlinedButton(onClick = onOpenProfile) { Text(stringResource(R.string.profile_title)) }
                }
                when {
                    state.loading -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.home_loading))
                    }
                    state.error != null -> {
                        MessageBanner(errorMessage(state.error!!), BannerKind.ERROR)
                        Button(onClick = controller::load) { Text(stringResource(R.string.profile_retry)) }
                    }
                    state.empty -> Welcome()
                    else -> {
                        Text(
                            stringResource(R.string.home_elections_heading),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        state.elections.forEach { election ->
                            ElectionCard(election, onOpenCandidates = { onOpenCandidates(election.id) })
                        }
                        TextButton(onClick = controller::load) { Text(stringResource(R.string.home_refresh)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Welcome() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 16.dp, end = 16.dp),
    ) {
        Text(
            stringResource(R.string.home_welcome_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.home_welcome_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ElectionCard(election: ElectionSummary, onOpenCandidates: () -> Unit) {
    val colors = if (election.isOpen) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    } else {
        CardDefaults.cardColors()
    }
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
            Text(
                stringResource(if (election.isOpen) R.string.home_status_open else R.string.home_status_scheduled),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(election.name, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.home_voting_day, formatDate(election.votingDate)))
            if (election.positions.isNotEmpty()) {
                Text(
                    stringResource(R.string.home_positions, election.positions.joinToString(", ") { it.name }),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            election.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onOpenCandidates, modifier = Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.home_see_candidates))
            }
        }
    }
}

private fun formatDate(isoDate: String): String =
    runCatching { LocalDate.parse(isoDate).format(DATE_FORMAT) }.getOrDefault(isoDate)
