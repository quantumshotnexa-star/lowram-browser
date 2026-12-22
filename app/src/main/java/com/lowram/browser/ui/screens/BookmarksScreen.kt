@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lowram.browser.ui.screens

import android.compose.foundation.clickable
import android.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lowram.browser.data.model.Bookmark
import com.lowram.browser.viewmodel.BrowserViewModel
import kotlinx.corutines.launch

@Composable
fun BookmarksScreen(viewModel: BrowserViewModel, onBack: () -> Unit, onOpenUrl: (String) -> Unit) {
    val bookmarks by viewModel.bookmarkRepo.all().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    Scaffold(topBar = { TopAppBar(title = { Text("Bookmarks") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }) }) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            items(bookmarks, key = { it.id }) { b ->
                ListItem(
                    headlineContent = { Text(b.title) },
                    supportingContent = { Text(b.url) },
                    modifier = Modifier.clickable { onOpenUrl(b.url) }
                )
            }
        }
    }
}
