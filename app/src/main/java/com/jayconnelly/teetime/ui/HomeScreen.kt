package com.jayconnelly.teetime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jayconnelly.teetime.data.PhoneSettings
import com.jayconnelly.teetime.model.TeeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onTalk: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.showSettings) {
        SettingsScreen(
            settings = state.settings,
            busy = state.busy,
            message = state.message,
            onBack = { viewModel.showSettings(false) },
            onSave = viewModel::saveSettings,
            onTest = viewModel::testConnection,
        )
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tee times") },
                actions = {
                    TextButton(onClick = { viewModel.showSettings(true) }) { Text("Settings") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val snapshot = state.snapshot
            Text(
                text = when {
                    snapshot == null -> "Nothing saved on this phone yet."
                    snapshot.teeTimes.isEmpty() -> "No tee times in the last snapshot."
                    else -> "Saved ${snapshot.fetchedAt}"
                },
            )
            snapshot?.portalNote?.let { Text(it) }
            state.message?.let { Text(it) }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(snapshot?.teeTimes.orEmpty(), key = { it.id }) { teeTime ->
                    TeeTimeCard(teeTime)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::sync, enabled = !state.busy, modifier = Modifier.weight(1f)) {
                    Text("Sync")
                }
                OutlinedButton(
                    onClick = viewModel::readAloud,
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Read")
                }
            }
            Button(
                onClick = {
                    if (state.talking) viewModel.stopTalking() else onTalk()
                },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.talking) "Stop" else "Talk")
            }
        }
    }
}

@Composable
private fun TeeTimeCard(teeTime: TeeTime) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${teeTime.person} · ${teeTime.courseLabel}")
            Text("${teeTime.playDateDisplay ?: teeTime.playDate} · ${teeTime.playTimeDisplay ?: teeTime.playTime}")
            Text(if (teeTime.source == "portal") "On the club page" else "Scheduled on the PC")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    settings: PhoneSettings,
    busy: Boolean,
    message: String?,
    onBack: () -> Unit,
    onSave: (PhoneSettings) -> Unit,
    onTest: () -> Unit,
) {
    var url by remember { mutableStateOf(settings.baseUrl) }
    var token by remember { mutableStateOf(settings.apiToken) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("The PC address is the Tailscale name, for example http://your-pc.tailnet.ts.net:8765")
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("PC address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("API token") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            message?.let { Text(it) }
            Button(
                onClick = { onSave(PhoneSettings(url, token)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save")
            }
            OutlinedButton(onClick = onTest, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Test connection")
            }
        }
    }
}
