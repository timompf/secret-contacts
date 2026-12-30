package de.timompf.secretcontacts

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.timompf.secretcontacts.data.ContactRepository
import de.timompf.secretcontacts.data.Credentials
import de.timompf.secretcontacts.data.Prefs
import de.timompf.secretcontacts.data.db.AppDatabase
import de.timompf.secretcontacts.mirror.ContactsMirror
import de.timompf.secretcontacts.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var db: AppDatabase
        private set
    lateinit var prefs: Prefs
        private set
    lateinit var repository: ContactRepository
        private set
    lateinit var mirror: ContactsMirror
        private set

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.create(this)
        prefs = Prefs(this)
        mirror = ContactsMirror(this, db)
        repository = ContactRepository(db, Credentials(this), prefs, mirror, scope) { SyncScheduler.syncSoon(this) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_sync), NotificationManager.IMPORTANCE_DEFAULT),
        )
        SyncScheduler.schedulePeriodic(this)
        // Columns added by an update are filled once for the contacts that are already there.
        if (prefs.indexVersion < INDEX_VERSION) {
            scope.launch(Dispatchers.IO) {
                runCatching { repository.reindexAll() }.onSuccess { prefs.indexVersion = INDEX_VERSION }
            }
        }
    }

    /** Tells the user which local changes lost against the server. */
    fun notifyConflicts(names: List<String>) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = getString(R.string.conflict_text, names.joinToString(", "))
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.conflict_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(1, notification)
    }

    companion object {
        const val CHANNEL = "sync"
        private const val INDEX_VERSION = 3
    }
}
