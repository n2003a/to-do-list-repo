package com.nehal.todolist

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.nehal.todolist.data.TaskRepository
import com.nehal.todolist.i18n.Strings
import com.nehal.todolist.settings.SettingsStore
import com.nehal.todolist.ui.theme.ToDoTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The small window that the widget's + button opens. */
class QuickAddActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = SettingsStore(this)
        setContent {
            val strings = Strings.of(settings.language)
            val repository = remember { TaskRepository.get(applicationContext) }
            val scope = rememberCoroutineScope()
            var text by rememberSaveable { mutableStateOf("") }
            var isSaving by rememberSaveable { mutableStateOf(false) }
            var saveFailed by rememberSaveable { mutableStateOf(false) }
            val saveTask = {
                if (!isSaving && text.isNotBlank()) {
                    isSaving = true
                    saveFailed = false
                    submit(text, repository, scope) { succeeded ->
                        isSaving = false
                        if (succeeded) finish() else saveFailed = true
                    }
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides
                    if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                ToDoTheme(settings.theme) {
                    Dialog(onDismissRequest = { if (!isSaving) finish() }) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(strings.quickAddTitle, style = MaterialTheme.typography.titleLarge)
                                OutlinedTextField(
                                    value = text,
                                    onValueChange = { text = it },
                                    placeholder = { Text(strings.taskHint) },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !isSaving,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { saveTask() }),
                                )
                                if (saveFailed) {
                                    Text(
                                        strings.actionFailed,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(onClick = { finish() }, enabled = !isSaving) { Text(strings.cancel) }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = { saveTask() },
                                        enabled = text.isNotBlank() && !isSaving,
                                    ) {
                                        Text(strings.save)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun submit(
        text: String,
        repository: TaskRepository,
        scope: CoroutineScope,
        onResult: (Boolean) -> Unit,
    ) {
        val title = text.trim()
        if (title.isEmpty()) return
        scope.launch {
            try {
                repository.add(title)
                onResult(true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                Log.e(TAG, "Could not save quick-add task", exception)
                onResult(false)
            }
        }
    }

    companion object {
        private const val TAG = "QuickAddActivity"
    }
}
