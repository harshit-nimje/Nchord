package com.example.ui

import androidx.compose.runtime.Immutable
import com.example.data.model.CollectionPageState
import com.example.data.model.HomeFeedFilter
import com.example.data.model.LyricLine
import com.example.data.model.RepeatModeState
import com.example.data.model.SpotifyPlaylistSummary
import com.example.data.model.SpotifyProfileState
import com.example.data.model.SuggestedPlaylist
import com.example.data.model.TrackItem

enum class NothingTab(val route: String) {
    HOME("route_home"),
    SEARCH("route_search"),
    LIBRARY("route_library"),
    SWIPE("route_swipe"),
    SOURCES("route_sources")
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    PLAYLISTS("Playlists"),
    ARTISTS("Artists")
}

@Immutable
data class MoodChannel(
    val id: String,
    val label: String,
    val artistSeeds: List<String>,
    val releaseSeeds: List<String>,
    val playlistSeeds: List<Pair<String, String>>
)

val DEFAULT_MOOD_CHANNELS = listOf(
    MoodChannel(
        id = "foryou",
        label = "For You",
        artistSeeds = listOf("The Weeknd", "Daft Punk", "Tame Impala", "Frank Ocean", "Fred again.."),
        releaseSeeds = listOf("Daft Punk Random Access Memories", "Tame Impala Currents", "The Weeknd Dawn FM", "Justice Hyperdrama"),
        playlistSeeds = listOf(
            "After Hours Rotation::The Weeknd|Kavinsky|Gesaffelstein|Daft Punk" to "For You",
            "Indie Psych Signals::Tame Impala|MGMT|Empire of the Sun|Gorillaz" to "Daily Mix",
            "Warehouse Pulse::Fred again..|Disclosure|Kaytranada|Justice" to "Club",
            "Midnight Velvet::Frank Ocean|SZA|Daniel Caesar|Joji" to "Late Night"
        )
    ),
    MoodChannel(
        id = "synth",
        label = "Synthwave",
        artistSeeds = listOf("Kavinsky", "The Midnight", "M83", "Gesaffelstein", " Gunship"),
        releaseSeeds = listOf("Kavinsky OutRun", "M83 Hurry Up We're Dreaming", "The Weeknd After Hours", "Justice Cross"),
        playlistSeeds = listOf(
            "Nightcall Outrun::Kavinsky|The Midnight|M83|College" to "Synthwave",
            "Analog Chrome::Daft Punk|Justice|SebastiAn|Röyksopp" to "Analog",
            "Dark Clubbing::Gesaffelstein|Boy Harsher|Perturbator|Carpenter Brut" to "Midnight",
            "Neon Horizon::FM-84|Timecop1983|Gunship|Chromatics" to "Neon"
        )
    ),
    MoodChannel(
        id = "electronic",
        label = "Electronic",
        artistSeeds = listOf("Fred again..", "Disclosure", "RÜFÜS DU SOL", "Kaytranada", "Bicep"),
        releaseSeeds = listOf("Disclosure Settle", "Kaytranada 99.9%", "Bicep Isles", "ODESZA A Moment Apart"),
        playlistSeeds = listOf(
            "Boiler Room Energy::Fred again..|Four Tet|Skrillex|Overmono" to "Club",
            "UK Garage & House::Disclosure|Sammy Virji|Interplanetary Criminal|Conducta" to "Warehouse",
            "Melodic Afterhours::RÜFÜS DU SOL|Bicep|Lane 8|Ben Böhmer" to "Afterhours",
            "Future Bounce::Kaytranada|SG Lewis|Channel Tres|Franc Moody" to "Groove"
        )
    ),
    MoodChannel(
        id = "indie",
        label = "Alt & Indie",
        artistSeeds = listOf("Tame Impala", "Arctic Monkeys", "Radiohead", "The Strokes", "Beach House"),
        releaseSeeds = listOf("Arctic Monkeys AM", "Radiohead In Rainbows", "The Strokes Is This It", "Beach House Bloom"),
        playlistSeeds = listOf(
            "Modern Indie Icons::Tame Impala|Arctic Monkeys|The Strokes|Phoenix" to "Indie",
            "Dream Pop Haze::Beach House|Cocteau Twins|Slowdive|Men I Trust" to "Atmospheric",
            "Art Rock Essentials::Radiohead|Gorillaz|LCD Soundsystem|Interpol" to "Guitar",
            "Golden Hour Indie::Mac DeMarco|Clairo|Wallows|Balu Brigada" to "Editorial"
        )
    ),
    MoodChannel(
        id = "hiphop",
        label = "Hip-Hop",
        artistSeeds = listOf("Kendrick Lamar", "Travis Scott", "Metro Boomin", "Tyler, The Creator", "Kanye West"),
        releaseSeeds = listOf("Kendrick Lamar DAMN", "Metro Boomin Heroes & Villains", "Travis Scott ASTROWORLD", "Tyler The Creator IGOR"),
        playlistSeeds = listOf(
            "Vanguard Bars::Kendrick Lamar|J. Cole|Pusha T|Denzel Curry" to "Hip-Hop",
            "808 Architecture::Metro Boomin|Travis Scott|Future|Don Toliver" to "Heavy Bass",
            "Alt Rap Vision::Tyler, The Creator|A\$AP Rocky|Kid Cudi|Vince Staples" to "Lyrical",
            "Late Night Cypher::21 Savage|Drake|Baby Keem|JID" to "Rotation"
        )
    ),
    MoodChannel(
        id = "rnb",
        label = "R&B",
        artistSeeds = listOf("Frank Ocean", "SZA", "Brent Faiyaz", "Daniel Caesar", "Steve Lacy"),
        releaseSeeds = listOf("SZA SOS", "Frank Ocean Channel Orange", "Daniel Caesar Freudian", "Steve Lacy Gemini Rights"),
        playlistSeeds = listOf(
            "Alt R&B Spectrum::Frank Ocean|SZA|Steve Lacy|Blood Orange" to "Alt R&B",
            "After Midnight::Brent Faiyaz|Bryson Tiller|6LACK|PARTYNEXTDOOR" to "Velvet",
            "Warm Neo-Soul::Daniel Caesar|Anderson .Paak|Kali Uchis| Cleo Sol" to "Warm",
            "Silk & Sub-Bass::The Weeknd|Miguel|Giveon|H.E.R." to "Smooth"
        )
    ),
    MoodChannel(
        id = "lofi",
        label = "Lo-Fi",
        artistSeeds = listOf("Nujabes", "Joji", "Cigarettes After Sex", "J Dilla", "Khruangbin"),
        releaseSeeds = listOf("Nujabes Modal Soul", "Joji BALLADS 1", "Khruangbin Con Todo El Mundo", "Cigarettes After Sex"),
        playlistSeeds = listOf(
            "Analog Tape Study::Nujabes|J Dilla|uyama hiroto|Idealism" to "Focus",
            "Midnight Rain::Joji|Cigarettes After Sex|d4vd|keshi" to "Calm",
            "Warm Vinyl Grooves::Khruangbin|Tom Misch|FKJ| Yussef Dayes" to "Instrumental",
            "Static & Sleep::Brian Eno|Aphex Twin|Boards of Canada|Tycho" to "Ambient"
        )
    ),
    MoodChannel(
        id = "rock",
        label = "Rock",
        artistSeeds = listOf("Deftones", "Linkin Park", "Muse", "Pink Floyd", "Nirvana"),
        releaseSeeds = listOf("Deftones White Pony", "Pink Floyd Dark Side of the Moon", "Linkin Park Meteora", "Nirvana Nevermind"),
        playlistSeeds = listOf(
            "Heavy Shoegaze::Deftones|Loathe|Superheaven|My Bloody Valentine" to "Distortion",
            "Stadium Voltage::Muse|Linkin Park|Queens of the Stone Age|Foo Fighters" to "Anthems",
            "Analog Prog Classics::Pink Floyd|Led Zeppelin|Fleetwood Mac|David Bowie" to "Analog",
            "90s Grunge & Alt::Nirvana|Soundgarden|Smashing Pumpkins|Pearl Jam" to "Stage"
        )
    ),
    MoodChannel(
        id = "pop",
        label = "Pop",
        artistSeeds = listOf("Billie Eilish", "Charli xcx", "Dua Lipa", "Post Malone", "Lorde"),
        releaseSeeds = listOf("Billie Eilish HIT ME HARD AND SOFT", "Charli xcx BRAT", "Dua Lipa Future Nostalgia", "Lorde Melodrama"),
        playlistSeeds = listOf(
            "Club Pop Vanguard::Charli xcx|Troye Sivan|Caroline Polachek|PinkPantheress" to "Fresh",
            "Dark Alt-Pop::Billie Eilish|Lorde|Lana Del Rey|Olivia Rodrigo" to "Trending",
            "Nu-Disco Pop::Dua Lipa|Sabrina Carpenter|Chappell Roan|Kylie Minogue" to "Upbeat",
            "Widescreen Hooks::Post Malone|Harry Styles|Taylor Swift|Benson Boone" to "Rotation"
        )
    )
)

