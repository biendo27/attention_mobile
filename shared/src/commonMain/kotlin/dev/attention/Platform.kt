package dev.attention

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Local calendar day counted from 1970-01-01. Minute in 0..1439. */
data class Moment(val nowMs: Long, val day: Int, val minute: Int, val midnightMs: Long,
                  val nextMidnightMs: Long = midnightMs + 86_400_000L)
enum class Access { PROTECTION, USAGE, NOTIFICATIONS }
enum class Grant { UNKNOWN, DENIED, GRANTED, MONITORING_FAILED, UNAVAILABLE }
enum class Group { PROMPT, BLOCK, ALLOW, BUDGET }
enum class Viewer { YOUTUBE, FACEBOOK, INSTAGRAM }
data class AppChoice(val id: String, val label: String)
enum class Decision { ALLOW, BLOCK, PROMPT }
@Serializable enum class Appearance { SYSTEM, LIGHT, DARK }

@Serializable enum class Phase { IDLE, FOCUS, BREAK }
@Serializable data class Timer(
    val phase: Phase = Phase.IDLE,
    val endMs: Long = 0,
    val pausedMs: Long = 0, // remaining duration, zero when running
    val durationMs: Long = 0,
    val creditedUntilMs: Long = 0,
    val creditedDay: Int = -1,
    val nextMidnightMs: Long = 0,
)
@Serializable data class Schedule(val start: Int, val end: Int) // daily, end exclusive
@Serializable data class AttentionState(
    val language: String = "vi",
    val appearance: Appearance = Appearance.SYSTEM,
    val goal: String = "",
    val goalDone: Boolean = false,
    val goalDay: Int = -1,
    val hideGoal: Boolean = true,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val timer: Timer = Timer(),
    val focusMs: Map<Int, Long> = emptyMap(),
    val protection: Boolean = false,
    val nativeFilter: Boolean = false,
    val apps: Map<Group, Set<String>> = emptyMap(),
    val schedules: List<Schedule> = emptyList(),
    val passes: Map<String, Long> = emptyMap(), // app id -> exclusive expiry in ms
    val usage: Boolean = false,
    val budgetMinutes: Int = 60,
    val warnedDay: Int = -1,
    val alertedDay: Int = -1,
)

private val format = Json { ignoreUnknownKeys = true; encodeDefaults = true }
fun AttentionState.encode(): String = format.encodeToString(AttentionState.serializer(), this)
fun decodeState(raw: String?): AttentionState =
    raw?.let { runCatching { format.decodeFromString(AttentionState.serializer(), it) }.getOrNull() }
        ?: AttentionState()

/** Host serializes updates against widget and service writes and refreshes native effects after changes.
 * Shared UI entry point is @Composable fun AttentionApp(platform: AttentionPlatform). */
interface AttentionPlatform {
    val isIos: Boolean
    fun moment(): Moment
    fun read(): AttentionState
    fun update(change: (AttentionState) -> AttentionState): AttentionState
    fun status(access: Access): Grant
    fun request(access: Access)
    fun applications(): List<AppChoice> = emptyList()
    fun applicationIcon(id: String): ImageBitmap? = null
    fun requestPass() {} // choose an opaque iOS app for emergency access
    fun pick(group: Group) {} // opaque iOS selection
    fun selectedCount(group: Group): Int = read().apps[group].orEmpty().size
    /** Selected apps' aggregate minutes by local day. Omit unavailable days. */
    suspend fun usageMinutes(): Map<Int, Int> = emptyMap()
    fun showReport(week: Boolean) {}
    fun open(viewer: Viewer)
    fun applyBarStyle(dark: Boolean) {}
    fun deleteHistory() {} // clear any additional host-local history
}
