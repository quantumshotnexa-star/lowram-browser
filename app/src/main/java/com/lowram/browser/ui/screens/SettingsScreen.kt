@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lowram.browser.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lowram.browser.viewmodel.BrowserViewModel

@Composable
fun SettingsScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp)) {
            TextButton(onClick = { viewModel.clearBrowsingData() }) { Text("Clear cache and browsing data") }
            Spacer(Modifier.height(8.dp))
            Text("LowRam Browser v1.0", style = MaterialTheme.typography.bodySmall)
        }
    }
}
