package dev.nothingscroll.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime

enum class Mode(val title: String) { EXIT("Auto exit"), HIDE("Hide"), SHIELD("Shield"), ONE("One clip") }
enum class Palette { Dark, Light, System }

data class Profile(
    val enabled: Boolean = false,
    val mode: Mode? = null,
    val highConfidence: Boolean = false,
    val allowlisted: Boolean = false
)

data class Period(val name: String, val days: Set<DayOfWeek>, val start: Int, val end: Int) {
    init { require(days.isNotEmpty() && start in 0..1439 && end in 0..1439 && start != end) }
    fun includes(now: ZonedDateTime): Boolean {
        val minute = now.hour * 60 + now.minute
        return if (start < end) now.dayOfWeek in days && minute in start until end
        else (now.dayOfWeek in days && minute >= start) ||
            (now.minusDays(1).dayOfWeek in days && minute < end)
    }
}

data class Policy(
    val consent: Boolean = false,
    val enabled: Boolean = true,
    val mode: Mode = Mode.EXIT,
    val apps: Map<String, Profile> = emptyMap(),
    val theme: Palette = Palette.Dark,
    val pauseUntil: Long = 0L,
    val pauseMinutes: Int = 5,
    val strict: Boolean = false,
    val waitSeconds: Int = 30,
    val authenticate: Boolean = false,
    val scheduled: Boolean = false,
    val periods: List<Period> = emptyList(),
    val rules: List<Rule> = emptyList()
) {
    fun active(now: ZonedDateTime) = consent && enabled && now.toInstant().toEpochMilli() >= pauseUntil &&
        (!scheduled || periods.any { it.includes(now) })
    fun targets() = apps.filter { (pkg, profile) ->
        profile.enabled && !profile.allowlisted && eligible(pkg) &&
            (pkg in registry || rules.any { it.pkg == pkg && it.valid() })
    }.keys
    fun paused(now: Long) = copy(pauseUntil = now + pauseMinutes.coerceIn(1, 1440) * 60000L)
    fun withApp(pkg: String, change: (Profile) -> Profile) =
        copy(apps = apps + (pkg to change(apps[pkg] ?: Profile())))
}

fun eligible(pkg: String): Boolean = pkg.length <= 200 && packagePattern.matches(pkg) &&
    (pkg == "com.android.chrome" || !pkg.startsWith("com.android.")) && !pkg.startsWith("android.") &&
    pkg !in setOf("dev.nothingscroll", "com.google.android.permissioncontroller",
        "com.google.android.packageinstaller", "com.google.android.gms", "com.google.android.settings.intelligence")

private val packagePattern = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")

data class Count(val day: LocalDate, val pkg: String, val value: Long)

class Report(rows: List<Count>, today: LocalDate) {
    val daily = rows.groupBy { it.day }.mapValues { (_, list) -> list.sumOf { it.value } }
    val byApp = rows.groupBy { it.pkg }.mapValues { (_, list) -> list.sumOf { it.value } }
        .toList().sortedByDescending { it.second }
    val total = rows.sumOf { it.value }
    val todayCount = daily[today] ?: 0L
    val lastSeven = (6L downTo 0L).map { today.minusDays(it) }.map { it to (daily[it] ?: 0L) }
    val month = daily.filterKeys { it.year == today.year && it.month == today.month }.values.sum()
    val streak = generateSequence(today) { it.minusDays(1) }.takeWhile { (daily[it] ?: 0L) > 0 }.count()
    val estimatedMinutes = total * 2
}

fun Policy.requiresApproval(next: Policy) = strict && (
    !next.strict || enabled && !next.enabled || next.pauseUntil > pauseUntil ||
        waitSeconds > next.waitSeconds || authenticate && !next.authenticate ||
        scheduled != next.scheduled || periods != next.periods || mode != next.mode ||
        apps != next.apps || rules != next.rules)
