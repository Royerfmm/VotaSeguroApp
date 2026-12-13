package com.votaseguro.mobile.ui.polling

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.votaseguro.mobile.R
import com.votaseguro.mobile.ui.common.BannerKind
import com.votaseguro.mobile.ui.common.MessageBanner
import com.votaseguro.mobile.ui.common.errorMessage
import com.votaseguro.mobile.ui.profile.PollingPlaceCard
import com.votaseguro.mobile.ui.profile.ProfileViewModel

/** "Mi lugar de votación": only the polling place and table of the voter, from the voter registry. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollingPlaceScreen(viewModel: ProfileViewModel, onBack: () -> Unit, onSessionExpired: () -> Unit) {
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
                title = { Text(stringResource(R.string.home_polling_place)) },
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
                    .padding(16.dp),
            ) {
                val profile = state.profile
                when {
                    state.loading -> CircularProgressIndicator()
                    profile != null -> {
                        PollingPlaceCard(profile)
                        Text(stringResource(R.string.polling_hint), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> {
                        state.error?.let { MessageBanner(errorMessage(it), BannerKind.ERROR) }
                        Button(onClick = controller::load) { Text(stringResource(R.string.profile_retry)) }
                    }
                }
            }
        }
    }
}
