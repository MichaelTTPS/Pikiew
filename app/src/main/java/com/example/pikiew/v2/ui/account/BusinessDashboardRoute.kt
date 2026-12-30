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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.pikiew.R
import com.example.pikiew.v2.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class DashboardNotice { LOAD_FAILED, SAVE_FAILED, CONFLICT, SAVED }
private enum class DiscardAction { CANCEL_EDIT, RELOAD }

@Composable
internal fun BusinessDashboardRoute(
    town: Municipality, identity: AccountIdentity, repository: BusinessApplicationRepository,
    modifier: Modifier, onBack: () -> Unit
) {
    var business by remember { mutableStateOf<ManagedBusiness?>(null) }
    var draft by remember { mutableStateOf(BusinessListingDraft("", "", "")) }
    var loading by remember { mutableStateOf(true) }
    var editing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<DashboardNotice?>(null) }
    var discard by remember { mutableStateOf<DiscardAction?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val dirty = business?.listing?.normalized()?.let { it != draft.normalized() } == true

    LaunchedEffect(revision) {
        loading = true
        business = null
        notice = null
        editing = false
        draft = BusinessListingDraft("", "", "")
        try {
            val result = repository.readManagedBusiness(identity, town.id)
            business = result
            draft = result.listing
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            notice = DashboardNotice.LOAD_FAILED
        } finally {
            loading = false
        }
    }

    fun cancelEdit() {
        focus.clearFocus()
        draft = business?.listing ?: BusinessListingDraft("", "", "")
        editing = false
        notice = null
    }
    fun navigateBack() {
        if (saving) return
        if (editing) {
            if (dirty || notice == DashboardNotice.SAVE_FAILED || notice == DashboardNotice.CONFLICT)
                discard = DiscardAction.CANCEL_EDIT
            else cancelEdit()
        } else onBack()
    }
    fun requestReload() {
        if (saving || loading) return
        focus.clearFocus()
        if (editing && dirty) discard = DiscardAction.RELOAD else revision++
    }

    BackHandler { navigateBack() }
    Column(modifier.fillMaxWidth().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { navigateBack() }, enabled = !saving) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.v2_business_back))
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (editing) R.string.v2_dashboard_edit else R.string.v2_dashboard_title),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(town.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { requestReload() }, enabled = !loading && !saving) {
                Icon(Icons.Outlined.Refresh, stringResource(R.string.v2_dashboard_refresh))
            }
        }
        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            notice?.let { current ->
                Surface(color = if (current == DashboardNotice.SAVED) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(when (current) {
                        DashboardNotice.LOAD_FAILED -> R.string.v2_dashboard_access_error
                        DashboardNotice.SAVE_FAILED -> R.string.v2_dashboard_save_error
                        DashboardNotice.CONFLICT -> R.string.v2_dashboard_conflict
                        DashboardNotice.SAVED -> R.string.v2_dashboard_saved
                    }), Modifier.fillMaxWidth().padding(14.dp),
                        color = if (current == DashboardNotice.SAVED) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            val current = business
            if (current == null) {
                OutlinedButton(onClick = { revision++ }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.v2_retry))
                }
            } else if (editing) {
                BusinessPanel {
                    Text(current.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.v2_dashboard_public_hint),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = draft.description, onValueChange = { if (it.length <= 600) draft = draft.copy(description = it) },
                        label = { Text(stringResource(R.string.v2_dashboard_description)) },
                        supportingText = { Text(stringResource(R.string.v2_dashboard_count, draft.description.length, 600)) },
                        minLines = 3, maxLines = 6, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = draft.hours, onValueChange = { if (it.length <= 300) draft = draft.copy(hours = it) },
                        label = { Text(stringResource(R.string.v2_dashboard_hours)) },
                        placeholder = { Text(stringResource(R.string.v2_dashboard_hours_example)) },
                        supportingText = { Text(stringResource(R.string.v2_dashboard_count, draft.hours.length, 300)) },
                        minLines = 2, maxLines = 5, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = draft.publicPhone, onValueChange = { if (it.length <= 24) draft = draft.copy(publicPhone = it) },
                        label = { Text(stringResource(R.string.v2_dashboard_phone)) },
                        supportingText = { Text(stringResource(R.string.v2_dashboard_phone_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    val mustReload = notice == DashboardNotice.SAVE_FAILED || notice == DashboardNotice.CONFLICT
                    if (!draft.isValid()) Text(stringResource(R.string.v2_dashboard_invalid), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                    Button(onClick = {
                        if (saving || !dirty || !draft.isValid() || mustReload) return@Button
                        focus.clearFocus()
                        saving = true
                        notice = null
                        val submitted = draft.normalized()
                        scope.launch {
                            try {
                                val confirmed = repository.saveManagedBusiness(identity, town.id, current, submitted)
                                business = confirmed
                                draft = confirmed.listing
                                editing = false
                                notice = DashboardNotice.SAVED
                                scroll.scrollTo(0)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: BusinessEditConflictException) {
                                notice = DashboardNotice.CONFLICT
                            } catch (_: Exception) {
                                notice = DashboardNotice.SAVE_FAILED
                            } finally {
                                saving = false
                            }
                        }
                    }, enabled = !saving && dirty && draft.isValid() && !mustReload,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.v2_dashboard_save))
                    }
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (mustReload) OutlinedButton(onClick = { requestReload() }, enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.v2_dashboard_refresh))
                    }
                    TextButton(onClick = { navigateBack() }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.v2_dashboard_cancel))
                    }
                }
                Text(stringResource(R.string.v2_dashboard_unsaved_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                BusinessOverview(current)
                BusinessPanel {
                    Text(stringResource(R.string.v2_dashboard_listing), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    DashboardField(R.string.v2_dashboard_description, current.listing.description)
                    HorizontalDivider()
                    DashboardField(R.string.v2_dashboard_hours, current.listing.hours)
                    HorizontalDivider()
                    DashboardField(R.string.v2_dashboard_phone, current.listing.publicPhone)
                    Button(onClick = {
                        draft = current.listing
                        notice = null
                        editing = true
                        scope.launch { scroll.scrollTo(0) }
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.v2_dashboard_edit))
                    }
                }
            }
        }
    }
    discard?.let { action ->
        AlertDialog(
            onDismissRequest = { discard = null },
            title = { Text(stringResource(R.string.v2_dashboard_discard_title)) },
            text = { Text(stringResource(R.string.v2_dashboard_discard_body)) },
            dismissButton = { TextButton(onClick = { discard = null }) { Text(stringResource(R.string.v2_dashboard_keep_editing)) } },
            confirmButton = { TextButton(onClick = {
                discard = null
                if (action == DiscardAction.RELOAD) revision++ else if (notice == DashboardNotice.SAVE_FAILED || notice == DashboardNotice.CONFLICT) revision++ else cancelEdit()
            }) { Text(stringResource(R.string.v2_dashboard_discard)) } }
        )
    }
}

@Composable
private fun BusinessOverview(business: ManagedBusiness) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(stringResource(R.string.v2_dashboard_verified_owner), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Icon(Icons.Outlined.Storefront, null, Modifier.size(38.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(business.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(stringResource(categoryLabel(business.category)), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(business.address, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
    BusinessPanel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.v2_dashboard_visibility), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.v2_dashboard_draft), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
            }
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                Text(stringResource(R.string.v2_dashboard_private), Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(stringResource(R.string.v2_dashboard_draft_hint), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.v2_dashboard_identity_locked), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DashboardField(label: Int, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { stringResource(R.string.v2_dashboard_not_added) }, style = MaterialTheme.typography.bodyMedium,
            color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
    }
}
