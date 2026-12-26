package com.nehal.todolist.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nehal.todolist.R
import com.nehal.todolist.data.Task
import com.nehal.todolist.i18n.AppLanguage
import com.nehal.todolist.i18n.Strings
import com.nehal.todolist.i18n.UiStrings
import com.nehal.todolist.settings.SettingsStore
import com.nehal.todolist.settings.ThemeMode
import com.nehal.todolist.ui.theme.ToDoTheme
import com.nehal.todolist.widget.TodoWidgetProvider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoApp(settings: SettingsStore) {
    val language = settings.language
    val themeMode = settings.theme
    val strings = Strings.of(language)
    val context = LocalContext.current
    val viewModel: TaskViewModel = viewModel(factory = TaskViewModel.factory(context.applicationContext))

    val active by viewModel.active.collectAsStateWithLifecycle()
    val completed by viewModel.completed.collectAsStateWithLifecycle()
    val actionFailureCount by viewModel.actionFailureCount.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var dialogSaveFailed by remember { mutableStateOf(false) }
    var dialogSaving by remember { mutableStateOf(false) }

    LaunchedEffect(actionFailureCount, strings.actionFailed) {
        if (actionFailureCount > 0) snackbarHostState.showSnackbar(strings.actionFailed)
    }

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var themeMenuOpen by remember { mutableStateOf(false) }
    var taskPendingDelete by remember { mutableStateOf<Task?>(null) }
    var confirmingClearCompleted by remember { mutableStateOf(false) }

    // A language or theme change also changes how the widget looks.
    LaunchedEffect(language, themeMode) { TodoWidgetProvider.updateAll(context) }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        ToDoTheme(themeMode) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = { Text(strings.appName) },
                        actions = {
                            TextButton(
                                modifier = Modifier.testTag("switch-language"),
                                onClick = {
                                    settings.updateLanguage(
                                        if (language == AppLanguage.URDU) AppLanguage.ENGLISH else AppLanguage.URDU,
                                    )
                                },
                            ) {
                                Text(strings.switchLanguage)
                            }
                            Box {
                                IconButton(onClick = { themeMenuOpen = true }) {
                                    Icon(Icons.Default.Settings, contentDescription = strings.themeTitle)
                                }
                                DropdownMenu(
                                    expanded = themeMenuOpen,
                                    onDismissRequest = { themeMenuOpen = false },
                                ) {
                                    ThemeMode.entries.forEach { mode ->
                                        val label = when (mode) {
                                            ThemeMode.SYSTEM -> strings.themeSystem
                                            ThemeMode.LIGHT -> strings.themeLight
                                            ThemeMode.DARK -> strings.themeDark
                                        }
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                settings.updateTheme(mode)
                                                themeMenuOpen = false
                                            },
                                            trailingIcon = {
                                                if (themeMode == mode) {
                                                    Icon(Icons.Default.Check, contentDescription = null)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                },
                floatingActionButton = {
                    ExtendedFloatingActionButton(
                        modifier = Modifier.testTag("add-task"),
                        onClick = {
                            dialogSaveFailed = false
                            dialogSaving = false
                            adding = true
                        },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text(strings.add) },
                    )
                },
            ) { padding ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item { SectionTitle(strings.pendingSection) }
                    if (active.isEmpty()) {
                        item { EmptyHint(strings.noPending) }
                    } else {
                        items(active, key = { "active-${it.id}" }) { task ->
                            TaskRow(
                                task = task,
                                strings = strings,
                                done = false,
                                onToggle = { viewModel.complete(task.id) },
                                onEdit = {
                                    dialogSaveFailed = false
                                    dialogSaving = false
                                    editing = task
                                },
                                onDelete = { taskPendingDelete = task },
                            )
                        }
                    }

                    item { SectionTitle(strings.completedSection, Modifier.padding(top = 16.dp)) }
                    if (completed.isEmpty()) {
                        item { EmptyHint(strings.noCompleted) }
                    } else {
                        items(completed, key = { "done-${it.id}" }) { task ->
                            TaskRow(
                                task = task,
                                strings = strings,
                                done = true,
                                onToggle = { viewModel.restore(task.id) },
                                onEdit = {
                                    dialogSaveFailed = false
                                    dialogSaving = false
                                    editing = task
                                },
                                onDelete = { viewModel.delete(task.id) },
                            )
                        }
                        item {
                            TextButton(
                                onClick = { confirmingClearCompleted = true },
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Text(strings.clearCompleted)
                            }
                        }
                    }
                }
            }

            if (adding) {
                TaskDialog(
                    title = strings.addTaskTitle,
                    initial = "",
                    strings = strings,
                    saveFailed = dialogSaveFailed,
                    isSaving = dialogSaving,
                    onDismiss = {
                        if (!dialogSaving) {
                            adding = false
                            dialogSaveFailed = false
                        }
                    },
                    onSave = { title ->
                        if (!dialogSaving) {
                            dialogSaveFailed = false
                            dialogSaving = true
                            viewModel.add(
                                title,
                                onSuccess = {
                                    dialogSaving = false
                                    adding = false
                                },
                                onFailure = {
                                    dialogSaving = false
                                    dialogSaveFailed = true
                                },
                            )
                        }
                    },
                )
            }

            editing?.let { task ->
                TaskDialog(
                    title = strings.editTaskTitle,
                    initial = task.title,
                    strings = strings,
                    saveFailed = dialogSaveFailed,
                    isSaving = dialogSaving,
                    onDismiss = {
                        if (!dialogSaving) {
                            editing = null
                            dialogSaveFailed = false
                        }
                    },
                    onSave = { title ->
                        if (!dialogSaving) {
                            dialogSaveFailed = false
                            dialogSaving = true
                            viewModel.edit(
                                task.id,
                                title,
                                onSuccess = {
                                    dialogSaving = false
                                    editing = null
                                },
                                onFailure = {
                                    dialogSaving = false
                                    dialogSaveFailed = true
                                },
                            )
                        }
                    },
                )
            }

            taskPendingDelete?.let { task ->
                AlertDialog(
                    onDismissRequest = { taskPendingDelete = null },
                    title = { Text(strings.confirmDeletion) },
                    text = { Text(strings.deleteTaskConfirmation) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.delete(task.id)
                                taskPendingDelete = null
                            },
                        ) { Text(strings.delete) }
                    },
                    dismissButton = {
                        TextButton(onClick = { taskPendingDelete = null }) { Text(strings.cancel) }
                    },
                )
            }

            if (confirmingClearCompleted) {
                AlertDialog(
                    onDismissRequest = { confirmingClearCompleted = false },
                    title = { Text(strings.confirmDeletion) },
                    text = { Text(strings.clearCompletedConfirmation) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.clearCompleted()
                                confirmingClearCompleted = false
                            },
                        ) { Text(strings.delete) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmingClearCompleted = false }) { Text(strings.cancel) }
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun TaskRow(
    task: Task,
    strings: UiStrings,
    done: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onToggle) {
            if (done) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = strings.restore,
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_circle),
                    contentDescription = strings.complete,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(
            text = task.title,
            modifier = Modifier.weight(1f).clickable(onClick = onEdit).padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = strings.delete,
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun TaskDialog(
    title: String,
    initial: String,
    strings: UiStrings,
    saveFailed: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(strings.taskHint) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSaving,
                )
                if (saveFailed) {
                    Text(
                        strings.actionFailed,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = text.trim()
                    if (clean.isNotEmpty()) onSave(clean)
                },
                enabled = text.isNotBlank() && !isSaving,
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text(strings.cancel) }
        },
    )
}
