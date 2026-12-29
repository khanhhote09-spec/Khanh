package com.example.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.ui.components.EmptyCinemaState
import com.example.ui.components.SavedListRowCard

@Composable
fun LibraryScreen(
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    onOpenUrl: (url: String, title: String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenHomeSite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showClearDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (selectedTab == 1 && history.isNotEmpty()) {
                TextButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.testTag("library_clear_history_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_all),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("${stringResource(R.string.tab_bookmarks)} (${bookmarks.size})") },
                modifier = Modifier.testTag("library_tab_bookmarks"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("${stringResource(R.string.tab_history)} (${history.size})") },
                modifier = Modifier.testTag("library_tab_history"),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectedTab == 0) {
                if (bookmarks.isEmpty()) {
                    item {
                        EmptyCinemaState(
                            title = stringResource(R.string.empty_bookmarks_title),
                            description = stringResource(R.string.empty_bookmarks_desc),
                            actionLabel = stringResource(R.string.action_open_site),
                            onAction = onOpenHomeSite,
                        )
                    }
                } else {
                    items(bookmarks, key = { it.url }) { item ->
                        SavedListRowCard(
                            title = item.title,
                            url = item.url,
                            imageUrl = item.imageUrl,
                            timestamp = item.addedAt,
                            onClick = { onOpenUrl(item.url, item.title) },
                            onDelete = { onRemoveBookmark(item.url) },
                        )
                    }
                }
            } else {
                if (history.isEmpty()) {
                    item {
                        EmptyCinemaState(
                            title = stringResource(R.string.empty_history_title),
                            description = stringResource(R.string.empty_history_desc),
                            actionLabel = stringResource(R.string.action_open_site),
                            onAction = onOpenHomeSite,
                        )
                    }
                } else {
                    items(history, key = { it.url }) { item ->
                        SavedListRowCard(
                            title = item.title,
                            url = item.url,
                            imageUrl = item.imageUrl,
                            timestamp = item.watchedAt,
                            onClick = { onOpenUrl(item.url, item.title) },
                            onDelete = { onRemoveHistory(item.url) },
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_history_dialog_title)) },
            text = { Text(stringResource(R.string.clear_history_dialog_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
