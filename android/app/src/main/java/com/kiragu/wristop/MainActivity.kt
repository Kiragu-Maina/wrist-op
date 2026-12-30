package com.kiragu.wristop

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.EventSource
import com.kiragu.wristop.model.IncomingEvent
import com.kiragu.wristop.model.WristMode
import com.kiragu.wristop.service.PhoneNotificationGatekeeper
import com.kiragu.wristop.service.RoutineScheduler
import com.kiragu.wristop.service.WristNotifier
import com.kiragu.wristop.service.WristOpTileService
import com.kiragu.wristop.ui.CommandCenterScreen
import com.kiragu.wristop.ui.WristOpTheme

class MainActivity : ComponentActivity() {

    private var hasListenerAccess by mutableStateOf(false)
    private var hasPostPermission by mutableStateOf(false)
    private var isNtfyInstalled by mutableStateOf(false)
    private var isMiFitnessInstalled by mutableStateOf(false)

    private val postNotifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPostPermission = granted || WristNotifier.hasPostPermission(this)
    }

    // Native Android Contacts Picker - grants temporary URI read access, zero READ_CONTACTS permission needed
    private val pickContactLauncher = registerForActivityResult(
        ActivityResultContracts.PickContact()
    ) { contactUri: Uri? ->
        if (contactUri != null) {
            resolveContactDisplayName(contactUri)?.let { displayName ->
                val store = (application as WristOpApp).store
                store.addVip(displayName)
                Toast.makeText(this, "Added $displayName to VIPs", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShortcutIntent(intent)
        refreshSystemState()

        val store = (application as WristOpApp).store

        setContent {
            WristOpTheme {
                val snapshot by store.snapshot.collectAsState()

                CommandCenterScreen(
                    snapshot = snapshot,
                    hasListenerAccess = hasListenerAccess,
                    hasPostPermission = hasPostPermission,
                    isNtfyInstalled = isNtfyInstalled,
                    isMiFitnessInstalled = isMiFitnessInstalled,
                    onOpenListenerSettings = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onRequestPostPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onPickContact = {
                        pickContactLauncher.launch(null)
                    },
                    onOpenNtfy = { openAppOrPlayStore(PhoneNotificationGatekeeper.NTFY_PACKAGE) },
                    onOpenMiFitness = { openAppOrPlayStore(MI_FITNESS_PACKAGE) },
                    onModeChange = { mode ->
                        store.setMode(mode)
                        requestTileRefresh()
                    },
                    onTestBuzz = {
                        val event = IncomingEvent(
                            source = EventSource.TEST,
                            sourceKey = "test:manual",
                            tag = "TEST",
                            title = "WristOp Ready",
                            body = "Mi Fitness bridge working. High-signal mode active.",
                            tier = AlertTier.INTENTIONAL
                        )
                        val result = store.evaluateAndRecord(event)
                        if (result.allowed && result.card != null) {
                            WristNotifier.post(this, result.card)
                        }
                    },
                    onAddVip = { store.addVip(it) },
                    onToggleVip = { store.toggleVip(it) },
                    onRemoveVip = { store.removeVip(it) },
                    onSaveGroupFilter = { id, platform, name, kw, ex, tier ->
                        store.saveGroupFilter(id, platform, name, kw, ex, tier)
                    },
                    onToggleGroupFilter = { store.toggleGroupFilter(it) },
                    onRemoveGroupFilter = { store.removeGroupFilter(it) },
                    onAddNudge = { h, m, title, action ->
                        val created = store.addNudge(h, m, title, action)
                        if (created != null) {
                            RoutineScheduler.scheduleNext(this, created, forceTomorrow = false)
                        }
                    },
                    onToggleNudge = { id ->
                        val updated = store.toggleNudge(id)
                        RoutineScheduler.syncAll(this, updated)
                    },
                    onRemoveNudge = { id ->
                        RoutineScheduler.cancel(this, id)
                        store.removeNudge(id)
                    },
                    onBudgetChange = { store.setDailyBudget(it) },
                    onDedupeChange = { store.setDedupeMinutes(it) },
                    onAutoDismissNtfyChange = { store.setAutoDismissNtfy(it) },
                    onClearAudit = { store.clearAuditLog() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcutIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshSystemState()
    }

    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action != ACTION_SET_MODE) return
        val modeName = intent.getStringExtra("mode") ?: return
        val mode = runCatching { WristMode.valueOf(modeName) }.getOrNull() ?: return
        val store = (application as WristOpApp).store
        store.setMode(mode)
        requestTileRefresh()
    }

    private fun refreshSystemState() {
        val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(this)
        hasListenerAccess = enabledListeners.contains(packageName)
        hasPostPermission = WristNotifier.hasPostPermission(this)
        isNtfyInstalled = packageManager.getLaunchIntentForPackage(PhoneNotificationGatekeeper.NTFY_PACKAGE) != null
        isMiFitnessInstalled = packageManager.getLaunchIntentForPackage(MI_FITNESS_PACKAGE) != null
    }

    private fun resolveContactDisplayName(contactUri: Uri): String? {
        val projection = arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
        return runCatching {
            contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun openAppOrPlayStore(targetPackage: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
        if (launchIntent != null) {
            startActivity(launchIntent)
        } else {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$targetPackage")
            )
            runCatching { startActivity(marketIntent) }
        }
    }

    private fun requestTileRefresh() {
        runCatching {
            TileService.requestListeningState(
                this,
                ComponentName(this, WristOpTileService::class.java)
            )
        }
    }

    companion object {
        const val ACTION_SET_MODE = "com.kiragu.wristop.ACTION_SET_MODE"
        const val MI_FITNESS_PACKAGE = "com.xiaomi.wearable"
    }
}
