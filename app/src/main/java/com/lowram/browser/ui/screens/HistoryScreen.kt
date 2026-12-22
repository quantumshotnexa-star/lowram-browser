@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lowram.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lowram.browser.data.model.HistoryEntry
import com.lowram.browser.viewmodel.BrowserViewModel

@Composable
fun HistoryScreen(viewModel: BrowserViewModel, onBack: () -> Unit, onOpenUrl: (String) -> Unit, onClear: () -> Unit) {
    val history by viewModel.historyRepo.all().collectAsState(initial = emptyList())
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("History") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
                actions = { TextButton(onClick = onClear) { Text("Clear") } })
        }
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            items(history, key = { it.id }) { h ->
                ListItem(
                    headlineContent = { Text(h.title) },
                    supportingContent = { Text(h.url) },
                    modifier = Modifier.clickable { onOpenUrl(h.url) }
                )
            }
        }
    }
}
