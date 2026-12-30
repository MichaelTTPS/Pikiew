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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pikiew.R
import com.example.pikiew.v2.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun BusinessEntry(town: Municipality, enabled: Boolean, onOpen: () -> Unit) {
    BusinessPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Outlined.Storefront, null, Modifier.padding(12.dp).size(28.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.v2_business_title), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.v2_business_entry, town.name),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Button(onClick = onOpen, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.v2_business_manage)) }
    }
}

private enum class LoadState { LOADING, FORM, STATUS, ERROR }

@Composable
internal fun BusinessRoute(
    town: Municipality, identity: AccountIdentity, repository: BusinessApplicationRepository,
    modifier: Modifier, onBack: () -> Unit
) {
    // All private UI state is scoped to the current account and town, never saved to a Bundle.
    key(identity.uid, town.id, identity.email) {
        BusinessContent(town, identity, repository, modifier, onBack)
    }
}

@Composable
private fun BusinessContent(
    town: Municipality, identity: AccountIdentity, repository: BusinessApplicationRepository,
    modifier: Modifier, onBack: () -> Unit
) {
    var loading by remember { mutableStateOf(LoadState.LOADING) }
    var application by remember { mutableStateOf<BusinessApplication?>(null) }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<BusinessCategory?>(null) }
    var declared by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val draft = BusinessDraft(name, category, address, declared)
    LaunchedEffect(revision) {
        loading = LoadState.LOADING
        application = null
        try {
            application = repository.read(identity, town.id)
            loading = if (application == null) LoadState.FORM else LoadState.STATUS
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            loading = LoadState.ERROR
        }
    }
    if (loading == LoadState.STATUS && application?.status == BusinessStatus.APPROVED) {
        BusinessDashboardRoute(town, identity, repository, modifier, onBack)
        return
    }
    BackHandler(enabled = true) { if (!submitting) onBack() }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack, enabled = !submitting) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.v2_business_back))
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.v2_business_title), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
                Text(town.name, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { revision++ }, enabled = !submitting && loading != LoadState.LOADING) {
                Icon(Icons.Outlined.Refresh, stringResource(R.string.v2_business_refresh))
            }
        }
        when (loading) {
            LoadState.LOADING -> LinearProgressIndicator(Modifier.fillMaxWidth())
            LoadState.ERROR -> BusinessPanel {
                Text(stringResource(R.string.v2_business_error), color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { revision++ }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.v2_retry))
                }
            }
            LoadState.STATUS -> application?.let { BusinessStatusCard(it) }
            LoadState.FORM -> {
                BusinessPanel {
                    Text(stringResource(R.string.v2_business_apply), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.v2_business_intro), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(name, { if (it.length <= 100) name = it }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true, enabled = !submitting, label = { Text(stringResource(R.string.v2_business_name)) })
                    Column {
                        OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            enabled = !submitting) {
                            Text(category?.let { stringResource(categoryLabel(it)) }
                                ?: stringResource(R.string.v2_business_category))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            BusinessCategory.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(stringResource(categoryLabel(option))) },
                                    onClick = { category = option; menu = false })
                            }
                        }
                    }
                    OutlinedTextField(address, { if (it.length <= 200) address = it }, modifier = Modifier.fillMaxWidth(),
                        enabled = !submitting, label = { Text(stringResource(R.string.v2_business_address)) }, maxLines = 3)
                    Text(stringResource(R.string.v2_business_contact), style = MaterialTheme.typography.labelLarge)
                    Text(identity.email, style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.v2_business_privacy), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = declared, onCheckedChange = { declared = it }, enabled = !submitting)
                        Text(stringResource(R.string.v2_business_declaration), style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = { focus.clearFocus(); confirm = true }, enabled = draft.isValid() && !submitting,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.v2_business_send))
                    }
                    if (submitting) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                Text(stringResource(R.string.v2_business_review_note), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.v2_business_confirm_title)) },
        text = { Text(stringResource(R.string.v2_business_confirm_body)) },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.v2_business_back)) } },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                if (!submitting && draft.isValid()) {
                    submitting = true
                    scope.launch {
                        try {
                            application = repository.submit(identity, town.id, draft)
                            loading = LoadState.STATUS
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // Retry reads the authoritative ID first, even if a commit response was lost.
                            loading = LoadState.ERROR
                        } finally {
                            submitting = false
                        }
                    }
                }
            }) { Text(stringResource(R.string.v2_business_send)) }
        })
}

@Composable
private fun BusinessStatusCard(application: BusinessApplication) {
    BusinessPanel {
        val status = application.status
        Surface(color = if (status == BusinessStatus.REJECTED) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(14.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(if (status == BusinessStatus.APPROVED) Icons.Outlined.CheckCircle else Icons.Outlined.Storefront,
                    null, tint = if (status == BusinessStatus.REJECTED) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer)
                Text(stringResource(when (status) {
                    BusinessStatus.PENDING -> R.string.v2_business_pending
                    BusinessStatus.APPROVED -> R.string.v2_business_approved
                    BusinessStatus.REJECTED -> R.string.v2_business_rejected
                }), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = if (status == BusinessStatus.REJECTED) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Text(application.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(stringResource(categoryLabel(application.category)), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
        Text(application.address)
        HorizontalDivider()
        Text(stringResource(when (status) {
            BusinessStatus.PENDING -> R.string.v2_business_pending_desc
            BusinessStatus.APPROVED -> R.string.v2_business_approved_desc
            BusinessStatus.REJECTED -> R.string.v2_business_rejected_desc
        }), style = MaterialTheme.typography.bodyMedium)
    }
}

internal fun categoryLabel(category: BusinessCategory): Int = when (category) {
    BusinessCategory.FOOD -> R.string.v2_business_food
    BusinessCategory.HOSPITALITY -> R.string.v2_business_hospitality
    BusinessCategory.FASHION -> R.string.v2_business_fashion
    BusinessCategory.BEAUTY -> R.string.v2_business_beauty
    BusinessCategory.SERVICES -> R.string.v2_business_services
    BusinessCategory.CULTURE -> R.string.v2_business_culture
    BusinessCategory.OTHER -> R.string.v2_business_other
}

@Composable
internal fun BusinessPanel(content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}
