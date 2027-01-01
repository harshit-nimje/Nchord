package com.example.domain

import com.example.data.model.SuggestedPlaylist

/**
 * Home's situational shelves, built from the clock, the calendar and the artists you return to.
 * Tiles carry only a search phrase, so nothing is fetched until one is opened.
 */
internal object HomeShelves {
    data class Shelf(val title: String, val playlists: List<SuggestedPlaylist>)

    private val ACCENTS = longArrayOf(0xFFD71921, 0xFF1ED760, 0xFFA855F7, 0xFF38BDF8, 0xFFF59E0B)

    private fun shelf(title: String, vararg picks: Pair<String, String>) = Shelf(
        title,
        picks.mapIndexed { i, (name, line) ->
            SuggestedPlaylist(
                id = "shelf_" + name.lowercase().replace(Regex("[^a-z0-9]+"), "_"),
                title = name,
                subtitle = line,
                badge = "NCHORD",
                artworkUrl = "",
                trackCount = 0,
                seedQuery = name,
                accentHex = ACCENTS[(i + title.length) % ACCENTS.size]
            )
        }
    )

    /** [day] is Calendar.DAY_OF_WEEK (1 = Sunday); [month] is 0-based. */
    fun build(hour: Int, day: Int, month: Int, artists: List<String>): List<Shelf> {
        val now = when (hour) {
            in 5..10 -> shelf("Good morning", "Morning Acoustic" to "Ease into it", "Sunrise Indie Hindi" to "Soft and bright", "Wake Up Pop Hits" to "Get moving", "Morning Raga Instrumental" to "Slow start")
            in 11..16 -> shelf("This afternoon", "Deep Focus Instrumental" to "Heads down", "Lo-Fi Study Beats" to "Steady tempo", "Feel Good Bollywood" to "Lunch break lift", "Afternoon Chill Pop" to "Keep it light")
            in 17..21 -> shelf("This evening", "Evening Drive" to "Windows down", "Golden Hour Indie" to "As the light goes", "Workout Energy" to "Burn the day off", "Punjabi Party Hits" to "Turn it up")
            else -> shelf("Up late", "Late Night Lofi" to "Keep it low", "Midnight R&B" to "Slow and warm", "Hindi Sad Songs" to "Let it out", "Sleep Ambient" to "Drift off")
        }
        val weekend = day == 1 || day == 7 || (day == 6 && hour >= 17)
        val week = if (weekend) {
            shelf("It's the weekend", "Weekend Party Mix" to "Loud is fine", "Road Trip Songs" to "For the long way", "Slow Sunday Jazz" to "No plans", "Dance Floor Electronic" to "Four to the floor")
        } else {
            shelf("Through the week", "Commute Hits" to "Shrink the journey", "Coding Synthwave" to "Flow state", "Gym Phonk" to "One more set", "Coffee Shop Acoustic" to "A small break")
        }
        val season = when (month) {
            in 5..8 -> shelf("Monsoon", "Monsoon Hindi Songs" to "Rain on the window", "Rainy Day Lofi" to "Stay in", "Chai And Ghazals" to "Warm cup")
            10, 11, 0 -> shelf("Winter", "Winter Acoustic" to "Blanket weather", "Cozy Indie Folk" to "Warm strings", "Wedding Season Bollywood" to "Dance anyway")
            else -> shelf("Summer", "Summer Pop Hits" to "Long days", "Tropical House" to "Cool down", "Indie Road Anthems" to "Out of town")
        }
        val moods = shelf("Pick a mood", "Happy Songs" to "Up", "Calm Piano" to "Settle", "Romantic Hindi" to "Soft hearts", "Heartbreak Songs" to "It happens", "Hype Rap" to "Charge", "90s Nostalgia Bollywood" to "Take me back")
        val yours = artists.take(6)
        val because = if (yours.isEmpty()) emptyList() else listOf(
            shelf("Because you play them", *yours.map { "$it Radio" to "Them and their circle" }.toTypedArray())
        )
        return listOf(now, week) + because + season + moods
    }
}