@Immutable
data class NothingUiState(
    val activeTab: NothingTab = NothingTab.HOME,
    val isFullPlayerOpen: Boolean = false,
    val isAccountPageOpen: Boolean = false,
    val homeFeedFilter: HomeFeedFilter = HomeFeedFilter.ALL,
    val selectedMoodId: String = DEFAULT_MOOD_CHANNELS.first().id,
    val activeMoodLabel: String = DEFAULT_MOOD_CHANNELS.first().label,
    val suggestedPlaylists: List<SuggestedPlaylist> = emptyList(),
    val spotifyCratePlaylists: List<SuggestedPlaylist> = emptyList(),
    val ytmSessionPlaylists: List<SuggestedPlaylist> = emptyList(),
    val vinylPressingPlaylists: List<SuggestedPlaylist> = emptyList(),
    val featuredTracks: List<TrackItem> = emptyList(),
    val moodTracks: List<TrackItem> = emptyList(),
    val isDiscoverLoading: Boolean = true,
    val isMoodRefreshing: Boolean = false,
    val isNeedleRefreshing: Boolean = false,
    val discoverError: String? = null,

    // Universal Collection Stack (Playlists, Albums, Artists)
    val collectionStack: List<CollectionPageState> = emptyList(),

    // Search
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val searchUseSpotify: Boolean = false,
    val searchResults: List<TrackItem> = emptyList(),
    val searchPlaylistsResults: List<SuggestedPlaylist> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val searchNotice: String? = null,
    val searchKeyboardRequestNonce: Int = 0,

    // Spotify & External Sync
    val spotifyProfile: SpotifyProfileState = SpotifyProfileState(),
    val spotifyPlaylists: List<SpotifyPlaylistSummary> = emptyList(),
    val spotifyTopTracks: List<TrackItem> = emptyList(),
    val isSpotifyLoading: Boolean = false,
    val spotifyStatusBanner: String? = null,

    val localImportedTracks: List<TrackItem> = emptyList(),

    // Playback Queue, Sleep Timer & Lyrics
    val queue: List<TrackItem> = emptyList(),
    val currentQueueIndex: Int = -1,
    val userQueuedCount: Int = 0, // songs right after the current one that the listener queued
    val previousTrack: TrackItem? = null, // last song heard before this one
    val shuffleEnabled: Boolean = false,
    val flowShuffle: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val sleepTimerRemainingMinutes: Int? = null, // -1 means End of Track
    val lyrics: List<LyricLine> = emptyList(),
    val isLyricsLoading: Boolean = false,
    val lyricsOffsetMs: Long = 0L,

    // Extended Long-Press Context Menu & Add-to-Playlist Sheets
    val contextMenuTrack: TrackItem? = null,
    val contextMenuPlaylistId: String? = null,
    val addToPlaylistTargetTrack: TrackItem? = null,

    val feedbackMessage: String? = null
) {
    val activeCollectionPage: CollectionPageState?
        get() = collectionStack.lastOrNull()
}
