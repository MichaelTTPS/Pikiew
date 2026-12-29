package com.example.pikiew.v2.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pikiew.R
import com.example.pikiew.v2.domain.Municipality
import com.example.pikiew.v2.domain.matching
import com.example.pikiew.v2.domain.selectedBy

@Composable
fun MunicipalityRoute(viewModel: MunicipalityViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        val modifier = Modifier.fillMaxSize().padding(insets).imePadding().padding(16.dp)
        when (val current = state) {
            MunicipalityState.Loading -> Box(modifier, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.v2_municipalities_loading))
                }
            }
            is MunicipalityState.Error -> Box(modifier, contentAlignment = Alignment.Center) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.v2_municipalities_error),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(stringResource(R.string.v2_municipalities_error_hint))
                    Button(onClick = { viewModel.reload(chooseAfterLoad = current.choosing) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.v2_retry))
                    }
                }
            }
            is MunicipalityState.Ready -> {
                val selected = current.selected
                if (current.choosing || selected == null) {
                    BackHandler(enabled = current.saving || selected != null) {
                        if (!current.saving) viewModel.cancelSelection()
                    }
                    MunicipalitySelector(
                        state = current,
                        modifier = modifier,
                        onChoose = viewModel::select,
                        onCancel = viewModel::cancelSelection,
                        onRefresh = { viewModel.reload(chooseAfterLoad = true) }
                    )
                } else {
                    SelectedMunicipality(
                        municipality = selected,
                        modifier = modifier,
                        onChange = viewModel::changeMunicipality
                    )
                }
            }
        }
    }
}

@Composable
private fun MunicipalitySelector(
    state: MunicipalityState.Ready,
    modifier: Modifier,
    onChoose: (String) -> Unit,
    onCancel: () -> Unit,
    onRefresh: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var candidateId by rememberSaveable(state.selected?.id) { mutableStateOf(state.selected?.id) }
    val visible = state.available.matching(search)
    val candidate = state.available.selectedBy(candidateId)
    val focusManager = LocalFocusManager.current

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Brand()
        Text(
            text = stringResource(R.string.v2_choose_municipality),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = stringResource(R.string.v2_choose_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text(stringResource(R.string.v2_municipality_search)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            enabled = !state.saving,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (visible.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    stringResource(if (state.available.isEmpty()) R.string.v2_no_municipalities else R.string.v2_no_matches),
                    style = MaterialTheme.typography.bodyLarge
                )
                TextButton(onClick = {
                    if (state.available.isEmpty()) onRefresh() else search = ""
                }, enabled = !state.saving) {
                    Text(stringResource(if (state.available.isEmpty()) R.string.v2_retry else R.string.v2_clear_search))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visible, key = { it.id }) { municipality ->
                    MunicipalityOption(
                        municipality = municipality,
                        checked = municipality.id == candidateId,
                        enabled = !state.saving,
                        onChoose = {
                            candidateId = municipality.id
                            focusManager.clearFocus()
                        }
                    )
                }
            }
        }

        if (state.saveFailed) {
            Text(
                stringResource(R.string.v2_selection_save_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Button(
            onClick = { candidate?.let { onChoose(it.id) } },
            enabled = candidate != null && !state.saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (state.saving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.size(8.dp))
            }
            Text(stringResource(if (state.saving) R.string.v2_saving else R.string.v2_continue))
        }
        if (state.selected != null) {
            TextButton(
                onClick = onCancel,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.v2_cancel))
            }
        }
    }
}

@Composable
private fun MunicipalityOption(
    municipality: Municipality,
    checked: Boolean,
    enabled: Boolean,
    onChoose: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth()
            .selectable(
                selected = checked,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onChoose
            ),
        shape = RoundedCornerShape(14.dp),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(
            containerColor = if (checked) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    municipality.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    municipality.province,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            RadioButton(selected = checked, onClick = null, enabled = enabled)
        }
    }
}

@Composable
private fun SelectedMunicipality(
    municipality: Municipality,
    modifier: Modifier,
    onChange: () -> Unit
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Brand()
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.v2_your_municipality),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    municipality.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(municipality.province, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.v2_municipality_saved), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button(onClick = onChange, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Text(stringResource(R.string.v2_change_municipality))
        }
    }
}

@Composable
private fun Brand() {
    Text(
        stringResource(R.string.v2_brand),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}
