package com.singhsec.tempotrain.data

/** Built-in exercise catalog + starter routines/programs. Seeded once, editable after. */
object Catalog {
    val exercises: List<Exercise> = listOf(
        Exercise(name = "Barbell Back Squat", muscle = "Legs", equipment = "Barbell"),
        Exercise(name = "Front Squat", muscle = "Legs", equipment = "Barbell"),
        Exercise(name = "Romanian Deadlift", muscle = "Legs", equipment = "Barbell"),
        Exercise(name = "Deadlift", muscle = "Back", equipment = "Barbell"),
        Exercise(name = "Leg Press", muscle = "Legs", equipment = "Machine"),
        Exercise(name = "Walking Lunge", muscle = "Legs", equipment = "Dumbbell"),
        Exercise(name = "Bulgarian Split Squat", muscle = "Legs", equipment = "Dumbbell"),
        Exercise(name = "Hip Thrust", muscle = "Glutes", equipment = "Barbell"),
        Exercise(name = "Standing Calf Raise", muscle = "Calves", equipment = "Machine"),
        Exercise(name = "Seated Calf Raise", muscle = "Calves", equipment = "Machine"),
        Exercise(name = "Leg Extension", muscle = "Legs", equipment = "Machine"),
        Exercise(name = "Lying Leg Curl", muscle = "Legs", equipment = "Machine"),
        Exercise(name = "Barbell Bench Press", muscle = "Chest", equipment = "Barbell"),
        Exercise(name = "Incline Dumbbell Press", muscle = "Chest", equipment = "Dumbbell"),
        Exercise(name = "Dumbbell Fly", muscle = "Chest", equipment = "Dumbbell"),
        Exercise(name = "Push-Up", muscle = "Chest", equipment = "Bodyweight"),
        Exercise(name = "Cable Fly", muscle = "Chest", equipment = "Cable"),
        Exercise(name = "Chest Dip", muscle = "Chest", equipment = "Bodyweight"),
        Exercise(name = "Overhead Press", muscle = "Shoulders", equipment = "Barbell"),
        Exercise(name = "Dumbbell Shoulder Press", muscle = "Shoulders", equipment = "Dumbbell"),
        Exercise(name = "Lateral Raise", muscle = "Shoulders", equipment = "Dumbbell"),
        Exercise(name = "Rear Delt Fly", muscle = "Shoulders", equipment = "Dumbbell"),
        Exercise(name = "Face Pull", muscle = "Shoulders", equipment = "Cable"),
        Exercise(name = "Pull-Up", muscle = "Back", equipment = "Bodyweight"),
        Exercise(name = "Lat Pulldown", muscle = "Back", equipment = "Cable"),
        Exercise(name = "Barbell Row", muscle = "Back", equipment = "Barbell"),
        Exercise(name = "Seated Cable Row", muscle = "Back", equipment = "Cable"),
        Exercise(name = "One-Arm Dumbbell Row", muscle = "Back", equipment = "Dumbbell"),
        Exercise(name = "Chest-Supported Row", muscle = "Back", equipment = "Machine"),
        Exercise(name = "Straight-Arm Pulldown", muscle = "Back", equipment = "Cable"),
        Exercise(name = "Shrug", muscle = "Traps", equipment = "Dumbbell"),
        Exercise(name = "Barbell Curl", muscle = "Biceps", equipment = "Barbell"),
        Exercise(name = "Dumbbell Curl", muscle = "Biceps", equipment = "Dumbbell"),
        Exercise(name = "Hammer Curl", muscle = "Biceps", equipment = "Dumbbell"),
        Exercise(name = "Incline Curl", muscle = "Biceps", equipment = "Dumbbell"),
        Exercise(name = "Triceps Pushdown", muscle = "Triceps", equipment = "Cable"),
        Exercise(name = "Overhead Cable Extension", muscle = "Triceps", equipment = "Cable"),
        Exercise(name = "Close-Grip Bench Press", muscle = "Triceps", equipment = "Barbell"),
        Exercise(name = "Skull Crusher", muscle = "Triceps", equipment = "Barbell"),
        Exercise(name = "Kettlebell Swing", muscle = "Full Body", equipment = "Kettlebell"),
        Exercise(name = "Goblet Squat", muscle = "Legs", equipment = "Kettlebell"),
        Exercise(name = "Turkish Get-Up", muscle = "Full Body", equipment = "Kettlebell"),
        Exercise(name = "Farmer Carry", muscle = "Full Body", equipment = "Dumbbell"),
        Exercise(name = "Plank", muscle = "Core", equipment = "Bodyweight"),
        Exercise(name = "Hanging Leg Raise", muscle = "Core", equipment = "Bodyweight"),
        Exercise(name = "Cable Crunch", muscle = "Core", equipment = "Cable"),
        Exercise(name = "Russian Twist", muscle = "Core", equipment = "Bodyweight"),
        Exercise(name = "Burpee", muscle = "Conditioning", equipment = "Bodyweight"),
        Exercise(name = "Box Jump", muscle = "Conditioning", equipment = "Bodyweight"),
        Exercise(name = "Battle Ropes", muscle = "Conditioning", equipment = "Other"),
        Exercise(name = "Rowing Machine", muscle = "Conditioning", equipment = "Machine"),
        Exercise(name = "Assault Bike", muscle = "Conditioning", equipment = "Machine"),
        Exercise(name = "Sled Push", muscle = "Conditioning", equipment = "Other")
    )

