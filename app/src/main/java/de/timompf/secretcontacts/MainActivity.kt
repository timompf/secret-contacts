package de.timompf.secretcontacts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import de.timompf.secretcontacts.ui.AppNav
import de.timompf.secretcontacts.ui.theme.SecretContactsTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as App
        setContent {
            SecretContactsTheme {
                AppNav(app)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // OxygenOS may delay background work, so every opening of the app syncs as well.
        val app = application as App
        if (app.repository.account() != null) {
            lifecycleScope.launch {
                val summary = app.repository.syncAll()
                if (summary.conflicts.isNotEmpty()) app.notifyConflicts(summary.conflicts)
            }
        }
    }
}
