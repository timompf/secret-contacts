package de.timompf.secretcontacts.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.importer.ImportPlan
import de.timompf.secretcontacts.ui.common.ErrorText
import de.timompf.secretcontacts.ui.common.FixedSlotText
import de.timompf.secretcontacts.ui.common.PrimaryButton
import de.timompf.secretcontacts.ui.common.SectionCard
import de.timompf.secretcontacts.ui.common.VisibilityIcon
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_IMPORT_BYTES = 50 * 1024 * 1024

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(app: App, onDuplicates: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    var bookId by remember { mutableStateOf(0L) }
    var text by remember { mutableStateOf<String?>(null) }
    var plan by remember { mutableStateOf<ImportPlan?>(null) }
    /** New contacts that resemble one in any book. They are imported all the same. */
    var similar by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(books) {
        if (bookId == 0L && books.isNotEmpty()) bookId = books.first().id
    }
    // The plan depends on the target book, because duplicates are checked against it.
    LaunchedEffect(text, bookId) {
        val content = text
        plan = if (content != null && bookId != 0L) app.repository.planImport(bookId, content) else null
        // After the import the text is gone, but the number still decides about the way to the duplicates.
        plan?.let { similar = app.repository.similarCount(it.toCreate) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        error = null
        message = null
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > MAX_IMPORT_BYTES) null else String(bytes, Charsets.UTF_8)
                    }
                }.getOrNull()
            }
            if (content == null) error = context.getString(R.string.import_read_error) else text = content
            similar = 0
            busy = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { FixedSlotText { Text(stringResource(R.string.import_title)) } },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        SystemBarIcons(top = MaterialTheme.colorScheme.background, bottom = MaterialTheme.colorScheme.background)
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.import_intro), style = MaterialTheme.typography.bodyLarge)

            SectionCard(stringResource(R.string.import_steps_title)) {
                Text(
                    stringResource(R.string.import_steps),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            SectionCard(stringResource(R.string.import_target)) {
                for (book in books) {
                    ListItem(
                        headlineContent = { Text(book.name) },
                        supportingContent = {
                            Text(stringResource(if (book.visibleToOtherApps) R.string.book_visible_short else R.string.book_hidden_short))
                        },
                        leadingContent = { RadioButton(selected = bookId == book.id, onClick = null) },
                        trailingContent = { VisibilityIcon(!book.visibleToOtherApps, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().selectable(bookId == book.id, role = Role.RadioButton) { bookId = book.id },
                    )
                }
            }

            OutlinedButton(onClick = { picker.launch(arrayOf("text/x-vcard", "text/vcard", "text/directory", "*/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (text == null) R.string.import_pick else R.string.import_pick_other))
            }

            ErrorText(error)
            message?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            if (message != null && similar > 0) {
                OutlinedButton(onClick = onDuplicates, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.import_show_duplicates)) }
            }

            plan?.let { p ->
                SectionCard(stringResource(R.string.import_found)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(pluralStringResource(R.plurals.import_new, p.toCreate.size, p.toCreate.size), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.import_duplicates, p.skippedDuplicates), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (similar > 0) {
                            Text(pluralStringResource(R.plurals.import_similar, similar, similar), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (p.failed > 0) {
                            Text(stringResource(R.string.import_failed, p.failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                PrimaryButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                app.repository.applyImport(bookId, p)
                                message = context.resources.getQuantityString(R.plurals.import_done, p.toCreate.size, p.toCreate.size)
                                text = null
                            } catch (e: Exception) {
                                error = e.message ?: context.getString(R.string.error_unknown)
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && p.toCreate.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(pluralStringResource(R.plurals.import_start, p.toCreate.size, p.toCreate.size)) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
