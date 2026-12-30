package com.kiragu.wristop.data

import android.content.Context
import android.content.SharedPreferences
import com.kiragu.wristop.engine.GatekeeperEngine
import com.kiragu.wristop.model.AlertTier
import com.kiragu.wristop.model.AuditEntry
import com.kiragu.wristop.model.EvaluationResult
import com.kiragu.wristop.model.EventSource
import com.kiragu.wristop.model.GatekeeperConfig
import com.kiragu.wristop.model.GatekeeperState
import com.kiragu.wristop.model.GroupFilterRule
import com.kiragu.wristop.model.GroupPlatform
import com.kiragu.wristop.model.IncomingEvent
import com.kiragu.wristop.model.RoutineNudge
import com.kiragu.wristop.model.UiSnapshot
import com.kiragu.wristop.model.VipRule
import com.kiragu.wristop.model.WristMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/**
 * Thread-safe local persistence & reactive state holder for WristOp.
 * Shared by NotificationListenerService, RoutineAlarmReceiver, and Compose UI.
 */
class WristOpStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var config: GatekeeperConfig = loadConfig()
    private var state: GatekeeperState = loadState()

    private val _snapshot = MutableStateFlow(UiSnapshot(config, state))
    val snapshot: StateFlow<UiSnapshot> = _snapshot.asStateFlow()

    @Synchronized
    fun getConfig(): GatekeeperConfig = config

    @Synchronized
    fun evaluateAndRecord(event: IncomingEvent, nowMs: Long = System.currentTimeMillis()): EvaluationResult {
        val todayKey = LocalDate.now().toString()
        val result = GatekeeperEngine.evaluate(
            event = event,
            config = config,
            state = state,
            nowMs = nowMs,
            todayKey = todayKey
        )
        state = result.newState
        persistState(state)
        emit()
        return result
    }

    @Synchronized
    fun recordSilentNonWatchNoise() {
        val todayKey = LocalDate.now().toString()
        state = if (state.dayKey != todayKey) {
            state.copy(dayKey = todayKey, intentionalUsedToday = 0, blockedToday = 1)
        } else {
            state.copy(blockedToday = state.blockedToday + 1)
        }
        persistState(state)
        emit()
    }

    @Synchronized
    fun setMode(mode: WristMode) {
        config = config.copy(mode = mode)
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun setDailyBudget(budget: Int) {
        config = config.copy(dailyBudget = budget.coerceIn(1, 20))
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun setDedupeMinutes(minutes: Int) {
        config = config.copy(dedupeWindowMinutes = minutes.coerceIn(0, 30))
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun setAutoDismissNtfy(enabled: Boolean) {
        config = config.copy(autoDismissNtfy = enabled)
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun addVip(name: String) {
        val trimmed = name.trim()
        if (trimmed.length < 3) return
        if (config.vips.any { it.name.equals(trimmed, ignoreCase = true) }) return
        val next = config.vips + VipRule(id = UUID.randomUUID().toString(), name = trimmed, enabled = true)
        config = config.copy(vips = next)
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun toggleVip(id: String) {
        val next = config.vips.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        config = config.copy(vips = next)
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun removeVip(id: String) {
        config = config.copy(vips = config.vips.filterNot { it.id == id })
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun saveGroupFilter(
        existingId: String?,
        platform: GroupPlatform,
        groupName: String,
        keywordsCsv: String,
        excludesCsv: String,
        tier: AlertTier
    ) {
        val cleanName = groupName.trim()
        if (cleanName.length < 3) return
        val keywords = parseCsvTerms(keywordsCsv)
        val excludes = parseCsvTerms(excludesCsv)
        val next = if (existingId != null) {
            config.groupFilters.map {
                if (it.id == existingId) {
                    it.copy(
                        platform = platform,
                        groupName = cleanName,
                        keywords = keywords,
                        excludeTerms = excludes,
                        tier = tier
                    )
                } else {
                    it
                }
            }
        } else {
            config.groupFilters + GroupFilterRule(
                id = UUID.randomUUID().toString(),
                platform = platform,
                groupName = cleanName,
                keywords = keywords,
                excludeTerms = excludes,
                tier = tier,
                enabled = true
            )
        }
        config = config.copy(groupFilters = next)
        persistConfig(config)
        emit()
    }

    private fun parseCsvTerms(csv: String): List<String> = csv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

    @Synchronized
    fun toggleGroupFilter(id: String) {
        val next = config.groupFilters.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        config = config.copy(groupFilters = next)
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun removeGroupFilter(id: String) {
        config = config.copy(groupFilters = config.groupFilters.filterNot { it.id == id })
        persistConfig(config)
        emit()
    }

    @Synchronized
    fun addNudge(hour: Int, minute: Int, title: String, action: String): RoutineNudge? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val nudge = RoutineNudge(
            id = UUID.randomUUID().toString(),
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            title = cleanTitle,
            action = action.trim().ifEmpty { "5-min focused check" },
            enabled = true
        )
        config = config.copy(nudges = config.nudges + nudge)
        persistConfig(config)
        emit()
        return nudge
    }

    @Synchronized
    fun toggleNudge(id: String): List<RoutineNudge> {
        val next = config.nudges.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        config = config.copy(nudges = next)
        persistConfig(config)
        emit()
        return next
    }

    @Synchronized
    fun removeNudge(id: String): List<RoutineNudge> {
        val next = config.nudges.filterNot { it.id == id }
        config = config.copy(nudges = next)
        persistConfig(config)
        emit()
        return next
    }

    @Synchronized
    fun clearAuditLog() {
        state = state.copy(auditLog = emptyList())
        persistState(state)
        emit()
    }

    private fun emit() {
        _snapshot.value = UiSnapshot(config, state)
    }

    private fun loadConfig(): GatekeeperConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return GatekeeperConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val mode = runCatching { WristMode.valueOf(obj.optString("mode", "NORMAL")) }
                .getOrDefault(WristMode.NORMAL)
            val vips = buildList {
                val arr = obj.optJSONArray("vips") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val v = arr.getJSONObject(i)
                    add(VipRule(v.getString("id"), v.getString("name"), v.optBoolean("enabled", true)))
                }
            }
            val nudges = if (obj.has("nudges")) {
                buildList {
                    val arr = obj.getJSONArray("nudges")
                    for (i in 0 until arr.length()) {
                        val n = arr.getJSONObject(i)
                        add(
                            RoutineNudge(
                                id = n.getString("id"),
                                hour = n.getInt("hour"),
                                minute = n.getInt("minute"),
                                title = n.getString("title"),
                                action = n.getString("action"),
                                enabled = n.optBoolean("enabled", true)
                            )
                        )
                    }
                }
            } else {
                GatekeeperConfig.defaultNudges()
            }

            // Seamlessly migrate legacy telegramGroups into unified groupFilters
            val groupFilters = buildList {
                val arr = obj.optJSONArray("groupFilters") ?: obj.optJSONArray("telegramGroups") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val g = arr.getJSONObject(i)
                    val kwArr = g.optJSONArray("keywords") ?: JSONArray()
                    val kws = buildList {
                        for (k in 0 until kwArr.length()) {
                            add(kwArr.getString(k))
                        }
                    }
                    val exArr = g.optJSONArray("excludeTerms") ?: JSONArray()
                    val exs = buildList {
                        for (k in 0 until exArr.length()) {
                            add(exArr.getString(k))
                        }
                    }
                    val platform = runCatching {
                        GroupPlatform.valueOf(g.optString("platform", "TELEGRAM"))
                    }.getOrDefault(GroupPlatform.TELEGRAM)
                    val tier = runCatching { AlertTier.valueOf(g.optString("tier", "INTENTIONAL")) }
                        .getOrDefault(AlertTier.INTENTIONAL)
                    add(
                        GroupFilterRule(
                            id = g.getString("id"),
                            platform = platform,
                            groupName = g.getString("groupName"),
                            keywords = kws,
                            excludeTerms = exs,
                            tier = tier,
                            enabled = g.optBoolean("enabled", true)
                        )
                    )
                }
            }

            GatekeeperConfig(
                mode = mode,
                dailyBudget = obj.optInt("dailyBudget", 6),
                dedupeWindowMinutes = obj.optInt("dedupeWindowMinutes", 5),
                autoDismissNtfy = obj.optBoolean("autoDismissNtfy", true),
                vips = vips,
                groupFilters = groupFilters,
                nudges = nudges
            )
        }.getOrDefault(GatekeeperConfig())
    }

    private fun persistConfig(cfg: GatekeeperConfig) {
        val obj = JSONObject().apply {
            put("mode", cfg.mode.name)
            put("dailyBudget", cfg.dailyBudget)
            put("dedupeWindowMinutes", cfg.dedupeWindowMinutes)
            put("autoDismissNtfy", cfg.autoDismissNtfy)
            put("vips", JSONArray().apply {
                cfg.vips.forEach { vip ->
                    put(JSONObject().apply {
                        put("id", vip.id)
                        put("name", vip.name)
                        put("enabled", vip.enabled)
                    })
                }
            })
            put("groupFilters", JSONArray().apply {
                cfg.groupFilters.forEach { g ->
                    put(JSONObject().apply {
                        put("id", g.id)
                        put("platform", g.platform.name)
                        put("groupName", g.groupName)
                        put("keywords", JSONArray().apply { g.keywords.forEach { put(it) } })
                        put("excludeTerms", JSONArray().apply { g.excludeTerms.forEach { put(it) } })
                        put("tier", g.tier.name)
                        put("enabled", g.enabled)
                    })
                }
            })
            put("nudges", JSONArray().apply {
                cfg.nudges.forEach { n ->
                    put(JSONObject().apply {
                        put("id", n.id)
                        put("hour", n.hour)
                        put("minute", n.minute)
                        put("title", n.title)
                        put("action", n.action)
                        put("enabled", n.enabled)
                    })
                }
            })
        }
        prefs.edit().putString(KEY_CONFIG, obj.toString()).apply()
    }

    private fun loadState(): GatekeeperState {
        val raw = prefs.getString(KEY_STATE, null)
            ?: return GatekeeperState(dayKey = LocalDate.now().toString())
        return runCatching {
            val obj = JSONObject(raw)
            val dedupeObj = obj.optJSONObject("dedupeMap") ?: JSONObject()
            val dedupeMap = buildMap {
                val keys = dedupeObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, dedupeObj.getLong(k))
                }
            }
            val auditArr = obj.optJSONArray("auditLog") ?: JSONArray()
            val auditLog = buildList {
                for (i in 0 until auditArr.length()) {
                    val a = auditArr.getJSONObject(i)
                    add(
                        AuditEntry(
                            timestampMs = a.getLong("ts"),
                            source = runCatching { EventSource.valueOf(a.getString("source")) }
                                .getOrDefault(EventSource.NTFY),
                            tier = runCatching { AlertTier.valueOf(a.getString("tier")) }
                                .getOrDefault(AlertTier.INTENTIONAL),
                            title = a.getString("title"),
                            allowed = a.getBoolean("allowed"),
                            reason = a.getString("reason")
                        )
                    )
                }
            }
            val savedDay = obj.optString("dayKey", LocalDate.now().toString())
            val today = LocalDate.now().toString()
            if (savedDay != today) {
                GatekeeperState(dayKey = today, dedupeMap = dedupeMap, auditLog = auditLog)
            } else {
                GatekeeperState(
                    dayKey = savedDay,
                    intentionalUsedToday = obj.optInt("intentionalUsedToday", 0),
                    blockedToday = obj.optInt("blockedToday", 0),
                    dedupeMap = dedupeMap,
                    auditLog = auditLog
                )
            }
        }.getOrDefault(GatekeeperState(dayKey = LocalDate.now().toString()))
    }

    private fun persistState(st: GatekeeperState) {
        val obj = JSONObject().apply {
            put("dayKey", st.dayKey)
            put("intentionalUsedToday", st.intentionalUsedToday)
            put("blockedToday", st.blockedToday)
            put("dedupeMap", JSONObject().apply {
                st.dedupeMap.forEach { (k, v) -> put(k, v) }
            })
            put("auditLog", JSONArray().apply {
                st.auditLog.forEach { a ->
                    put(JSONObject().apply {
                        put("ts", a.timestampMs)
                        put("source", a.source.name)
                        put("tier", a.tier.name)
                        put("title", a.title)
                        put("allowed", a.allowed)
                        put("reason", a.reason)
                    })
                }
            })
        }
        prefs.edit().putString(KEY_STATE, obj.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "wristop_store_v1"
        private const val KEY_CONFIG = "config_json"
        private const val KEY_STATE = "state_json"
    }
}
