package com.singhsec.tempotrain.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.singhsec.tempotrain.billing.BillingManager
import com.singhsec.tempotrain.billing.BillingState
import com.singhsec.tempotrain.data.Catalog
import com.singhsec.tempotrain.data.Exercise
import com.singhsec.tempotrain.data.Exporter
import com.singhsec.tempotrain.data.IntervalPreset
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.data.RoutineExercise
import com.singhsec.tempotrain.data.Session
import com.singhsec.tempotrain.data.SetLog
import com.singhsec.tempotrain.data.Settings
import com.singhsec.tempotrain.data.SettingsStore
import com.singhsec.tempotrain.domain.Overload
import com.singhsec.tempotrain.domain.OverloadTarget
import com.singhsec.tempotrain.domain.Pr
import com.singhsec.tempotrain.domain.PrDetection
import com.singhsec.tempotrain.domain.SetPerformance
import com.singhsec.tempotrain.domain.Streaks
import com.singhsec.tempotrain.reminder.Reminders
import com.singhsec.tempotrain.sync.PhoneSync
import com.singhsec.tempotrain.widget.TempoWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class PlannedSet(
    val exerciseName: String,
    val setIndex: Int,
    var weightKg: Double,
    var reps: Int,
    var rpe: Double? = null,
    val warmup: Boolean = false,
    val supersetGroup: String = "",
    val restSec: Int = 90,
    var done: Boolean = false,
    var completedAt: Long = 0L
)

