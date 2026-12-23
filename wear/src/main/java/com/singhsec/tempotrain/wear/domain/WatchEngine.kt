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
    var state = IntervalState(secondsLeft = config.prepareSec)
        private set
    enum class Cue { PHASE_CHANGE, COUNTDOWN_BEEP, FINISH }
    fun start() { if (state.phase == Phase.DONE) reset(); state = state.copy(running = true) }
    fun pause() { state = state.copy(running = false) }
    fun reset() { state = IntervalState(secondsLeft = config.prepareSec) }
    fun addAmrapRound() { if (config.amrap) state = state.copy(amrapRounds = state.amrapRounds + 1) }
    fun skip(): List<Cue> = if (state.phase == Phase.DONE) emptyList() else advance()
    /** Advance [seconds] ticks at once (wall-clock catch-up). */
    fun advance(seconds: Int): List<Cue> {
        if (seconds <= 0) return emptyList()
        val cues = mutableListOf<Cue>()
        repeat(seconds) { if (state.phase != Phase.DONE) cues += tick() }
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
            Phase.READY -> s.copy(phase = Phase.WORK, round = 1, set = 1, secondsLeft = config.workSec)
            Phase.WORK -> when {
                s.round < config.rounds ->
                    if (config.restSec > 0) s.copy(phase = Phase.REST, secondsLeft = config.restSec)
                    else s.copy(phase = Phase.WORK, round = s.round + 1, secondsLeft = config.workSec)
                s.set < config.sets -> s.copy(phase = Phase.SET_REST, secondsLeft = max(1, config.setRestSec))
                else -> s.copy(phase = Phase.DONE, secondsLeft = 0, running = false)
            }
            Phase.REST -> s.copy(phase = Phase.WORK, round = s.round + 1, secondsLeft = config.workSec)
            Phase.SET_REST -> s.copy(phase = Phase.WORK, set = s.set + 1, round = 1, secondsLeft = config.workSec)
            Phase.DONE -> s
        }
        return if (state.phase == Phase.DONE) listOf(Cue.FINISH) else listOf(Cue.PHASE_CHANGE)
    }
}
fun formatClock(totalSec: Int): String = "%d:%02d".format(max(0, totalSec) / 60, max(0, totalSec) % 60)
