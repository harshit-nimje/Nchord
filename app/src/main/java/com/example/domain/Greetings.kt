package com.example.domain

private val ANY = listOf(
    "Ears ready?", "Pick your poison", "Volume is a lifestyle", "Main character hours",
    "Skip responsibly", "You again. Nice.", "Aux is yours", "What's the damage today?",
    "Missed you a little", "Bass before business", "One more song. Sure."
)
private val MORNING = listOf(
    "Rise, shine, press play", "Coffee, then chorus", "Soft start today?", "Morning, sunshine",
    "Alarm lost. Music won.", "Be gentle, it's early"
)
private val AFTERNOON = listOf(
    "Lunch has a soundtrack", "Midday slump? Fixed.", "Working, allegedly", "Hydrate. Then vibe.",
    "Afternoon, superstar"
)
private val EVENING = listOf(
    "Golden hour, golden tunes", "You made it. Play.", "Unwind o'clock", "Dinner, but cinematic",
    "Evening, lovely"
)
private val NIGHT = listOf(
    "Still up?", "3am thoughts incoming", "Sleep is a rumour", "Moon's listening too",
    "Quiet world, loud heart", "Don't text them. Listen."
)

fun greeting(hour: Int, seed: Int = kotlin.random.Random.nextInt(Int.MAX_VALUE)): String {
    val timed = when (hour) {
        in 5..11 -> MORNING
        in 12..16 -> AFTERNOON
        in 17..21 -> EVENING
        else -> NIGHT
    }
    val pool = timed + timed + ANY // time-aware lines twice as likely
    return pool[seed.mod(pool.size)]
}
