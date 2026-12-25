package de.timompf.secretcontacts.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.dav.RemoteBook
import de.timompf.secretcontacts.data.Account
import de.timompf.secretcontacts.ui.common.FormField
import de.timompf.secretcontacts.ui.common.PrimaryButton
import de.timompf.secretcontacts.ui.common.SectionCard
import de.timompf.secretcontacts.ui.common.VisibilityIcon
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import de.timompf.secretcontacts.ui.theme.World
import de.timompf.secretcontacts.ui.theme.frameColor
import de.timompf.secretcontacts.ui.theme.worldBackground
import kotlinx.coroutines.launch

/**
 * First setup in three steps (server, books, done). With [reselect] it starts at the book
 * selection with the saved login, to add or remove books later.
 */
@Composable
fun SetupScreen(app: App, reselect: Boolean, allowLocal: Boolean, onBack: (() -> Unit)?, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val saved = remember { app.repository.account() }
    var step by rememberSaveable { mutableIntStateOf(if (reselect) 1 else 0) }
    var url by rememberSaveable { mutableStateOf(saved?.url.orEmpty()) }
    var user by rememberSaveable { mutableStateOf(saved?.username.orEmpty()) }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<List<RemoteBook>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var account by remember { mutableStateOf(saved) }

    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone() }

    fun connect(candidate: Account) {
        busy = true
        error = null
        scope.launch {
            try {
                val books = app.repository.discover(candidate.url, candidate.username, candidate.password)
                found = books
                val existing = app.db.let { db -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { db.books().all().map { it.url }.toSet() } }
                selected = if (existing.isEmpty()) books.map { it.url }.toSet() else books.map { it.url }.filter { it in existing }.toSet()
                account = candidate
                step = 1
            } catch (e: Exception) {
                error = e.message ?: app.getString(R.string.error_unknown)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (reselect && saved != null) connect(saved)
        // The list of found books does not survive a restart of the screen: start over.
        if (!reselect && step == 1 && found.isEmpty()) step = 0
    }

    val background = MaterialTheme.colorScheme.background
    // Only the very first view shows the two worlds, later steps need the room.
    val welcome = step == 0 && onBack == null
    SystemBarIcons(top = if (welcome) welcomeColor() else background, bottom = background)
    Column(Modifier.fillMaxSize().background(background).imePadding().verticalScroll(rememberScrollState())) {
        if (welcome) TwoWorlds() else Spacer(Modifier.statusBarsPadding())
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp, top = 8.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        }
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(if (onBack != null) 0.dp else 12.dp))
            if (!reselect) {
                Text(
                    stringResource(R.string.setup_step, step + 1, 3),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(
                    when {
                        reselect -> R.string.books_change_title
                        step == 0 -> R.string.setup_server_title
                        step == 1 -> R.string.setup_books_title
                        else -> R.string.setup_done_title
                    },
                ),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )

            when (step) {
                0 -> {
                    Text(stringResource(R.string.setup_server_intro), style = MaterialTheme.typography.bodyLarge)
                    FormField(
                        url, { url = it }, stringResource(R.string.setup_url),
                        placeholder = "http://192.168.1.10/baikal/dav.php",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    if (url.trim().startsWith("http://")) {
                        Text(stringResource(R.string.setup_http_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FormField(user, { user = it }, stringResource(R.string.setup_user))
                    FormField(
                        password, { password = it }, stringResource(R.string.setup_password),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    ErrorText(error)
                    PrimaryButton(
                        onClick = { connect(Account(url.trim(), user.trim(), password)) },
                        enabled = !busy && url.isNotBlank() && user.isNotBlank() && password.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        } else {
                            Text(stringResource(R.string.setup_connect))
                        }
                    }
                    if (allowLocal) {
                        Text(stringResource(R.string.setup_local_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(
                            onClick = {
                                busy = true
                                scope.launch {
                                    app.repository.startLocal(app.getString(R.string.local_book_default))
                                    busy = false
                                    onDone()
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.setup_local)) }
                    }
                }
                1 -> {
                    if (busy && found.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else {
                        Text(stringResource(R.string.setup_books_intro), style = MaterialTheme.typography.bodyLarge)
                        SectionCard(title = null) {
                            for (book in found) {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        selected = if (book.url in selected) selected - book.url else selected + book.url
                                    }.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(checked = book.url in selected, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                                    Text(book.displayName, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                        if (reselect) {
                            Text(stringResource(R.string.books_change_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(stringResource(R.string.setup_books_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        ErrorText(error)
                        PrimaryButton(
                            onClick = {
                                val login = account ?: return@PrimaryButton
                                busy = true
                                scope.launch {
                                    try {
                                        app.repository.applyBookSelection(login, found, found.filter { it.url in selected })
                                        app.scope.launch { app.repository.syncAll() }
                                        if (reselect) onDone() else step = 2
                                    } catch (e: Exception) {
                                        error = e.message ?: app.getString(R.string.error_unknown)
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            enabled = !busy && found.isNotEmpty() && selected.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(if (reselect) R.string.save else R.string.next)) }
                    }
                }
                else -> {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                    Text(stringResource(R.string.setup_done_text), style = MaterialTheme.typography.bodyLarge)
                    PrimaryButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onDone()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.setup_finish)) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ErrorText(error: String?) {
    if (error != null) {
        Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

/** Explains the idea of the app before the first step: light is visible to other apps, dark is hidden. */
@Composable
private fun TwoWorlds() {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        for (hidden in listOf(false, true)) {
            World(hidden) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (hidden) MaterialTheme.colorScheme.background else welcomeColor())
                        .statusBarsPadding()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VisibilityIcon(hidden, Modifier.size(44.dp))
                    Text(stringResource(if (hidden) R.string.hidden else R.string.visible), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** A little stronger than the page below it. In the dark theme the frame would be too close to the hidden half. */
@Composable
private fun welcomeColor(): Color = if (isSystemInDarkTheme()) worldBackground(hidden = false) else frameColor()
