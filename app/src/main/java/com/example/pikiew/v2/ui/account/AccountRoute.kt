package com.example.pikiew.v2.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.pikiew.R
import com.example.pikiew.v2.domain.AccountIdentity
import com.example.pikiew.v2.domain.BusinessApplicationRepository
import com.example.pikiew.v2.domain.AccountInput
import com.example.pikiew.v2.domain.Municipality

private enum class FormMode { LOGIN, REGISTER, RESET }

@Composable
internal fun AccountRoute(
    town: Municipality,
    state: AccountState,
    controller: AccountController,
    businessRepository: BusinessApplicationRepository,
    modifier: Modifier,
    onChangeTown: () -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && controller.state.value.identity != null) {
                controller.refresh()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val identity = state.identity
    val canApply = identity?.emailVerified == true && state.profileStatus == ProfileStatus.READY
    var businessOpen by remember(town.id, identity?.uid) { mutableStateOf(false) }
    if (businessOpen && canApply && identity != null) {
        BusinessRoute(town, identity, businessRepository, modifier) { businessOpen = false }
        return
    }
    val scroll = rememberScrollState()
    LaunchedEffect(state.message) {
        if (state.message != null) scroll.animateScrollTo(0)
    }
    Column(
        modifier.fillMaxWidth().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            stringResource(R.string.v2_profile),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        if (!state.initialized || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!state.initialized) {
            Text(stringResource(R.string.v2_account_checking))
            return@Column
        }
        state.message?.takeUnless { it == AccountMessage.PROFILE_FAILED && state.profileStatus == ProfileStatus.FAILED }
            ?.let { AccountNotice(it) }
        if (identity == null) {
            GuestAccountForm(town, state.busy, controller)
        } else {
            PersonalAccount(town, identity, state, controller)
            if (canApply) BusinessEntry(town, enabled = !state.busy) { businessOpen = true }
            else if (!identity.emailVerified) Text(stringResource(R.string.v2_business_verify_first), style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedButton(
            onClick = onChangeTown,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp),
            enabled = !state.busy
        ) { Text(stringResource(R.string.v2_change_municipality)) }
    }
}

@Composable
private fun GuestAccountForm(town: Municipality, busy: Boolean, controller: AccountController) {
    // Deliberately use remember, not rememberSaveable, for credentials. Passwords
    // are never put into the saved instance state, ViewModel state or Firestore.
    var mode by remember { mutableStateOf(FormMode.LOGIN) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current

    fun changeMode(target: FormMode) {
        if (busy) return
        focus.clearFocus()
        password = ""
        confirmation = ""
        controller.clearMessage()
        mode = target
    }

    BackHandler(enabled = mode != FormMode.LOGIN && !busy) { changeMode(FormMode.LOGIN) }
    AccountPanel {
        Text(
            stringResource(when (mode) {
                FormMode.LOGIN -> R.string.v2_account_login
                FormMode.REGISTER -> R.string.v2_account_register
                FormMode.RESET -> R.string.v2_account_reset
            }),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        if (mode == FormMode.LOGIN) Text(
            stringResource(R.string.v2_account_guest_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (mode == FormMode.RESET) Text(
            stringResource(R.string.v2_account_reset_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (mode == FormMode.REGISTER) {
            AccountNameField(name, { name = it }, busy)
        }
        OutlinedTextField(
            value = email, onValueChange = { email = it },
            label = { Text(stringResource(R.string.v2_account_email)) },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (mode != FormMode.RESET) {
            PasswordField(password, { password = it }, R.string.v2_account_password, busy)
            if (mode == FormMode.REGISTER) {
                Text(
                    stringResource(R.string.v2_account_password_hint, AccountInput.MIN_NEW_PASSWORD_LENGTH),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PasswordField(confirmation, { confirmation = it }, R.string.v2_account_confirm_password, busy)
            }
        }
        Button(
            onClick = {
                val started = when (mode) {
                    FormMode.LOGIN -> controller.signIn(email, password)
                    FormMode.REGISTER -> controller.register(name, email, password, confirmation, town.id)
                    FormMode.RESET -> controller.resetPassword(email)
                }
                if (started) {
                    password = ""
                    confirmation = ""
                }
                focus.clearFocus()
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(stringResource(when (mode) {
                FormMode.LOGIN -> R.string.v2_account_login
                FormMode.REGISTER -> R.string.v2_account_create
                FormMode.RESET -> R.string.v2_account_send_reset
            }))
        }
        if (mode == FormMode.LOGIN) {
            TextButton(
                onClick = { changeMode(FormMode.RESET) },
                enabled = !busy, modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.v2_account_forgot)) }
            OutlinedButton(
                onClick = { changeMode(FormMode.REGISTER) },
                enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.v2_account_create)) }
        } else {
            TextButton(
                onClick = { changeMode(FormMode.LOGIN) },
                enabled = !busy, modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.v2_account_back_login)) }
        }
    }
}

@Composable
private fun AccountNameField(name: String, onChange: (String) -> Unit, busy: Boolean) {
    OutlinedTextField(
        value = name, onValueChange = { if (it.length <= 80) onChange(it) },
        label = { Text(stringResource(R.string.v2_account_name)) },
        singleLine = true,
        enabled = !busy,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: Int, busy: Boolean) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(busy, value.isEmpty()) {
        if (busy || value.isEmpty()) visible = false
    }
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        enabled = !busy,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }, enabled = !busy) {
                Icon(
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = stringResource(
                        if (visible) R.string.v2_account_hide_password else R.string.v2_account_show_password
                    )
                )
            }
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PersonalAccount(town: Municipality, identity: AccountIdentity, state: AccountState, controller: AccountController) {
    AccountPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    Icons.Outlined.PersonOutline, contentDescription = null,
                    modifier = Modifier.padding(12.dp).size(28.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    state.profile?.name ?: stringResource(R.string.v2_account_my_account),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                )
                Text(identity.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (identity.emailVerified) Icons.Outlined.CheckCircle else Icons.Outlined.Email,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(if (identity.emailVerified) R.string.v2_account_verified else R.string.v2_account_pending_verification),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (!identity.emailVerified) {
            Text(stringResource(R.string.v2_account_verify_hint), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = { controller.refresh() }, enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.v2_account_check_verification)) }
            TextButton(
                onClick = controller::resendVerification,
                enabled = !state.busy, modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.v2_account_resend_verification)) }
        }
    }
    when (state.profileStatus) {
        ProfileStatus.MISSING -> CompleteProfile(town, state.busy, controller)
        ProfileStatus.FAILED -> AccountPanel {
            Text(stringResource(R.string.v2_account_profile_failed), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { controller.refresh() }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.v2_retry))
            }
        }
        ProfileStatus.READY -> AccountPanel {
            Text(
                stringResource(R.string.v2_your_municipality),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(town.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.v2_municipality_saved), style = MaterialTheme.typography.bodyMedium)
        }
        else -> Text(stringResource(R.string.v2_account_checking), style = MaterialTheme.typography.bodyMedium)
    }
    OutlinedButton(
        onClick = controller::signOut,
        enabled = !state.busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp)
    ) { Text(stringResource(R.string.v2_account_sign_out)) }
}

