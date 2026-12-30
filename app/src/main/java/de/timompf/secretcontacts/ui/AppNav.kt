package de.timompf.secretcontacts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.ui.calls.CallLogScreen
import de.timompf.secretcontacts.ui.common.FixedSlotText
import de.timompf.secretcontacts.ui.contacts.ContactDetailScreen
import de.timompf.secretcontacts.ui.contacts.ContactEditScreen
import de.timompf.secretcontacts.ui.contacts.ContactListScreen
import de.timompf.secretcontacts.ui.duplicates.DuplicateReviewScreen
import de.timompf.secretcontacts.ui.duplicates.DuplicatesScreen
import de.timompf.secretcontacts.ui.settings.ImportScreen
import de.timompf.secretcontacts.ui.settings.SettingsScreen
import de.timompf.secretcontacts.ui.setup.SetupScreen
import de.timompf.secretcontacts.ui.theme.ListWorld
import de.timompf.secretcontacts.ui.theme.SplitWorld
import de.timompf.secretcontacts.ui.theme.WorldSplit
import de.timompf.secretcontacts.ui.theme.frameColor

private val mainRoutes = listOf("contacts", "calls", "settings")

@Composable
fun AppNav(app: App) {
    val nav = rememberNavController()
    val start = remember { if (app.repository.hasSetup) "contacts" else "setup" }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    // Null until the first load, so that no empty list flashes up.
    val rows by app.repository.rows.collectAsStateWithLifecycle(initialValue = null)
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = null)

    // The contact list shows light or dark books, the bar below it follows.
    val listWorld = rememberSaveable(saver = ListWorld.Saver) { ListWorld(hidden = false) }
    val barSplit = remember(route) { { if (route == "contacts") listWorld.split() else WorldSplit.whole(false) } }

    fun openEdit(id: Long = 0, book: Long = 0, number: String = "") {
        nav.navigate("edit?id=$id&book=$book&number=${android.net.Uri.encode(number)}")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Screens without the bar take care of the system bars themselves.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (route in mainRoutes) {
                SplitWorld(barSplit) {
                    val scheme = MaterialTheme.colorScheme
                    NavigationBar(containerColor = scheme.surface, tonalElevation = 0.dp) {
                        val items = listOf(
                            Triple("contacts", Icons.Outlined.People, R.string.nav_contacts),
                            Triple("calls", Icons.Outlined.Call, R.string.nav_calls),
                            Triple("settings", Icons.Outlined.Settings, R.string.nav_settings),
                        )
                        for ((target, icon, label) in items) {
                            val selected = route == target
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    nav.navigate(target) {
                                        popUpTo("contacts") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { FixedSlotText { Text(stringResource(label), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1) } },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = scheme.onSecondaryContainer,
                                    selectedTextColor = scheme.onSurface,
                                    // In the dark theme the bar is brighter than the page, only the page color stands out on it.
                                    indicatorColor = if (isSystemInDarkTheme()) scheme.background else scheme.secondaryContainer,
                                    unselectedIconColor = scheme.onSurfaceVariant,
                                    unselectedTextColor = scheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = start, modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable("setup") {
                SetupScreen(app, reselect = false, allowLocal = true, onBack = null, onDone = {
                    nav.navigate("contacts") { popUpTo("setup") { inclusive = true } }
                })
            }
            composable("books") {
                SetupScreen(app, reselect = true, allowLocal = false, onBack = { nav.popBackStack() }, onDone = { nav.popBackStack() })
            }
            // Connecting a server later, when the app was started without one.
            composable("connect") {
                SetupScreen(app, reselect = false, allowLocal = false, onBack = { nav.popBackStack() }, onDone = { nav.popBackStack() })
            }
            composable("contacts") {
                val loadedRows = rows
                val loadedBooks = books
                if (loadedRows == null || loadedBooks == null) {
                    Box(Modifier.fillMaxSize().background(frameColor()))
                    return@composable
                }
                ContactListScreen(
                    app,
                    rows = loadedRows,
                    bookList = loadedBooks,
                    onOpen = { nav.navigate("contact/$it") },
                    onNew = { bookId -> openEdit(book = bookId) },
                    world = listWorld,
                )
            }
            composable("calls") {
                CallLogScreen(
                    app,
                    onOpenContact = { nav.navigate("contact/$it") },
                    onCreateContact = { number -> openEdit(number = number) },
                )
            }
            composable("settings") {
                SettingsScreen(
                    app,
                    onImport = { nav.navigate("import") },
                    onDuplicates = { nav.navigate("duplicates") },
                    onChangeBooks = { nav.navigate("books") },
                    onConnect = { nav.navigate("connect") },
                    onLoggedOut = { nav.navigate("setup") { popUpTo(nav.graph.id) { inclusive = true } } },
                )
            }
            composable("import") { ImportScreen(app, onDuplicates = { nav.navigate("duplicates") }, onBack = { nav.popBackStack() }) }
            composable("duplicates") {
                DuplicatesScreen(app, rows.orEmpty(), books.orEmpty(), onOpen = { nav.navigate("duplicate/$it") }, onBack = { nav.popBackStack() })
            }
            composable("duplicate/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                DuplicateReviewScreen(
                    app,
                    contactId = backStack.arguments?.getLong("id") ?: 0,
                    onMerged = { merged ->
                        nav.popBackStack()
                        // The contact it was opened from no longer exists, the merged one takes its place.
                        if (nav.currentDestination?.route == "contact/{id}") {
                            nav.popBackStack()
                            nav.navigate("contact/$merged")
                        }
                    },
                    onBack = { nav.popBackStack() },
                )
            }
            composable("contact/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                val id = backStack.arguments?.getLong("id") ?: 0
                ContactDetailScreen(app, id, onBack = { nav.popBackStack() }, onEdit = { openEdit(id = id) }, onDuplicates = { nav.navigate("duplicate/$id") })
            }
            composable(
                "edit?id={id}&book={book}&number={number}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("book") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("number") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { backStack ->
                val args = backStack.arguments
                ContactEditScreen(
                    app,
                    contactId = args?.getLong("id")?.takeIf { it != 0L },
                    initialBookId = args?.getLong("book")?.takeIf { it != 0L },
                    initialNumber = args?.getString("number").orEmpty(),
                    onDone = { moved ->
                        nav.popBackStack()
                        // A moved contact is a new one in the other book, the detail view of the old one is empty.
                        if (moved) nav.popBackStack()
                    },
                )
            }
        }
    }
}
