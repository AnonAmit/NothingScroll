package dev.nothingscroll

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.*
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.*
import androidx.lifecycle.compose.*
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.nothingscroll.core.*
import java.time.*
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@HiltViewModel
class ScrollModel @Inject constructor(private val store: SettingsStore, private val attempts: Attempts) : ViewModel() {
    val policy = store.policy.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val counts = attempts.observe().map { list ->
        list.map { Count(LocalDate.ofEpochDay(it.day), it.pkg, it.count) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun update(change: (Policy) -> Policy) {
        viewModelScope.launch {
            try { store.update(change) } catch (_: java.io.IOException) {
                Connection.warning.value = "Could not save settings."
            }
        }
    }
    fun clear() { viewModelScope.launch { attempts.clear() } }
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val model: ScrollModel by viewModels()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        setContent { Root(model) }
    }
}

class Ui(
    val policy: Policy, val connected: Boolean, val report: Report?, val now: ZonedDateTime,
    val installed: Map<String, String>, val update: ((Policy) -> Policy) -> Unit,
    val clear: () -> Unit, val navigate: (Int) -> Unit
) {
    val selected = policy.targets().filter { it in installed || it !in registry }
    val active get() = connected && policy.active(now) && selected.isNotEmpty()
    val paused get() = policy.pauseUntil > now.toInstant().toEpochMilli()
    fun profile(pkg: String, change: (Profile) -> Profile) = update { it.withApp(pkg, change) }
}

fun Context.accessibility() {
    runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS)) }
}

@Composable
fun Root(model: ScrollModel) {
    val policy by model.policy.collectAsStateWithLifecycle()
    val p = policy ?: return
    val connected by Connection.connected.collectAsStateWithLifecycle()
    val rows by model.counts.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var installed by remember { mutableStateOf(emptyMap<String, String>()) }
    val context = LocalContext.current
    val window = LocalActivity.current?.window
    LifecycleResumeEffect(Unit) {
        now = ZonedDateTime.now()
        installed = registry.keys.mapNotNull { pkg ->
            runCatching { pkg to context.packageManager.getPackageInfo(pkg, 0).versionName.orEmpty() }.getOrNull()
        }.toMap()
        onPauseOrDispose { }
    }
    LaunchedEffect(p) {
        while (isActive) {
            now = ZonedDateTime.now()
            delay(minOf(60000L, p.nextChange(now)))
        }
    }
    val report = remember(rows, now.toLocalDate()) { rows?.let { Report(it, now.toLocalDate()) } }
    var pending by remember(p) { mutableStateOf<((Policy) -> Policy)?>(null) }
    val ui = Ui(p, connected, report, now, installed, { change ->
        if (p.requiresApproval(change(p))) pending = change
        else model.update { current -> if (current.requiresApproval(change(current))) current else change(current) }
    }, model::clear) { tab = it }
    ScrollTheme(p.theme) {
        val light = p.theme == Palette.Light || (p.theme == Palette.System && !isSystemInDarkTheme())
        SideEffect {
            val w = window ?: return@SideEffect
            WindowCompat.getInsetsController(w,w.decorView).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
        pending?.let { change ->
            ConfirmChange(p, { pending = null }) {
                if (pending === change) model.update { if (it == p) change(it) else it }
                pending = null
            }
        }
        if (!p.consent) { Onboarding(ui); return@ScrollTheme }
        BackHandler(tab != 0) { tab = 0 }
        Scaffold(bottomBar = { Navigation(tab) { tab = it } }) { padding ->
            key(tab) {
                Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        0 -> Dashboard(ui)
                        1 -> Applications(ui)
                        2 -> Analytics(ui)
                        3 -> Preferences(ui)
                    }
                }
            }
        }
    }
}

@Composable
private fun Navigation(tab: Int, select: (Int) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        listOf("Home", "Apps", "Analytics", "Settings").forEachIndexed { i, name ->
            NavigationBarItem(tab == i, { select(i) }, icon = {
                val color = LocalContentColor.current
                if (i == 1 || i == 2) {
                    Canvas(Modifier.size(23.dp)) {
                        val s = size.width / 24
                        if (i == 1) for (x in listOf(2,13)) for (y in listOf(2,13)) {
                            drawRoundRect(color, Offset(x*s,y*s), Size(9*s,9*s), CornerRadius(2*s))
                        } else listOf(10,19,14).forEachIndexed { j, h ->
                            drawRoundRect(color, Offset((3+j*7)*s, (22-h)*s), Size(4*s,h*s), CornerRadius(s))
                        }
                    }
                } else Icon(if (i == 0) Icons.Default.Home else Icons.Default.Settings, null)
            }, label = { Text(name) }, colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Signal, indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant))
        }
    }
}