@Composable
private fun CompleteProfile(town: Municipality, busy: Boolean, controller: AccountController) {
    var name by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    AccountPanel {
        Text(stringResource(R.string.v2_account_complete_profile), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.v2_account_complete_hint), style = MaterialTheme.typography.bodyMedium)
        AccountNameField(name, { name = it }, busy)
        Button(
            onClick = { if (controller.completeProfile(name, town.id)) focus.clearFocus() },
            enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)
        ) { Text(stringResource(R.string.v2_account_save_profile)) }
    }
}

@Composable
private fun AccountPanel(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun AccountNotice(message: AccountMessage) {
    val label = when (message) {
        AccountMessage.INVALID_NAME -> R.string.v2_account_invalid_name
        AccountMessage.INVALID_EMAIL -> R.string.v2_account_invalid_email
        AccountMessage.PASSWORD_REQUIRED -> R.string.v2_account_password_required
        AccountMessage.PASSWORD_TOO_SHORT -> R.string.v2_account_weak_password
        AccountMessage.PASSWORD_MISMATCH -> R.string.v2_account_password_mismatch
        AccountMessage.LOGIN_FAILED -> R.string.v2_account_login_failed
        AccountMessage.REGISTER_FAILED -> R.string.v2_account_register_failed
        AccountMessage.RESET_FAILED -> R.string.v2_account_reset_failed
        AccountMessage.VERIFICATION_FAILED -> R.string.v2_account_verification_failed
        AccountMessage.PROFILE_FAILED -> R.string.v2_account_profile_failed
        AccountMessage.NETWORK -> R.string.v2_account_network
        AccountMessage.RATE_LIMITED -> R.string.v2_account_rate_limit
        AccountMessage.SESSION_EXPIRED -> R.string.v2_account_session_expired
        AccountMessage.RESET_SENT -> R.string.v2_account_reset_sent
        AccountMessage.VERIFICATION_SENT -> R.string.v2_account_verification_sent
        AccountMessage.SIGNED_OUT -> R.string.v2_account_signed_out
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (message.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            stringResource(label),
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (message.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
