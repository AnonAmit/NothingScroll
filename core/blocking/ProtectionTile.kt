package dev.nothingscroll

import android.app.PendingIntent
import android.content.Intent
import androidx.core.service.quicksettings.TileServiceCompat
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dagger.hilt.android.AndroidEntryPoint
import dev.nothingscroll.core.*
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@AndroidEntryPoint
class ProtectionTile : TileService() {
    @Inject lateinit var store: SettingsStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listening: Job? = null
    private fun hasTargets(p: Policy) = p.targets().any { pkg ->
        pkg !in registry || runCatching { packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }
    override fun onStartListening() {
        super.onStartListening()
        listening?.cancel()
        listening = scope.launch {
            combine(store.policy, Connection.connected) { p, service -> p to service }
                .collectLatest { (policy, service) ->
                    while (isActive) {
                        val now = ZonedDateTime.now()
                        val active = service && policy.active(now) && hasTargets(policy)
                        qsTile?.apply {
                            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                            label = getString(R.string.app_name)
                            subtitle = when {
                                !service || !policy.consent -> "Needs access"
                                !hasTargets(policy) -> "Choose apps"
                                !policy.enabled -> "Disabled"
                                active -> if (policy.strict) "Strict" else "Active"
                                policy.pauseUntil > System.currentTimeMillis() -> "Paused"
                                else -> "Off schedule"
                            }
                            updateTile()
                        }
                        delay(policy.nextChange(now))
                    }
                }
        }
    }
    override fun onStopListening() {
        listening?.cancel()
        super.onStopListening()
    }
    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { toggle() } else toggle()
    }
    private fun toggle() {
        scope.launch {
            val p = store.policy.first()
            val now = ZonedDateTime.now()
            if (!Connection.connected.value || !p.consent || !hasTargets(p) ||
                p.strict && p.active(now) || p.enabled && !p.active(now) && p.pauseUntil <= System.currentTimeMillis()) {
                openApp()
            } else store.update { current ->
                when {
                    !current.enabled || current.pauseUntil > System.currentTimeMillis() ->
                        current.copy(enabled = true, pauseUntil = 0L)
                    current.strict -> current
                    else -> current.paused(System.currentTimeMillis())
                }
            }
        }
    }
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launch = PendingIntentActivityWrapper(this, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT, false)
        TileServiceCompat.startActivityAndCollapse(this, launch)
    }
    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