data class ActiveSession(
    val name: String,
    val routineId: Long?,
    val startedAt: Long,
    val sets: List<PlannedSet>
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = PhoneSync.db(app)
    private val dao = db.dao()
    private val settingsStore = SettingsStore(app)
    val billing = BillingManager(app)
    val billingState: StateFlow<BillingState> = billing.state

    val settings: StateFlow<Settings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val exercises: StateFlow<List<Exercise>> = dao.exercises()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val routines: StateFlow<List<Routine>> = dao.routines()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val routineExercises: StateFlow<List<RoutineExercise>> = dao.allRoutineExercises()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessions: StateFlow<List<Session>> = dao.sessions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val setLogs: StateFlow<List<SetLog>> = dao.setLogs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val presets: StateFlow<List<IntervalPreset>> = dao.presets()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _active = MutableStateFlow<ActiveSession?>(null)
    val active: StateFlow<ActiveSession?> = _active
    private val _lastPrs = MutableStateFlow<List<Pr>>(emptyList())
    val lastPrs: StateFlow<List<Pr>> = _lastPrs
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val isPro: StateFlow<Boolean> = combine(billingState, settings) { b, s -> b.isPro || s.proCached }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        _active.value = ActiveSessionStore.load(app)
        viewModelScope.launch { seedIfNeeded() }
        billing.start()
        viewModelScope.launch {
            combine(billingState, settings) { b, s -> b to s }.collect { (b, s) ->
                when {
                    b.isPro && !s.proCached -> settingsStore.update { it.copy(proCached = true) }
                    // Expiry/refund/account-hold: revoke the cache only after Play
                    // answered both queries OK (never on a network error).
                    b.entitlementChecked && !b.isPro && s.proCached ->
                        settingsStore.update { it.copy(proCached = false) }
                }
            }
        }
    }

    private fun setActive(session: ActiveSession?) {
        _active.value = session
        ActiveSessionStore.save(getApplication(), session)
    }

    /** UI edits PlannedSet fields in place; persist after each edit batch. */
    fun persistActive() { ActiveSessionStore.save(getApplication(), _active.value) }

    private suspend fun seedIfNeeded() {
        if (dao.exercisesOnce().isEmpty()) {
            dao.insertExercises(Catalog.exercises)
            dao.insertPresets(Catalog.presets)
            for (t in Catalog.starterRoutines) createRoutineFromTemplate(t)
        }
        syncDerived()
    }

    private suspend fun createRoutineFromTemplate(t: Catalog.RoutineTemplate): Long {
        val id = dao.insertRoutine(Routine(name = t.name, dayLabel = t.dayLabel, program = t.program,
            sort = dao.routineCount()))
        val byName = dao.exercisesOnce().associateBy { it.name }
        dao.insertRoutineExercises(t.items.mapIndexed { idx, item ->
            RoutineExercise(routineId = id, exerciseId = byName[item.exercise]?.id ?: 0,
                exerciseName = item.exercise, sets = item.sets, repBottom = item.repBottom,
                repTop = item.repTop, restSec = item.restSec, supersetGroup = item.superset, sort = idx)
        })
        return id
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        val before = settings.value
        viewModelScope.launch {
            settingsStore.update(transform)
            val after = transform(before)
            // Only touch the reminder schedule when it actually changed:
            // rescheduling on every settings edit would keep postponing it.
            if (after.reminders != before.reminders || after.reminderHour != before.reminderHour) {
                if (after.reminders) Reminders.schedule(getApplication(), after.reminderHour)
                else Reminders.cancel(getApplication())
                syncDerived() // unit/pro changes also affect the watch payload
            } else if (after.unit != before.unit) {
                syncDerived()
            }
        }
    }

    fun showMessage(m: String?) { _message.value = m }

    // ---- Free-tier limits (never lock history/export/logging) ----
    fun canCreateRoutine(): Boolean = isPro.value || routines.value.size < FREE_ROUTINES
    fun canCreateCustomExercise(): Boolean =
        isPro.value || exercises.value.count { it.custom } < FREE_CUSTOM_EXERCISES

    fun createRoutine(name: String, dayLabel: String, onDone: (Long) -> Unit = {}) {
        if (!canCreateRoutine()) {
            _message.value = "Free plan includes $FREE_ROUTINES routines. Pro unlocks unlimited."
            return
        }
        viewModelScope.launch {
            val id = dao.insertRoutine(Routine(name = name.ifBlank { "New routine" },
                dayLabel = dayLabel, sort = dao.routineCount()))
            onDone(id); syncDerived()
        }
    }
    fun deleteRoutine(id: Long) { viewModelScope.launch { dao.deleteRoutine(id); syncDerived() } }
    fun addExerciseToRoutine(routineId: Long, exercise: Exercise) {
        viewModelScope.launch {
            val existing = dao.routineExercisesOnce(routineId)
            dao.insertRoutineExercise(RoutineExercise(routineId = routineId, exerciseId = exercise.id,
                exerciseName = exercise.name, sets = 3, repBottom = 8, repTop = 12,
                restSec = settings.value.defaultRestSec, sort = existing.size))
            syncDerived()
        }
    }
    fun updateRoutineExercise(re: RoutineExercise) {
        viewModelScope.launch { dao.updateRoutineExercise(re); syncDerived() }
    }
    fun deleteRoutineExercise(id: Long) {
        viewModelScope.launch { dao.deleteRoutineExercise(id); syncDerived() }
    }
    fun addCustomExercise(name: String, muscle: String, equipment: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        if (!canCreateCustomExercise()) {
            _message.value = "Free plan includes $FREE_CUSTOM_EXERCISES custom exercises. Pro unlocks unlimited."
            return
        }
        if (exercises.value.any { it.name.equals(trimmed, ignoreCase = true) }) {
            _message.value = "\"$trimmed\" is already in the library."
            return
        }
        viewModelScope.launch {
            dao.insertExercise(Exercise(name = trimmed, muscle = muscle.ifBlank { "Other" },
                equipment = equipment.ifBlank { "Other" }, custom = true))
        }
    }
    fun deleteCustomExercise(id: Long) { viewModelScope.launch { dao.deleteCustomExercise(id) } }
    fun applyProgram(programName: String) {
        viewModelScope.launch {
            val program = Catalog.programs.firstOrNull { it.first == programName } ?: return@launch
            if (dao.routinesOnce().any { it.program == programName }) {
                _message.value = "$programName is already in your routines."
                return@launch
            }
            for (t in program.second) createRoutineFromTemplate(t)
            _message.value = "$programName added: ${program.second.size} routines."
            syncDerived()
        }
    }
    fun addPreset(p: IntervalPreset) { viewModelScope.launch { dao.insertPreset(p) } }
    fun deletePreset(id: Long) { viewModelScope.launch { dao.deletePreset(id) } }

    // ---- Session player ----
    fun startRoutine(routine: Routine) {
        if (_active.value != null) {
            _message.value = "Finish or discard your current workout first."
            return
        }
        viewModelScope.launch {
            val items = dao.routineExercisesOnce(routine.id)
            val lastByExercise = lastPerformanceByExercise()
            val sets = mutableListOf<PlannedSet>()
            for (re in items) {
                val last = lastByExercise[re.exerciseName]
                val suggestion = if (isPro.value && last != null)
                    Overload.suggest(last, re.repBottom, re.repTop) else null
                val weight = suggestion?.weightKg ?: re.targetWeightKg.takeIf { it > 0 }
                    ?: last?.maxOfOrNull { it.weightKg } ?: 20.0
                val reps = suggestion?.reps ?: re.repBottom
                repeat(re.sets) { i ->
                    sets.add(PlannedSet(re.exerciseName, i + 1, weight, reps,
                        rpe = re.targetRpe, supersetGroup = re.supersetGroup, restSec = re.restSec))
                }
            }
            setActive(ActiveSession(routine.name, routine.id, System.currentTimeMillis(), sets))
        }
    }
    fun startEmpty(name: String = "Workout") {
        if (_active.value != null) {
            _message.value = "Finish or discard your current workout first."
            return
        }
        setActive(ActiveSession(name, null, System.currentTimeMillis(), emptyList()))
    }
    fun addPlannedExercise(exercise: Exercise) {
        val a = _active.value ?: return
        val last = lastPerformanceByExercise()[exercise.name]
        val weight = last?.maxOfOrNull { it.weightKg } ?: 20.0
        val newSets = (1..3).map { PlannedSet(exercise.name, it, weight, 8, restSec = settings.value.defaultRestSec) }
        setActive(a.copy(sets = a.sets + newSets))
    }
    fun mutateActive(transform: (ActiveSession) -> ActiveSession) {
        _active.value?.let { setActive(transform(it)) }
    }
    fun discardSession() { setActive(null) }

    /** Returns true if the workout was saved (UI navigates away only then). */
    fun finishSession(): Boolean {
        val a = _active.value ?: return false
        val done = a.sets.filter { it.done && !it.warmup }
        if (done.isEmpty()) { _message.value = "No completed sets to save yet."; return false }
        setActive(null) // synchronously: a double-tap cannot save twice
        viewModelScope.launch {
            val prior = dao.setLogsOnce().filter { !it.warmup }
            val sessionId = dao.insertSession(Session(routineId = a.routineId, name = a.name,
                startedAt = a.startedAt, endedAt = System.currentTimeMillis(), source = "phone"))
            dao.insertSetLogs(a.sets.filter { it.done }.map {
                SetLog(sessionId = sessionId, exerciseName = it.exerciseName, setIndex = it.setIndex,
                    weightKg = it.weightKg, reps = it.reps, rpe = it.rpe, warmup = it.warmup,
                    supersetGroup = it.supersetGroup,
                    completedAt = if (it.completedAt > 0) it.completedAt else System.currentTimeMillis())
            })
            // PR detection vs prior history, per exercise
            val prs = mutableListOf<Pr>()
            for ((exercise, sets) in done.groupBy { it.exerciseName }) {
                val priorSets = prior.filter { it.exerciseName == exercise }
                    .map { SetPerformance(it.weightKg, it.reps, it.rpe) }
                prs += PrDetection.detect(exercise,
                    sets.map { SetPerformance(it.weightKg, it.reps, it.rpe) }, priorSets)
            }
            _lastPrs.value = prs
            _message.value = if (prs.isEmpty()) "Workout saved. Nice work."
                else "Workout saved — ${prs.size} new PR${if (prs.size == 1) "" else "s"}!"
            syncDerived()
        }
        return true
    }

    fun logIntervalSession(name: String, startedAt: Long, detail: String) {
        viewModelScope.launch {
            val id = dao.insertSession(Session(name = name, startedAt = startedAt,
                endedAt = System.currentTimeMillis(), notes = detail, source = "interval"))
            dao.insertSetLog(SetLog(sessionId = id, exerciseName = name, setIndex = 1,
                weightKg = 0.0, reps = 1, completedAt = System.currentTimeMillis()))
            syncDerived()
        }
    }

    fun deleteSession(id: Long) { viewModelScope.launch { dao.deleteSession(id); syncDerived() } }
    fun deleteAllHistory() {
        viewModelScope.launch { dao.deleteAllSetLogs(); dao.deleteAllSessions(); syncDerived() }
    }

    /** Last session's work sets per exercise (for autofill + overload). */
    fun lastPerformanceByExercise(
        logs: List<SetLog> = setLogs.value
    ): Map<String, List<SetPerformance>> {
        val work = logs.filter { !it.warmup && it.weightKg > 0 }
        return work.groupBy { it.exerciseName }.mapValues { (_, logs) ->
            val lastSession = logs.maxByOrNull { it.completedAt }?.sessionId
            logs.filter { it.sessionId == lastSession }
                .map { SetPerformance(it.weightKg, it.reps, it.rpe) }
        }
    }

    fun overloadFor(re: RoutineExercise): OverloadTarget? {
        val last = lastPerformanceByExercise()[re.exerciseName] ?: return null
        return Overload.suggest(last, re.repBottom, re.repTop)
    }

    // ---- Export / import (always free) ----
    suspend fun exportCsv(): String = Exporter.csv(dao.sessionsOnce(), dao.setLogsOnce())
    suspend fun exportJson(): String {
        val allRoutines = dao.routinesOnce()
        return Exporter.json(
            dao.exercisesOnce(), allRoutines,
            allRoutines.flatMap { dao.routineExercisesOnce(it.id) },
            dao.sessionsOnce(), dao.setLogsOnce(), dao.presetsOnce()
        )
    }
    fun importJson(text: String) {
        viewModelScope.launch {
            try {
                val imported = Exporter.parseJson(text)
                val (sessions, routines, skipped) = dao.importAll(
                    imported.exercises, imported.routines, imported.sessions, imported.presets)
                _message.value = "Import complete: $sessions sessions, $routines routines" +
                    if (skipped > 0) " ($skipped already present, skipped)." else "."
                syncDerived()
            } catch (e: Exception) {
                _message.value = "Import failed: ${e.message ?: "unrecognized file"}"
            }
        }
    }

    /** Next workout = routine after the most recent routine session; streak from training days. */
    suspend fun syncDerived() {
        val allSessions = dao.sessionsOnce().filter { it.endedAt != null }
        val zone = ZoneId.systemDefault()
        val days = allSessions.map {
            java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toEpochDay()
        }.toSet()
        val streak = Streaks.currentStreak(days, LocalDate.now(zone).toEpochDay())
        val allRoutines = dao.routinesOnce()
        val lastRoutineId = allSessions.firstOrNull { it.routineId != null }?.routineId
        val next = if (allRoutines.isEmpty()) "Workout" else {
            val idx = allRoutines.indexOfFirst { it.id == lastRoutineId }
            allRoutines[(idx + 1).mod(allRoutines.size)].name
        }
        settingsStore.update { it.copy(nextWorkoutName = next, streak = streak) }
        TempoWidget.pushState(getApplication(), next, streak)
        val rawItems = allRoutines.flatMap { dao.routineExercisesOnce(it.id) }
        // Watch shows the overload target weight when Pro (computed here, on-device,
        // from fresh DAO logs rather than a possibly-stale StateFlow).
        val lastByExercise = lastPerformanceByExercise(dao.setLogsOnce())
        val items = if (isPro.value) rawItems.map { re ->
            lastByExercise[re.exerciseName]
                ?.let { Overload.suggest(it, re.repBottom, re.repTop) }
                ?.let { re.copy(targetWeightKg = it.weightKg) } ?: re
        } else rawItems
        PhoneSync.pushRoutines(getApplication(), allRoutines, items, next, streak,
            isPro.value, settings.value.unit)
    }

    companion object {
        const val FREE_ROUTINES = 3
        const val FREE_CUSTOM_EXERCISES = 3
    }
}
