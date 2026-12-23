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
        viewModelScope.launch { seedIfNeeded() }
        billing.start()
        viewModelScope.launch {
            billingState.collect { b ->
                if (b.isPro && !settings.value.proCached) updateSettings { it.copy(proCached = true) }
            }
        }
    }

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
        viewModelScope.launch {
            settingsStore.update(transform, settings.value)
            val s = transform(settings.value)
            if (s.reminders) Reminders.schedule(getApplication(), s.reminderHour)
            else Reminders.cancel(getApplication())
        }
    }

    fun showMessage(m: String?) { _message.value = m }

    // ---- Free-tier limits (never lock history/export/logging) ----
    fun canCreateRoutine(): Boolean = isPro.value || routines.value.size < FREE_ROUTINES
    fun canCreateCustomExercise(): Boolean =
        isPro.value || exercises.value.count { it.custom } < FREE_CUSTOM_EXERCISES

    fun createRoutine(name: String, dayLabel: String, onDone: (Long) -> Unit = {}) {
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
        viewModelScope.launch {
            dao.insertExercise(Exercise(name = name.trim(), muscle = muscle, equipment = equipment, custom = true))
        }
    }
    fun deleteCustomExercise(id: Long) { viewModelScope.launch { dao.deleteCustomExercise(id) } }
    fun applyProgram(programName: String) {
        viewModelScope.launch {
            val program = Catalog.programs.firstOrNull { it.first == programName } ?: return@launch
            for (t in program.second) createRoutineFromTemplate(t)
            _message.value = "$programName added: ${program.second.size} routines."
            syncDerived()
        }
    }
    fun addPreset(p: IntervalPreset) { viewModelScope.launch { dao.insertPreset(p) } }
    fun deletePreset(id: Long) { viewModelScope.launch { dao.deletePreset(id) } }

    // ---- Session player ----
    fun startRoutine(routine: Routine) {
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
            _active.value = ActiveSession(routine.name, routine.id, System.currentTimeMillis(), sets)
        }
    }
    fun startEmpty(name: String = "Workout") {
        _active.value = ActiveSession(name, null, System.currentTimeMillis(), emptyList())
    }
    fun addPlannedExercise(exercise: Exercise) {
        val a = _active.value ?: return
        val last = lastPerformanceByExercise()[exercise.name]
        val weight = last?.maxOfOrNull { it.weightKg } ?: 20.0
        val newSets = (1..3).map { PlannedSet(exercise.name, it, weight, 8, restSec = settings.value.defaultRestSec) }
        _active.value = a.copy(sets = a.sets + newSets)
    }
    fun mutateActive(transform: (ActiveSession) -> ActiveSession) {
        _active.value = _active.value?.let(transform)
    }
    fun discardSession() { _active.value = null }

    fun finishSession() {
        val a = _active.value ?: return
        viewModelScope.launch {
            val done = a.sets.filter { it.done && !it.warmup }
            if (done.isEmpty()) { _message.value = "No completed sets to save."; return@launch }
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
            _active.value = null
            _message.value = if (prs.isEmpty()) "Workout saved. Nice work."
                else "Workout saved — ${prs.size} new PR${if (prs.size == 1) "" else "s"}!"
            syncDerived()
        }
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
    fun lastPerformanceByExercise(): Map<String, List<SetPerformance>> {
        val work = setLogs.value.filter { !it.warmup && it.weightKg > 0 }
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
    suspend fun exportJson(): String = Exporter.json(
        dao.exercisesOnce(), dao.routinesOnce(),
        routines.value.flatMap { dao.routineExercisesOnce(it.id) },
        dao.sessionsOnce(), dao.setLogsOnce()
    )
    fun importJson(text: String) {
        viewModelScope.launch {
            try {
                val imported = Exporter.parseJson(text)
                val existingNames = dao.exercisesOnce().map { it.name.lowercase() }.toSet()
                dao.insertExercises(imported.exercises.filter { it.name.lowercase() !in existingNames })
                for ((routine, items) in imported.routines) {
                    val id = dao.insertRoutine(routine.copy(id = 0, sort = dao.routineCount()))
                    dao.insertRoutineExercises(items.map { it.copy(id = 0, routineId = id) })
                }
                for ((session, sets) in imported.sessions) {
                    val id = dao.insertSession(session.copy(id = 0))
                    dao.insertSetLogs(sets.map { it.copy(id = 0, sessionId = id) })
                }
                _message.value = "Import complete: ${imported.sessions.size} sessions, ${imported.routines.size} routines."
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
            LocalDate.ofInstant(java.time.Instant.ofEpochMilli(it.startedAt), zone).toEpochDay()
        }.toSet()
        val streak = Streaks.currentStreak(days, LocalDate.now(zone).toEpochDay())
        val allRoutines = dao.routinesOnce()
        val lastRoutineId = allSessions.firstOrNull { it.routineId != null }?.routineId
        val next = if (allRoutines.isEmpty()) "Workout" else {
            val idx = allRoutines.indexOfFirst { it.id == lastRoutineId }
            allRoutines[(idx + 1).mod(allRoutines.size)].name
        }
        settingsStore.update({ it.copy(nextWorkoutName = next, streak = streak) }, settings.value)
        TempoWidget.pushState(getApplication(), next, streak)
        val rawItems = allRoutines.flatMap { dao.routineExercisesOnce(it.id) }
        // Watch shows the overload target weight when Pro (computed here, on-device).
        val items = if (isPro.value) rawItems.map { re ->
            overloadFor(re)?.let { re.copy(targetWeightKg = it.weightKg) } ?: re
        } else rawItems
        PhoneSync.pushRoutines(getApplication(), allRoutines, items, next, streak, isPro.value)
    }

    companion object {
        const val FREE_ROUTINES = 3
        const val FREE_CUSTOM_EXERCISES = 3
    }
}
