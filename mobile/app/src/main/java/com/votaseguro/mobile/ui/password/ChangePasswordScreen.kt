package com.votaseguro.mobile.ui.password

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.votaseguro.mobile.R
import com.votaseguro.mobile.ui.common.BannerKind
import com.votaseguro.mobile.ui.common.MessageBanner
import com.votaseguro.mobile.ui.common.errorMessage

/**
 * Shown after the first sign in with the temporary password of the welcome e-mail. The voter must choose a new
 * password before seeing their data.
 */
@Composable
fun ChangePasswordScreen(viewModel: ChangePasswordViewModel, onChanged: () -> Unit, onSignedOut: () -> Unit) {
    val controller = viewModel.controller
    val state by controller.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.changed) {
        if (state.changed) {
            onChanged()
        }
    }
    LaunchedEffect(state.signedOut) {
        if (state.signedOut) {
            onSignedOut()
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(24.dp),
            ) {
                Text(stringResource(R.string.password_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.password_description), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.error?.let { MessageBanner(errorMessage(it), BannerKind.ERROR) }
                PasswordField(state.currentPassword, controller::onCurrentChange,
                    stringResource(R.string.password_current))
                PasswordField(state.newPassword, controller::onNewChange, stringResource(R.string.password_new))
                PasswordField(state.confirmation, controller::onConfirmationChange,
                    stringResource(R.string.password_confirm))
                Text(stringResource(R.string.password_rules), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = controller::submit, enabled = state.canSubmit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (state.saving) R.string.password_saving else R.string.password_submit))
                }
                TextButton(onClick = controller::signOut, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.profile_sign_out))
                }
            }
        }
    }
}

@Composable
private fun PasswordField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}
