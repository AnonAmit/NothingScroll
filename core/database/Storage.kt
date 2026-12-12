package dev.nothingscroll

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.nothingscroll.core.*
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject

@Entity(primaryKeys = ["day", "pkg"])
data class Daily(val day: Long, val pkg: String, val count: Long = 1)

@Dao
abstract class Attempts {
    @Query("SELECT * FROM Daily ORDER BY day DESC")
    abstract fun observe(): Flow<List<Daily>>
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun add(row: Daily): Long
    @Query("UPDATE Daily SET count = count + 1 WHERE day = :day AND pkg = :pkg")
    abstract suspend fun increment(day: Long, pkg: String)
    @Transaction
    open suspend fun record(pkg: String, day: Long = LocalDate.now().toEpochDay()) {
        if (add(Daily(day, pkg)) == -1L) increment(day, pkg)
    }
    @Query("DELETE FROM Daily")
    abstract suspend fun clear()
}

@Database(entities = [Daily::class], version = 1, exportSchema = true)
abstract class ScrollDatabase : RoomDatabase() {
    abstract fun attempts(): Attempts
}

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides @Singleton
    fun attempts(@ApplicationContext context: Context): Attempts =
        Room.databaseBuilder(context, ScrollDatabase::class.java, "counts.db").build().attempts()
}

private val Context.preferences by preferencesDataStore("protection")
private val key = stringPreferencesKey("policy.v1")

@Singleton
class SettingsStore @Inject constructor(@param:ApplicationContext private val context: Context) {
    val policy = context.preferences.data.map { decode(it[key]) }.distinctUntilChanged()
    suspend fun update(change: (Policy) -> Policy) {
        context.preferences.edit { prefs -> prefs[key] = encode(change(decode(prefs[key]))) }
    }
}

internal fun encode(p: Policy) = JSONObject().apply {
    put("consent", p.consent)
    put("enabled", p.enabled)
    put("mode", p.mode.name)
    put("theme", p.theme.name)
    put("until", p.pauseUntil)
    put("minutes", p.pauseMinutes)
    put("strict", p.strict)
    put("auth", p.authenticate)
    put("wait", p.waitSeconds)
    put("scheduled", p.scheduled)
    put("apps", JSONObject().apply {
        p.apps.forEach { (pkg, a) ->
            put(pkg, JSONObject().put("on", a.enabled).put("mode", a.mode?.name)
                .put("high", a.highConfidence).put("allow", a.allowlisted))
        }
    })
    put("periods", JSONArray().apply {
        p.periods.forEach {
            put(JSONObject().put("name", it.name).put("days", JSONArray(it.days.map(DayOfWeek::getValue)))
                .put("start", it.start).put("end", it.end))
        }
    })
    put("rules", JSONArray().apply {
        p.rules.forEach {
            put(JSONObject().put("pkg", it.pkg).put("id", it.id).put("text", it.text)
                .put("description", it.description).put("selected", it.selected).put("viewer", it.viewer)
                .put("action", it.action.name).put("threshold", it.threshold))
        }
    })
}.toString()

internal fun decode(data: String?): Policy {
    if (data == null) return Policy()
    return runCatching {
        with(JSONObject(data)) {
            val profiles = getJSONObject("apps")
            val periods = getJSONArray("periods")
            val rules = getJSONArray("rules")
            Policy(
                consent = getBoolean("consent"), enabled = getBoolean("enabled"),
                mode = Mode.valueOf(getString("mode")), theme = Palette.valueOf(getString("theme")),
                pauseUntil = getLong("until"), pauseMinutes = getInt("minutes").coerceIn(1,1440),
                strict = getBoolean("strict"), authenticate = getBoolean("auth"),
                waitSeconds = getInt("wait").coerceIn(5,300), scheduled = getBoolean("scheduled"),
                apps = profiles.keys().asSequence().associateWith { pkg ->
                    with(profiles.getJSONObject(pkg)) {
                        Profile(getBoolean("on"), if (has("mode")) Mode.valueOf(getString("mode")) else null,
                            getBoolean("high"), getBoolean("allow"))
                    }
                },
                periods = List(periods.length()) { i ->
                    with(periods.getJSONObject(i)) {
                        val d = getJSONArray("days")
                        Period(getString("name"), List(d.length()) { DayOfWeek.of(d.getInt(it)) }.toSet(),
                            getInt("start"), getInt("end"))
                    }
                },
                rules = List(rules.length()) { i ->
                    with(rules.getJSONObject(i)) {
                        Rule(getString("pkg"), getString("id"), getString("text"), getString("description"),
                            getBoolean("selected"), getBoolean("viewer"), Mode.valueOf(getString("action")),
                            getInt("threshold"))
                    }
                }.filter { it.valid() }
            )
        }
    }.getOrElse { Policy(enabled = false) }
}