    data class RoutineTemplate(
        val name: String, val dayLabel: String, val program: String,
        val items: List<Item>
    )
    data class Item(
        val exercise: String, val sets: Int, val repBottom: Int, val repTop: Int,
        val restSec: Int = 90, val superset: String = ""
    )

    val starterRoutines: List<RoutineTemplate> = listOf(
        RoutineTemplate("Push Day", "Day 1", "Starter PPL", listOf(
            Item("Barbell Bench Press", 4, 5, 8, 150),
            Item("Overhead Press", 3, 6, 10, 120),
            Item("Incline Dumbbell Press", 3, 8, 12, 90),
            Item("Lateral Raise", 3, 12, 20, 60, "A"),
            Item("Triceps Pushdown", 3, 10, 15, 60, "A")
        )),
        RoutineTemplate("Pull Day", "Day 2", "Starter PPL", listOf(
            Item("Deadlift", 3, 3, 5, 180),
            Item("Pull-Up", 4, 5, 10, 120),
            Item("Barbell Row", 3, 8, 12, 90),
            Item("Face Pull", 3, 12, 20, 60, "A"),
            Item("Dumbbell Curl", 3, 10, 15, 60, "A")
        )),
        RoutineTemplate("Leg Day", "Day 3", "Starter PPL", listOf(
            Item("Barbell Back Squat", 4, 5, 8, 180),
            Item("Romanian Deadlift", 3, 8, 12, 120),
            Item("Leg Press", 3, 10, 15, 90),
            Item("Lying Leg Curl", 3, 10, 15, 60, "A"),
            Item("Standing Calf Raise", 4, 10, 20, 60, "A")
        ))
    )

