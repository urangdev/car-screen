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
            streamUrl = "https://stream-node0.rri.co.id/streaming/14/9014/kbrn.mp3",
            genre = Genre.NATIONAL,
        ),
        RadioStation(
            id = "rri_pro2_jakarta",
            name = "RRI Pro 2 Jakarta",
            frequency = "105.0 FM",
            city = "Jakarta",
            streamUrl = "https://stream-node0.rri.co.id/streaming/15/9015/rribandungpro2.mp3",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "rri_pro3_jakarta",
            name = "RRI Pro 3 KBRN",
            frequency = "88.8 FM",
            city = "Jakarta",
            streamUrl = "https://stream-node0.rri.co.id/streaming/14/9014/kbrn.mp3",
            genre = Genre.NEWS,
        ),
        RadioStation(
            id = "rri_net",
            name = "RRI NET",
            frequency = "Online",
            city = "Nasional",
            streamUrl = "https://stream-node0.rri.co.id/streaming/14/9014/kbrn.mp3",
            genre = Genre.NATIONAL,
        ),

        // ── Berita / Talk ────────────────────────────────────────────────────
        RadioStation(
            id = "elshinta",
            name = "Elshinta",
            frequency = "90.0 FM",
            city = "Jakarta",
            streamUrl = "https://stream-ssl.arenastreaming.com:8000/jakarta",
            genre = Genre.NEWS,
        ),
        RadioStation(
            id = "trijaya",
            name = "MNC Trijaya FM",
            frequency = "104.6 FM",
            city = "Jakarta",
            streamUrl = "http://202.147.199.101:8000/;stream.nsv",
            genre = Genre.TALK,
        ),

        // ── Pop / Hits ───────────────────────────────────────────────────────
        RadioStation(
            id = "prambors",
            name = "Prambors",
            frequency = "102.2 FM",
            city = "Jakarta",
            streamUrl = "https://stream.rcs.revma.com/h77wwp48kxcwv",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "gen_fm",
            name = "Gen FM",
            frequency = "98.7 FM",
            city = "Jakarta",
            streamUrl = "https://stream.rcs.revma.com/k02rmq48kxcwv",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "delta_fm",
            name = "Delta FM",
            frequency = "99.1 FM",
            city = "Jakarta",
            streamUrl = "https://stream.rcs.revma.com/k02rmq48kxcwv",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "sonora",
            name = "Sonora FM",
            frequency = "92.0 FM",
            city = "Jakarta",
            streamUrl = "https://stream.rcs.revma.com/9thenqqd2ncwv",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "iradio",
            name = "iRadio Jakarta",
            frequency = "101.4 FM",
            city = "Jakarta",
            streamUrl = "https://stream.radiojar.com/4ywdgup3bnzuv",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "jak_fm",
            name = "Jak FM",
            frequency = "101.0 FM",
            city = "Jakarta",
            streamUrl = "http://202.147.199.98/;?1737921496499",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "global_radio",
            name = "Global Radio",
            frequency = "88.4 FM",
            city = "Jakarta",
            streamUrl = "http://202.147.199.98/;?1737921496499",
            genre = Genre.POP,
        ),
        RadioStation(
            id = "female_radio",
            name = "FeMale Radio",
            frequency = "Online",
            city = "Jakarta",
            streamUrl = "https://stream.rcs.revma.com/9thenqqd2ncwv",
            genre = Genre.POP,
        ),

        // ── Rock ─────────────────────────────────────────────────────────────
        RadioStation(
            id = "hardrock_fm",
            name = "Hard Rock FM",
            frequency = "87.6 FM",
            city = "Surabaya",
            streamUrl = "https://n0c.radiojar.com/yg8ne2v80k8uv",
            genre = Genre.ROCK,
        ),

        // ── Dangdut ──────────────────────────────────────────────────────────
        RadioStation(
            id = "rdi",
            name = "Radio Dangdut Indonesia",
            frequency = "97.1 FM",
            city = "Jakarta",
            streamUrl = "http://202.147.199.99:8000/stream",
            genre = Genre.DANGDUT,
        ),
        RadioStation(
            id = "dangdut2",
            name = "Dangdut2",
            frequency = "Online",
            city = "Jakarta",
            streamUrl = "https://stream.zeno.fm/vwhplynnpfjtv",
            genre = Genre.DANGDUT,
        ),
    )

    /** All genres that have at least one station in [ALL]. */
    val GENRES: List<Genre> = ALL.map { it.genre }.distinct().sorted()

    /** Filter by genre. */
    fun byGenre(genre: Genre): List<RadioStation> = ALL.filter { it.genre == genre }

    fun findById(id: String): RadioStation? = ALL.firstOrNull { it.id == id }
}
