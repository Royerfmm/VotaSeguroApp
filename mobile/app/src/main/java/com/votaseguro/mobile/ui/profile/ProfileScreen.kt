package com.votaseguro.mobile.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.votaseguro.mobile.R
import com.votaseguro.mobile.core.api.dto.VoterProfile
import com.votaseguro.mobile.core.presentation.ProfileController
import com.votaseguro.mobile.core.presentation.ProfileState
import com.votaseguro.mobile.core.validation.ContactField
import com.votaseguro.mobile.ui.common.BannerKind
import com.votaseguro.mobile.ui.common.MessageBanner
import com.votaseguro.mobile.ui.common.errorMessage
import com.votaseguro.mobile.ui.common.fieldErrorMessage
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onSignedOut: (expired: Boolean) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val controller = viewModel.controller
    val state by controller.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.signedOut) {
        if (state.signedOut) {
            onSignedOut(state.sessionExpired)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title)) },
                navigationIcon = {
                    onBack?.let { back -> TextButton(onClick = back) { Text(stringResource(R.string.common_back)) } }
                },
                actions = {
                    TextButton(onClick = controller::signOut) {
                        Text(stringResource(R.string.profile_sign_out))
                    }
                },
            )
        },
    ) { padding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            when {
                state.loading -> Loading()
                state.profile == null -> LoadFailed(state, controller)
                else -> ProfileContent(state, state.profile!!, controller)
            }
        }
    }
}

@Composable
private fun Loading() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(32.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.profile_loading))
    }
}

@Composable
private fun LoadFailed(state: ProfileState, controller: ProfileController) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
        state.error?.let { MessageBanner(errorMessage(it), BannerKind.ERROR) }
        Button(onClick = controller::load) { Text(stringResource(R.string.profile_retry)) }
    }
}

@Composable
private fun ProfileContent(state: ProfileState, profile: VoterProfile, controller: ProfileController) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        if (state.saved) {
            MessageBanner(stringResource(R.string.profile_saved), BannerKind.SUCCESS)
        }
        PollingPlaceCard(profile)
        SectionCard(stringResource(R.string.profile_personal_heading)) {
            Field(stringResource(R.string.profile_full_name), profile.fullName)
            Field(stringResource(R.string.profile_national_id), profile.nationalId)
            Field(stringResource(R.string.profile_birth_date), formatDate(profile.birthDate))
            Field(stringResource(R.string.profile_address), profile.address?.ifBlank { null }
                ?: stringResource(R.string.profile_not_provided))
            profile.residence?.reference?.let { Field(stringResource(R.string.profile_reference), it) }
            profile.facultyCode?.let { Field(stringResource(R.string.profile_faculty), it) }
            Text(stringResource(R.string.profile_residence_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.editing) {
            ContactForm(state, controller)
        } else {
            ContactCard(profile, controller)
        }
    }
}

/**
 * The most important information for the voter on election day, shown first. Until the automatic assignment
 * a voter may have no polling place yet: the card then says "Por asignar".
 */
@Composable
fun PollingPlaceCard(profile: VoterProfile) {
    val place = profile.pollingPlace
    val table = profile.tableNumber
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.profile_polling_heading), style = MaterialTheme.typography.titleMedium)
            if (place == null || table == null) {
                Text(
                    stringResource(R.string.profile_polling_unassigned),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.profile_polling_unassigned_hint),
                    style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    stringResource(R.string.profile_table, table),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Field(stringResource(R.string.profile_polling_place), place.name)
                Field(stringResource(R.string.profile_polling_address), place.address)
                Field(stringResource(R.string.profile_polling_location), "${place.canton} / ${place.province}")
            }
        }
    }
}

@Composable
private fun ContactCard(profile: VoterProfile, controller: ProfileController) {
    SectionCard(stringResource(R.string.profile_contact_heading)) {
        val missing = stringResource(R.string.profile_not_provided)
        Field(stringResource(R.string.profile_email), profile.email ?: missing)
        Field(stringResource(R.string.profile_phone), profile.phone ?: missing)
        OutlinedButton(onClick = controller::startEditing, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.profile_edit))
        }
    }
}

@Composable
private fun ContactForm(state: ProfileState, controller: ProfileController) {
    SectionCard(stringResource(R.string.profile_contact_heading)) {
        Text(stringResource(R.string.profile_contact_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.error?.let { MessageBanner(errorMessage(it), BannerKind.ERROR) }
        FormField(
            value = state.form.email,
            onValueChange = controller::onEmailChange,
            label = stringResource(R.string.profile_email),
            error = state.fieldErrors[ContactField.EMAIL]?.let { fieldErrorMessage(it) },
            keyboardType = KeyboardType.Email,
        )
        FormField(
            value = state.form.phone,
            onValueChange = controller::onPhoneChange,
            label = stringResource(R.string.profile_phone),
            error = state.fieldErrors[ContactField.PHONE]?.let { fieldErrorMessage(it) },
            supporting = stringResource(R.string.profile_phone_hint),
            keyboardType = KeyboardType.Phone,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(onClick = controller::save, enabled = !state.saving) {
                Text(stringResource(if (state.saving) R.string.profile_saving else R.string.profile_save))
            }
            OutlinedButton(onClick = controller::cancelEditing, enabled = !state.saving) {
                Text(stringResource(R.string.profile_cancel))
            }
        }
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    keyboardType: KeyboardType,
    supporting: String? = null,
    singleLine: Boolean = true,
) {
    val supportingText = error ?: supporting
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = if (supportingText != null) {
            { Text(supportingText) }
        } else {
            null
        },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Field(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun formatDate(isoDate: String): String =
    runCatching { LocalDate.parse(isoDate).format(DATE_FORMAT) }.getOrDefault(isoDate)