    /** Pro program templates: one tap creates all days as routines. */
    val programs: List<Pair<String, List<RoutineTemplate>>> = listOf(
        "5x5 Strength" to listOf(
            RoutineTemplate("5x5 A", "Mon", "5x5 Strength", listOf(
                Item("Barbell Back Squat", 5, 5, 5, 180), Item("Barbell Bench Press", 5, 5, 5, 180),
                Item("Barbell Row", 5, 5, 5, 150))),
            RoutineTemplate("5x5 B", "Wed", "5x5 Strength", listOf(
                Item("Barbell Back Squat", 5, 5, 5, 180), Item("Overhead Press", 5, 5, 5, 180),
                Item("Deadlift", 1, 5, 5, 180)))
        ),
        "Upper / Lower" to listOf(
            RoutineTemplate("Upper Power", "Day 1", "Upper / Lower", listOf(
                Item("Barbell Bench Press", 4, 5, 8, 150), Item("Barbell Row", 4, 6, 10, 120),
                Item("Overhead Press", 3, 8, 12, 90), Item("Lat Pulldown", 3, 10, 15, 90))),
            RoutineTemplate("Lower Power", "Day 2", "Upper / Lower", listOf(
                Item("Barbell Back Squat", 4, 5, 8, 180), Item("Romanian Deadlift", 3, 8, 12, 120),
                Item("Walking Lunge", 3, 10, 16, 90), Item("Standing Calf Raise", 4, 10, 20, 60))),
            RoutineTemplate("Upper Pump", "Day 3", "Upper / Lower", listOf(
                Item("Incline Dumbbell Press", 3, 10, 15, 75), Item("Seated Cable Row", 3, 10, 15, 75),
                Item("Lateral Raise", 4, 12, 20, 45, "A"), Item("Hammer Curl", 3, 10, 15, 45, "A"),
                Item("Triceps Pushdown", 3, 10, 15, 45, "B"))),
            RoutineTemplate("Lower Pump", "Day 4", "Upper / Lower", listOf(
                Item("Front Squat", 3, 8, 12, 120), Item("Hip Thrust", 3, 10, 15, 90),
                Item("Leg Extension", 3, 12, 20, 60, "A"), Item("Seated Calf Raise", 4, 12, 20, 60, "A")))
        ),
        "Full Body 3x" to listOf(
            RoutineTemplate("Full Body A", "Mon", "Full Body 3x", listOf(
                Item("Barbell Back Squat", 3, 6, 10, 150), Item("Barbell Bench Press", 3, 6, 10, 120),
                Item("Seated Cable Row", 3, 10, 15, 90))),
            RoutineTemplate("Full Body B", "Wed", "Full Body 3x", listOf(
                Item("Deadlift", 3, 4, 6, 180), Item("Overhead Press", 3, 6, 10, 120),
                Item("Lat Pulldown", 3, 10, 15, 90))),
            RoutineTemplate("Full Body C", "Fri", "Full Body 3x", listOf(
                Item("Goblet Squat", 3, 10, 15, 90), Item("Incline Dumbbell Press", 3, 10, 15, 90),
                Item("One-Arm Dumbbell Row", 3, 10, 15, 75)))
        ),
        "HIIT Finisher Week" to listOf(
            RoutineTemplate("Kettlebell Circuit", "Day 1", "HIIT Finisher Week", listOf(
                Item("Kettlebell Swing", 5, 15, 20, 60), Item("Goblet Squat", 4, 12, 15, 60),
                Item("Push-Up", 4, 10, 20, 60))),
            RoutineTemplate("Bodyweight Burner", "Day 2", "HIIT Finisher Week", listOf(
                Item("Burpee", 5, 10, 15, 60), Item("Walking Lunge", 4, 16, 24, 60),
                Item("Plank", 3, 1, 1, 45)))
        )
    )

    val presets: List<IntervalPreset> = listOf(
        IntervalPreset(name = "Tabata Classic", mode = "TABATA", workSec = 20, restSec = 10, rounds = 8),
        IntervalPreset(name = "Tabata x2 Sets", mode = "TABATA", workSec = 20, restSec = 10, rounds = 8, sets = 2, setRestSec = 60),
        IntervalPreset(name = "EMOM 10", mode = "EMOM", workSec = 40, restSec = 20, rounds = 10),
        IntervalPreset(name = "EMOM 20", mode = "EMOM", workSec = 45, restSec = 15, rounds = 20),
        IntervalPreset(name = "AMRAP 12", mode = "AMRAP", workSec = 720, restSec = 0, rounds = 1),
        IntervalPreset(name = "HIIT 40/20", mode = "CUSTOM", workSec = 40, restSec = 20, rounds = 10),
        IntervalPreset(name = "Sprint 30/30", mode = "CUSTOM", workSec = 30, restSec = 30, rounds = 10)
    )
}
