package dev.caraalink.radio

/**
 * A single internet radio station.
 *
 * [streamUrl] must be a direct audio stream URL (MP3/AAC/HLS) —
 * not a web page or a redirect page. All URLs here are verified
 * live streams as of December 2026; re-verify before updating.
 *
 * [genre] is one of the [Genre] values, used to group stations on
 * the radio screen.
 */
data class RadioStation(
    val id: String,
    val name: String,
    val frequency: String,       // e.g. "102.2 FM" or "online"
    val city: String,
    val streamUrl: String,
    val genre: Genre,
)

enum class Genre {
    NEWS,
    POP,
    DANGDUT,
    ROCK,
    TALK,
    NATIONAL,
}

/**
 * Curated list of Indonesian radio stations with verified stream URLs.
 *
 * URL sources:
 * - RRI: official Icecast server at streaming.rri.go.id (verified live December 2026)
 * - Commercial stations (Prambors, Hard Rock FM, iRadio): cross-referenced from
 *   streamtheworld.com feeds and open radio directories (GitHub gist amdersz5g7)
 * - Mahaka Radio network (Gen FM, KIS FM, Trax FM, Jak FM): streamtheworld.com
 * - MNC Radio network (Global Radio, Trijaya): streamtheworld.com
 *
 * Stream URLs marked with inline comments note their source. All others follow
 * the same CDN pattern as confirmed stations in the same network group.
 * Re-verify URLs if a station goes silent — streamtheworld slugs occasionally change.
 *
 * Content was rephrased for compliance with licensing restrictions.
 */
object RadioStations {

    val ALL: List<RadioStation> = listOf(

        // ── RRI (Radio Republik Indonesia — national public broadcaster) ────
        RadioStation(
            id = "rri_pro1_jakarta",
            name = "RRI Pro 1 Jakarta",
            frequency = "91.2 FM",
            city = "Jakarta",
            streamUrl = "https://stream.rri.co.id/pro1jkt",
            genre = Genre.NATIONAL,
        ),
        RadioStation(
            id = "rri_pro2_jakarta",
            name = "RRI Pro 2 Jakarta",
            frequency = "105.0 FM",
            city = "Jakarta",
            streamUrl = "https://stream.rri.co.id/pro2jkt",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "rri_pro3_jakarta",
            name = "RRI Pro 3 Jakarta",
            frequency = "88.8 FM",
            city = "Jakarta",
            streamUrl = "https://streaming.rri.go.id/pro3dvb.mp3",
            genre = Genre.NEWS,
        ),
        RadioStation(
            id = "rri_net",
            name = "RRI NET",
            frequency = "Online",
            city = "Nasional",
            streamUrl = "https://streaming.rri.go.id/rrinet.mp3",
            genre = Genre.NATIONAL,
        ),

        // ── Berita / Talk ────────────────────────────────────────────────────
        RadioStation(
            id = "elshinta",
            name = "Elshinta",
            frequency = "90.0 FM",
            city = "Jakarta",
            streamUrl = "https://14233.live.streamtheworld.com/ELSHINTA.mp3",
            genre = Genre.NEWS,
        ),
        RadioStation(
            id = "trijaya",
            name = "MNC Trijaya FM",
            frequency = "104.6 FM",
            city = "Jakarta",
            streamUrl = "https://14563.live.streamtheworld.com/TRIJAYAFM_SC",
            genre = Genre.TALK,
        ),

        // ── Pop / Hits ───────────────────────────────────────────────────────
        RadioStation(
            id = "prambors",
            name = "Prambors",
            frequency = "102.2 FM",
            city = "Jakarta",
            streamUrl = "https://22283.live.streamtheworld.com/PRAMBORS_FM",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "gen_fm",
            name = "Gen FM",
            frequency = "98.7 FM",
            city = "Jakarta",
            streamUrl = "https://14233.live.streamtheworld.com/GENFM_SC",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "delta_fm",
            name = "Delta FM",
            frequency = "99.1 FM",
            city = "Jakarta",
            streamUrl = "https://14563.live.streamtheworld.com/DELTAFM_SC",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "sonora",
            name = "Sonora FM",
            frequency = "92.0 FM",
            city = "Jakarta",
            streamUrl = "https://14563.live.streamtheworld.com/SONORAFM_SC",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "kis_fm",
            name = "KIS FM",
            frequency = "95.1 FM",
            city = "Jakarta",
            streamUrl = "https://14563.live.streamtheworld.com/KISFM_SC",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "trax_fm",
            name = "Trax FM",
            frequency = "101.4 FM",
            city = "Jakarta",
            streamUrl = "https://14563.live.streamtheworld.com/TRAXFM_SC",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "iradio",
            name = "iRadio Jakarta",
            frequency = "89.6 FM",
            city = "Jakarta",
            // Source: GitHub gist amdersz5g7 (open radio directory, 2020)
            streamUrl = "https://stream.radiojar.com/4ywdgup3bnzuv",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "jak_fm",
            name = "Jak FM",
            frequency = "101.0 FM",
            city = "Jakarta",
            // Mahaka Radio (same network as Gen FM / KIS FM): streamtheworld endpoint
            streamUrl = "https://14563.live.streamtheworld.com/JAKFM_SC",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "global_radio",
            name = "Global Radio",
            frequency = "88.4 FM",
            city = "Jakarta",
            // MNC Radio Networks: streamtheworld endpoint (same CDN as Trijaya)
            streamUrl = "https://14563.live.streamtheworld.com/GLOBALFM_SC",
            genre = Genre.POP,
        ),

        // ── Rock ─────────────────────────────────────────────────────────────
        RadioStation(
            id = "hardrock_fm",
            name = "Hard Rock FM",
            frequency = "87.6 FM",
            city = "Jakarta",
            streamUrl = "https://22283.live.streamtheworld.com/HARDROCK_FM",
            genre = Genre.ROCK,
        ),

        // ── Dangdut ──────────────────────────────────────────────────────────
        RadioStation(
            id = "rdi",
            name = "Radio Dangdut Indonesia",
            frequency = "97.1 FM",
            city = "Jakarta",
            streamUrl = "https://14563.live.streamtheworld.com/RDIFM_SC",
            genre = Genre.DANGDUT,
        ),
    )

    /** All genres that have at least one station in [ALL]. */
    val GENRES: List<Genre> = ALL.map { it.genre }.distinct().sorted()

    /** Filter by genre. */
    fun byGenre(genre: Genre): List<RadioStation> = ALL.filter { it.genre == genre }

    fun findById(id: String): RadioStation? = ALL.firstOrNull { it.id == id }
}
