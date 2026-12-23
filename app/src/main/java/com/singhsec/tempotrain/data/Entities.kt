package com.singhsec.tempotrain.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "exercises", indices = [Index("name")])
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscle: String,
    val equipment: String,
    val custom: Boolean = false,
    val notes: String = ""
)

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dayLabel: String = "",
    val program: String = "",
    val sort: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "routine_exercises",
    foreignKeys = [ForeignKey(Routine::class, ["id"], ["routineId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("routineId")]
)
data class RoutineExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val sets: Int = 3,
    val repBottom: Int = 8,
    val repTop: Int = 12,
    val targetWeightKg: Double = 0.0,
    val targetRpe: Double = 8.0,
    val restSec: Int = 90,
    val supersetGroup: String = "",
    val sort: Int = 0
)

@Entity(tableName = "sessions", indices = [Index("startedAt")])
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long? = null,
    val name: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val notes: String = "",
    val source: String = "phone" // phone | watch | interval
)

@Entity(
    tableName = "set_logs",
    foreignKeys = [ForeignKey(Session::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index("exerciseName")]
)
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long = 0,
    val exerciseName: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val rpe: Double? = null,
    val warmup: Boolean = false,
    val supersetGroup: String = "",
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "interval_presets")
data class IntervalPreset(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mode: String,
    val workSec: Int,
    val restSec: Int,
    val rounds: Int,
    val sets: Int = 1,
    val setRestSec: Int = 60,
    val custom: Boolean = false
)

@Dao
interface TempoDao {
    @Query("SELECT * FROM exercises ORDER BY custom ASC, muscle ASC, name ASC")
    fun exercises(): Flow<List<Exercise>>
    @Query("SELECT * FROM exercises ORDER BY name ASC")
    suspend fun exercisesOnce(): List<Exercise>
    @Insert suspend fun insertExercise(e: Exercise): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertExercises(list: List<Exercise>)
    @Query("DELETE FROM exercises WHERE id = :id AND custom = 1") suspend fun deleteCustomExercise(id: Long)
    @Query("SELECT COUNT(*) FROM exercises WHERE custom = 1") suspend fun customExerciseCount(): Int

    @Query("SELECT * FROM routines ORDER BY sort ASC, id ASC") fun routines(): Flow<List<Routine>>
    @Query("SELECT * FROM routines ORDER BY sort ASC, id ASC") suspend fun routinesOnce(): List<Routine>
    @Insert suspend fun insertRoutine(r: Routine): Long
    @Update suspend fun updateRoutine(r: Routine)
    @Query("DELETE FROM routines WHERE id = :id") suspend fun deleteRoutine(id: Long)
    @Query("SELECT COUNT(*) FROM routines") suspend fun routineCount(): Int

    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY sort ASC")
    fun routineExercises(routineId: Long): Flow<List<RoutineExercise>>
    @Query("SELECT * FROM routine_exercises ORDER BY routineId ASC, sort ASC")
    fun allRoutineExercises(): Flow<List<RoutineExercise>>
    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY sort ASC")
    suspend fun routineExercisesOnce(routineId: Long): List<RoutineExercise>
    @Insert suspend fun insertRoutineExercise(re: RoutineExercise): Long
    @Insert suspend fun insertRoutineExercises(list: List<RoutineExercise>)
    @Update suspend fun updateRoutineExercise(re: RoutineExercise)
    @Query("DELETE FROM routine_exercises WHERE id = :id") suspend fun deleteRoutineExercise(id: Long)
    @Query("DELETE FROM routine_exercises WHERE routineId = :routineId") suspend fun clearRoutineExercises(routineId: Long)

    @Query("SELECT * FROM sessions WHERE endedAt IS NOT NULL ORDER BY startedAt DESC")
    fun sessions(): Flow<List<Session>>
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC") suspend fun sessionsOnce(): List<Session>
    @Insert suspend fun insertSession(s: Session): Long
    @Update suspend fun updateSession(s: Session)
    @Query("DELETE FROM sessions WHERE id = :id") suspend fun deleteSession(id: Long)

    @Query("SELECT * FROM set_logs ORDER BY completedAt ASC") fun setLogs(): Flow<List<SetLog>>
    @Query("SELECT * FROM set_logs ORDER BY completedAt ASC") suspend fun setLogsOnce(): List<SetLog>
    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY id ASC") suspend fun setLogsForSession(sessionId: Long): List<SetLog>
    @Insert suspend fun insertSetLogs(list: List<SetLog>)
    @Insert suspend fun insertSetLog(s: SetLog): Long

    @Query("SELECT * FROM interval_presets ORDER BY custom ASC, id ASC") fun presets(): Flow<List<IntervalPreset>>
    @Insert suspend fun insertPreset(p: IntervalPreset): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertPresets(list: List<IntervalPreset>)
    @Query("DELETE FROM interval_presets WHERE id = :id AND custom = 1") suspend fun deletePreset(id: Long)

    @Query("DELETE FROM set_logs") suspend fun deleteAllSetLogs()
    @Query("DELETE FROM sessions") suspend fun deleteAllSessions()
}

@Database(
    entities = [Exercise::class, Routine::class, RoutineExercise::class, Session::class, SetLog::class, IntervalPreset::class],
    version = 1,
    exportSchema = false
)
abstract class TempoDatabase : RoomDatabase() {
    abstract fun dao(): TempoDao
}
