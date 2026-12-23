package com.singhsec.tempotrain.wear.domain

import kotlin.math.max

/** Watch copy of the interval state machine (kept dependency-free; phone has the full engine). */
enum class Phase { READY, WORK, REST, SET_REST, DONE }
data class IntervalConfig(
    val name: String, val workSec: Int, val restSec: Int, val rounds: Int,
    val sets: Int = 1, val setRestSec: Int = 60, val prepareSec: Int = 5, val amrap: Boolean = false
)
data class IntervalState(
    val phase: Phase = Phase.READY, val round: Int = 1, val set: Int = 1,
    val secondsLeft: Int = 0, val elapsedSec: Int = 0, val running: Boolean = false,
    val amrapRounds: Int = 0
)
class IntervalEngine(val config: IntervalConfig) {
    // Degenerate configs are coerced rather than crashing or stalling on-watch:
    // work/rounds/sets are at least 1; zero prepare starts in WORK; zero
    // rest/set-rest skips that phase entirely.
    private val prepareSec = max(0, config.prepareSec)
    private val workSec = max(1, config.workSec)
    private val restSec = max(0, config.restSec)
    private val rounds = max(1, config.rounds)
    private val sets = max(1, config.sets)
    private val setRestSec = max(0, config.setRestSec)

    var state = initialState()
        private set
    enum class Cue { PHASE_CHANGE, COUNTDOWN_BEEP, FINISH }
    private fun initialState(): IntervalState =
        if (prepareSec > 0) IntervalState(secondsLeft = prepareSec)
        else IntervalState(phase = Phase.WORK, secondsLeft = workSec)
    fun start() { if (state.phase == Phase.DONE) reset(); state = state.copy(running = true) }
    fun pause() { state = state.copy(running = false) }
    fun reset() { state = initialState() }
    fun addAmrapRound() {
        if (config.amrap && state.phase == Phase.WORK)
            state = state.copy(amrapRounds = state.amrapRounds + 1)
    }
    fun skip(): List<Cue> = if (state.phase == Phase.DONE) emptyList() else advance()
    /** Advance [seconds] ticks at once (wall-clock catch-up). */
    fun advance(seconds: Int): List<Cue> {
        if (seconds <= 0) return emptyList()
        val cues = mutableListOf<Cue>()
        var remaining = seconds
        // Stop at DONE/paused instead of spinning through a huge catch-up.
        while (remaining > 0 && state.running && state.phase != Phase.DONE) {
            cues += tick()
            remaining--
        }
        return cues.filter { it != Cue.COUNTDOWN_BEEP } +
            if (cues.lastOrNull() == Cue.COUNTDOWN_BEEP) listOf(Cue.COUNTDOWN_BEEP) else emptyList()
    }
    fun tick(): List<Cue> {
        if (!state.running || state.phase == Phase.DONE) return emptyList()
        val left = state.secondsLeft - 1
        state = state.copy(elapsedSec = state.elapsedSec + 1)
        if (left > 0) {
            state = state.copy(secondsLeft = left)
            return if (left <= 3) listOf(Cue.COUNTDOWN_BEEP) else emptyList()
        }
        return advance()
    }
    private fun advance(): List<Cue> {
        val s = state
        state = when (s.phase) {
            Phase.READY -> s.copy(phase = Phase.WORK, round = 1, set = 1, secondsLeft = workSec)
            Phase.WORK -> when {
                s.round < rounds ->
                    if (restSec > 0) s.copy(phase = Phase.REST, secondsLeft = restSec)
                    else s.copy(phase = Phase.WORK, round = s.round + 1, secondsLeft = workSec)
                s.set < sets ->
                    if (setRestSec > 0) s.copy(phase = Phase.SET_REST, secondsLeft = setRestSec)
                    else s.copy(phase = Phase.WORK, set = s.set + 1, round = 1, secondsLeft = workSec)
                else -> s.copy(phase = Phase.DONE, secondsLeft = 0, running = false)
            }
            Phase.REST -> s.copy(phase = Phase.WORK, round = s.round + 1, secondsLeft = workSec)
            Phase.SET_REST -> s.copy(phase = Phase.WORK, set = s.set + 1, round = 1, secondsLeft = workSec)
            Phase.DONE -> s
        }
        return if (state.phase == Phase.DONE) listOf(Cue.FINISH) else listOf(Cue.PHASE_CHANGE)
    }
}
fun formatClock(totalSec: Int): String = "%d:%02d".format(max(0, totalSec) / 60, max(0, totalSec) % 60)
