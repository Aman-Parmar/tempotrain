package com.singhsec.tempotrain.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** CSV/JSON export + JSON import. Always free; your data is never held hostage. */
object Exporter {
    fun csv(sessions: List<Session>, sets: List<SetLog>): String {
        val byId = sessions.associateBy { it.id }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder("date,session,source,exercise,set,weight_kg,reps,rpe,warmup,superset\n")
        for (s in sets.sortedBy { it.completedAt }) {
            val session = byId[s.sessionId]
            sb.append(fmt.format(Date(s.completedAt))).append(',')
                .append(csvField(session?.name ?: "")).append(',')
                .append(csvField(session?.source ?: "")).append(',')
                .append(csvField(s.exerciseName)).append(',')
                .append(s.setIndex).append(',')
                .append(finite(s.weightKg)).append(',')
                .append(s.reps).append(',')
                .append(s.rpe?.takeIf { it.isFinite() }?.toString() ?: "").append(',')
                .append(if (s.warmup) "1" else "0").append(',')
                .append(csvField(s.supersetGroup)).append('\n')
        }
        return sb.toString()
    }

    internal fun finite(v: Double): Double = if (v.isFinite()) v else 0.0

    private fun csvField(raw: String): String {
        // Spreadsheet formula-injection guard for user-named exercises/sessions.
        val v = if (raw.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$raw" else raw
        return if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
            "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    fun json(
        exercises: List<Exercise>, routines: List<Routine>,
        routineExercises: List<RoutineExercise>, sessions: List<Session>, sets: List<SetLog>,
        presets: List<IntervalPreset> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.append("{\"app\":\"tempotrain\",\"version\":1,\"exportedAt\":").append(System.currentTimeMillis())
        sb.append(",\"exercises\":[")
        sb.append(exercises.joinToString(",") {
            "{\"name\":${q(it.name)},\"muscle\":${q(it.muscle)},\"equipment\":${q(it.equipment)},\"custom\":${it.custom},\"notes\":${q(it.notes)}}"
        })
        sb.append("],\"routines\":[")
        sb.append(routines.joinToString(",") { r ->
            val items = routineExercises.filter { it.routineId == r.id }.joinToString(",") { re ->
                "{\"exercise\":${q(re.exerciseName)},\"sets\":${re.sets},\"repBottom\":${re.repBottom},\"repTop\":${re.repTop}," +
                    "\"targetWeightKg\":${finite(re.targetWeightKg)},\"targetRpe\":${finite(re.targetRpe)},\"restSec\":${re.restSec},\"superset\":${q(re.supersetGroup)}}"
            }
            "{\"name\":${q(r.name)},\"dayLabel\":${q(r.dayLabel)},\"program\":${q(r.program)},\"items\":[$items]}"
        })
        sb.append("],\"sessions\":[")
        sb.append(sessions.joinToString(",") { s ->
            val items = sets.filter { it.sessionId == s.id }.joinToString(",") { l ->
                "{\"exercise\":${q(l.exerciseName)},\"set\":${l.setIndex},\"weightKg\":${finite(l.weightKg)},\"reps\":${l.reps}," +
                    "\"rpe\":${l.rpe?.takeIf { it.isFinite() }?.toString() ?: "null"},\"warmup\":${l.warmup},\"superset\":${q(l.supersetGroup)},\"completedAt\":${l.completedAt}}"
            }
            "{\"name\":${q(s.name)},\"startedAt\":${s.startedAt},\"endedAt\":${s.endedAt ?: s.startedAt}," +
                "\"source\":${q(s.source)},\"notes\":${q(s.notes)},\"sets\":[$items]}"
        })
        sb.append("],\"presets\":[")
        sb.append(presets.filter { it.custom }.joinToString(",") { p ->
            "{\"name\":${q(p.name)},\"mode\":${q(p.mode)},\"workSec\":${p.workSec},\"restSec\":${p.restSec}," +
                "\"rounds\":${p.rounds},\"sets\":${p.sets},\"setRestSec\":${p.setRestSec}}"
        })
        sb.append("]}")
        return sb.toString()
    }

        internal fun q(v: String): String {
        val sb = StringBuilder("\"")
        for (c in v) when {
            c == '"' -> sb.append("\\\"")
            c == '\\' -> sb.append("\\\\")
            c == '\n' -> sb.append("\\n")
            c == '\r' -> sb.append("\\r")
            c == '\t' -> sb.append("\\t")
            c < ' ' -> sb.append("\\u%04x".format(c.code))
            else -> sb.append(c)
        }
        return sb.append("\"").toString()
    }

    data class Imported(
        val exercises: List<Exercise>,
        val routines: List<Pair<Routine, List<RoutineExercise>>>,
        val sessions: List<Pair<Session, List<SetLog>>>,
        val presets: List<IntervalPreset> = emptyList()
    )

    /** Minimal tolerant parser for our own export format (also accepts hand-edited files). */
    fun parseJson(text: String): Imported {
        val root = MiniJson.parse(text) as? Map<*, *> ?: throw IllegalArgumentException("Not a TempoTrain export")
        if (root["app"] != "tempotrain") throw IllegalArgumentException("Not a TempoTrain export (missing app=tempotrain)")
        fun list(key: String): List<Map<*, *>> =
            ((root[key] as? List<*>) ?: emptyList<Any>()).filterIsInstance<Map<*, *>>()
        fun Map<*, *>.s(k: String) = this[k]?.toString() ?: ""
        fun Map<*, *>.d(k: String) = (this[k] as? Number)?.toDouble() ?: 0.0
        fun Map<*, *>.i(k: String) = (this[k] as? Number)?.toInt() ?: 0
        fun Map<*, *>.l(k: String) = (this[k] as? Number)?.toLong() ?: 0L
        fun Map<*, *>.b(k: String) = this[k] == true

        val exercises = list("exercises").map {
            Exercise(name = it.s("name"), muscle = it.s("muscle"), equipment = it.s("equipment"),
                custom = it.b("custom"), notes = it.s("notes"))
        }.filter { it.name.isNotBlank() }
        val routines = list("routines").map { r ->
            val items = ((r["items"] as? List<*>) ?: emptyList<Any>()).filterIsInstance<Map<*, *>>().mapIndexed { idx, re ->
                RoutineExercise(routineId = 0, exerciseId = 0, exerciseName = re.s("exercise").take(120),
                    sets = re.i("sets").coerceIn(1, 20),
                    repBottom = re.i("repBottom").coerceIn(1, 200),
                    repTop = maxOf(re.i("repBottom").coerceIn(1, 200), re.i("repTop").coerceIn(1, 200)),
                    targetWeightKg = re.d("targetWeightKg").takeIf { it.isFinite() }?.coerceIn(0.0, 2000.0) ?: 0.0,
                    targetRpe = re.d("targetRpe").takeIf { it in 1.0..10.0 } ?: 8.0,
                    restSec = if (re.i("restSec") == 0) 90 else re.i("restSec").coerceIn(0, 3600),
                    supersetGroup = re.s("superset"), sort = idx)
            }
            Routine(name = r.s("name"), dayLabel = r.s("dayLabel"), program = r.s("program")) to items
        }.filter { it.first.name.isNotBlank() }
        val sessions = list("sessions").map { s ->
            val items = ((s["sets"] as? List<*>) ?: emptyList<Any>()).filterIsInstance<Map<*, *>>().map { l ->
                SetLog(sessionId = 0, exerciseName = l.s("exercise").take(120),
                    setIndex = l.i("set").coerceIn(1, 100),
                    weightKg = l.d("weightKg").takeIf { it.isFinite() }?.coerceIn(0.0, 2000.0) ?: 0.0,
                    reps = l.i("reps").coerceIn(0, 1000),
                    rpe = (l["rpe"] as? Number)?.toDouble()?.takeIf { it in 1.0..10.0 },
                    warmup = l.b("warmup"),
                    supersetGroup = l.s("superset"),
                    completedAt = if (l.l("completedAt") == 0L) s.l("startedAt") else l.l("completedAt"))
            }
            Session(name = s.s("name").take(120), startedAt = s.l("startedAt"),
                endedAt = if (s.l("endedAt") == 0L) s.l("startedAt") else s.l("endedAt"),
                notes = s.s("notes"), source = s.s("source").ifBlank { "import" }) to items
        }.filter { it.first.name.isNotBlank() && it.first.startedAt > 0 }
            .map { (s, sets) -> s to sets.filter { it.exerciseName.isNotBlank() } }
        val presets = list("presets").map { p ->
            IntervalPreset(name = p.s("name").take(80), mode = p.s("mode").ifBlank { "CUSTOM" },
                workSec = p.i("workSec").coerceIn(1, 7200), restSec = p.i("restSec").coerceIn(0, 3600),
                rounds = p.i("rounds").coerceIn(1, 200), sets = p.i("sets").coerceIn(1, 20),
                setRestSec = p.i("setRestSec").coerceIn(0, 3600), custom = true)
        }.filter { it.name.isNotBlank() }
        return Imported(exercises, routines, sessions, presets)
    }
}

/** Tiny JSON parser (objects/arrays/strings/numbers/booleans/null) — no dependency needed. */
object MiniJson {
    fun parse(text: String): Any? {
        require(text.isNotBlank()) { "empty file" }
        require(text.length <= 20_000_000) { "file too large" }
        val p = Parser(text)
        val v = p.value()
        p.ws()
        require(p.i >= text.length) { "trailing data after JSON" }
        return v
    }
    private class Parser(private val s: String) {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        private var depth = 0
        fun value(): Any? {
            ws(); if (i >= s.length) return null
            require(++depth <= 64) { "JSON nested too deeply" }
            try {
                return when (s[i]) {
                '{' -> obj(); '[' -> arr(); '"' -> str()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> num()
                }
            } finally { depth-- }
        }
        private fun expect(lit: String) { require(s.startsWith(lit, i)) { "bad literal at $i" }; i += lit.length }
        private fun obj(): Map<String, Any?> {
            i++; val m = mutableMapOf<String, Any?>(); ws()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                ws(); val k = str(); ws(); require(i < s.length && s[i] == ':'); i++
                m[k] = value(); ws()
                if (i < s.length && s[i] == ',') { i++; continue }
                if (i < s.length && s[i] == '}') { i++; break }
                throw IllegalArgumentException("bad object at $i")
            }
            return m
        }
        private fun arr(): List<Any?> {
            i++; val l = mutableListOf<Any?>(); ws()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                l.add(value()); ws()
                if (i < s.length && s[i] == ',') { i++; continue }
                if (i < s.length && s[i] == ']') { i++; break }
                throw IllegalArgumentException("bad array at $i")
            }
            return l
        }
        private fun str(): String {
            require(i < s.length && s[i] == '"'); i++
            val sb = StringBuilder()
            while (i < s.length && s[i] != '"') {
                if (s[i] == '\\' && i + 1 < s.length) {
                    i++
                    when (s[i]) {
                        'n' -> sb.append('\n'); 'r' -> sb.append('\r'); 't' -> sb.append('\t')
                        'u' -> { sb.append(s.substring(i + 1, minOf(i + 5, s.length)).toIntOrNull(16)?.toChar() ?: '?'); i += 4 }
                        else -> sb.append(s[i])
                    }
                    i++
                } else { sb.append(s[i]); i++ }
            }
            require(i < s.length) { "unterminated string" }
            i++; return sb.toString()
        }
        private fun num(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "-+.eE")) i++
            return s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException("bad number at $start")
        }
    }
}
