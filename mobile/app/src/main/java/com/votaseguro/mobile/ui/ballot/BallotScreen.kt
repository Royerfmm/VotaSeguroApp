package com.votaseguro.mobile.ui.ballot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.votaseguro.mobile.R
import com.votaseguro.mobile.core.api.dto.BallotOption
import com.votaseguro.mobile.core.api.dto.BallotSection
import com.votaseguro.mobile.ui.common.BannerKind
import com.votaseguro.mobile.ui.common.MessageBanner
import com.votaseguro.mobile.ui.common.errorMessage

/**
 * "Candidatos": the candidates of one election grouped by authority, as they will appear on the ballot. Voting
 * itself happens at the polling table with the polling officer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BallotScreen(viewModel: BallotViewModel, onBack: () -> Unit, onSessionExpired: () -> Unit) {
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
                title = { Text(stringResource(R.string.ballot_title)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) } },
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
                val ballot = state.ballot
                when {
                    state.loading -> CircularProgressIndicator()
                    state.error != null -> {
                        MessageBanner(errorMessage(state.error!!), BannerKind.ERROR)
                        Button(onClick = { controller.load(viewModel.electionId) }) {
                            Text(stringResource(R.string.profile_retry))
                        }
                    }
                    ballot != null -> {
                        Text(ballot.electionName, style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.ballot_hint), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ballot.sections.forEach { SectionCard(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(section: BallotSection) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Text(section.positionName, style = MaterialTheme.typography.titleMedium)
            if (section.options.isEmpty()) {
                Text(stringResource(R.string.ballot_no_candidates), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            section.options.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider()
                OptionRow(option)
            }
        }
    }
}

@Composable
private fun OptionRow(option: BallotOption) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(parseColor(option.color), RoundedCornerShape(4.dp)),
        )
        Column {
            Text(option.fullName, style = MaterialTheme.typography.bodyLarge)
            val list = option.listAcronym?.let { "${option.listName} ($it)" } ?: option.listName
            Text(stringResource(R.string.ballot_list, option.ballotNumber, list),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun parseColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
