package dev.caraalink.voice

import dev.caraalink.radio.RadioStation
import dev.caraalink.radio.RadioStations
import java.util.Locale

/**
 * Parses Indonesian speech transcripts into [VoiceCommand].
 * Ported from APK VoiceCommandParser.kt — same normalization, same wake-word stripping,
 * same Levenshtein fuzzy matching for radio stations.
 */
object VoiceCommandParser {

    private val FILLER_WORDS = setOf(
        "tolong", "tolongin", "coba", "dong", "ya", "deh", "nih", "sekarang",
        "mohon", "silakan", "bisa", "yaa", "kak", "bro",
    )

    private val WAKE_PREFIXES = listOf(
        "hallo karbit", "halo karbit", "hello karbit", "hello carbit", "halo carbit",
        "hallo carbit", "hai karbit", "hey karbit", "ok karbit", "oke karbit",
        "halo karbid", "halo karvit", "halo garbit", "halo carpet", "hallo carpet", "karbit",
    )

    private val WORD_ALIASES = mapOf(
        "you tube" to "youtube", "yu tube" to "youtube", "yutub" to "youtube",
        "yutup" to "youtube", "utube" to "youtube",
        "net flix" to "netflix", "netflik" to "netflix",
        "spotifi" to "spotify", "spotifai" to "spotify", "spotyfy" to "spotify", "spoti fy" to "spotify",
        "google maps" to "maps", "google map" to "maps", "g maps" to "maps", "gmaps" to "maps", "g map" to "maps",
        "televisi" to "tv", "tivi" to "tv",
        "full screen" to "fullscreen", "layar penuh" to "fullscreen",
        "gede in" to "perbesar", "gedein" to "perbesar", "besarin" to "perbesar", "besarkan" to "perbesar",
        "kembali ke split" to "mode split", "kembali split" to "mode split",
        "google assistant" to "asisten", "ok google" to "asisten", "oke google" to "asisten",
    )

    private val TOKEN_ALIASES = mapOf(
        "sebelumnya" to "prev", "previous" to "prev", "kembali" to "prev", "sebelum" to "prev", "mundur" to "prev",
        "berikutnya" to "next", "berikut" to "next", "lanjut" to "next", "lanjutkan" to "next", "skip" to "next",
        "paused" to "pause", "jeda" to "pause", "berhenti" to "pause", "stop" to "pause", "hentikan" to "pause",
        "bukain" to "buka", "bukakan" to "buka", "tampilkan" to "buka", "open" to "buka",
        "cariin" to "cari", "carikan" to "cari", "search" to "cari", "searching" to "cari",
        "puterin" to "putar", "putarkan" to "putar", "mainkan" to "putar", "play" to "putar",
        "stel" to "putar", "setel" to "putar", "puter" to "putar",
        "tutupin" to "tutup", "tutupkan" to "tutup", "close" to "tutup", "keluar" to "tutup",
        "matikan" to "tutup", "hentikan" to "tutup",
        "anterin" to "arahkan", "antarkan" to "arahkan", "navigasi" to "arahkan",
        "navigate" to "arahkan", "rute" to "arahkan",
        "yt" to "youtube", "map" to "maps", "peta" to "maps",
    )

    fun normalizeTranscript(raw: String): String {
        var s = raw.lowercase(Locale("id", "ID"))
        s = s.replace(Regex("[^\\p{L}\\p{Nd}\\s.-]"), " ")
        s = s.replace(Regex("\\s+"), " ").trim()
        for ((from, to) in WORD_ALIASES) {
            s = s.replace(Regex("\\b${Regex.escape(from)}\\b"), to)
        }
        val tokens = s.split(' ').filter { it.isNotBlank() && it !in FILLER_WORDS }
            .map { TOKEN_ALIASES[it] ?: it }
        return tokens.joinToString(" ").trim()
    }

    private fun stripLeadingWakeWord(normalized: String): String {
        for (prefix in WAKE_PREFIXES) {
            if (normalized == prefix) return ""
            if (normalized.startsWith("$prefix ")) return normalized.removePrefix("$prefix ").trim()
        }
        return normalized
    }

    fun parseBest(hypotheses: List<String>, stations: List<RadioStation> = RadioStations.ALL): VoiceCommand {
        val cleaned = hypotheses.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return VoiceCommand.Unknown("")
        for (h in cleaned) {
            val cmd = parse(h, stations)
            if (cmd !is VoiceCommand.Unknown) return cmd
        }
        return VoiceCommand.Unknown(cleaned.first())
    }

    fun parse(rawText: String, stations: List<RadioStation> = RadioStations.ALL): VoiceCommand {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return VoiceCommand.Unknown("")
        val normalized = normalizeTranscript(trimmed)
        if (normalized.isEmpty()) return VoiceCommand.Unknown(trimmed)
        val stripped = stripLeadingWakeWord(normalized)
        if (stripped.isEmpty()) return VoiceCommand.WakeAckOnly

        parseDisplayCommand(stripped)?.let { return it }
        if (isAssistantTrigger(stripped)) return VoiceCommand.OpenAaAssistant
        parseMapsCommand(stripped)?.let { return it }
        parseRadioCommand(stripped, stations)?.let { return it }

        if (stripped in setOf("buka netflix", "putar netflix", "netflix")) return VoiceCommand.NetflixOpen

        parseSpotifyCommand(stripped)?.let { return it }
        parseYoutubeCommand(stripped)?.let { return it }
        parseMediaControl(stripped)?.let { return it }

        // last-resort fuzzy match
        val bare = stripped.removePrefix("buka ").removePrefix("putar ").trim()
        matchRadioStation(bare, stations)?.let { return VoiceCommand.RadioPlay(it) }

        return VoiceCommand.Unknown(trimmed)
    }

    // ── Display commands ──────────────────────────────────────────────────────

    private fun parseDisplayCommand(text: String): VoiceCommand.DisplayAction? {
        val action = when (text) {
            "android auto", "buka android auto", "buka aa", "aa" -> VoiceDisplayAction.OPEN_AA
            "radio", "buka radio" -> VoiceDisplayAction.OPEN_RADIO
            "youtube", "buka youtube" -> VoiceDisplayAction.OPEN_WEB
            "split", "mode split", "split layar", "bagi dua" -> VoiceDisplayAction.SPLIT_MODE
            "home", "buka home", "menu utama", "buka menu" -> VoiceDisplayAction.OPEN_HOME
            "tutup youtube", "tutup video", "tutup web" -> VoiceDisplayAction.CLOSE_WEB
            "web prev", "halaman prev", "kembali halaman" -> VoiceDisplayAction.WEB_BACK
            "refresh", "segarkan", "reload", "muat ulang", "refresh halaman" -> VoiceDisplayAction.WEB_RELOAD
            "fullscreen", "buka fullscreen" -> VoiceDisplayAction.WEB_FULLSCREEN
            "mute video", "bisukan video", "senyap video", "tutup suara video" -> VoiceDisplayAction.WEB_MUTE
            "unmute video", "buka suara video", "nyalakan suara video" -> VoiceDisplayAction.WEB_UNMUTE
            "volume naik", "volume atas", "naikkan volume", "tambah volume",
            "perbesar volume", "perbesar suara", "kerasin suara" -> VoiceDisplayAction.VOLUME_UP
            "volume turun", "volume bawah", "turunkan volume", "kecilkan volume",
            "perkecil volume", "perkecil suara", "kecilkan suara", "kurangi volume",
            "pelankan suara", "turunin volume" -> VoiceDisplayAction.VOLUME_DOWN
            "mute", "senyap", "senyapkan", "bisukan", "bisukan suara" -> VoiceDisplayAction.VOLUME_MUTE
            "unmute", "aktifkan suara", "nyalakan suara", "hidupkan suara" -> VoiceDisplayAction.VOLUME_UNMUTE
            "perlebar aa", "aa lebar" -> VoiceDisplayAction.SPLIT_WIDE_AA
            "perlebar youtube", "perlebar video", "youtube lebar", "video lebar",
            "perbesar youtube", "perbesar video" -> VoiceDisplayAction.SPLIT_WIDE_WEB
            "setengah setengah", "split seimbang", "layar seimbang", "mode normal" -> VoiceDisplayAction.SPLIT_BALANCED
            "tukar split", "tukar layar", "tukar posisi", "tukar posisi split",
            "geser split", "pindah kanan", "pindah kiri" -> VoiceDisplayAction.SWAP_SPLIT
            "perbesar maps", "maps fullscreen", "maps penuh", "maps lebar",
            "perlebar maps" -> VoiceDisplayAction.EXPAND_MAPS
            "mode dingin", "mode adem", "hidupkan mode dingin", "aktifkan mode dingin",
            "nyalakan mode dingin", "buka mode dingin" -> VoiceDisplayAction.COOL_MODE_ON
            "tutup mode dingin", "tutup mode adem", "nonaktifkan mode dingin" -> VoiceDisplayAction.COOL_MODE_OFF
            "simpan parkir", "simpan lokasi parkir", "ingat parkir",
            "ingat lokasi parkir", "catat parkir", "tandai parkir" -> VoiceDisplayAction.SAVE_PARKING
            "cari mobil saya", "dimana mobil saya", "lokasi parkir",
            "cari lokasi parkir", "ke tempat parkir", "arahkan ke parkir" -> VoiceDisplayAction.NAVIGATE_PARKING
            "bantuan", "bantuan suara", "daftar perintah", "perintah suara",
            "bisa apa saja" -> VoiceDisplayAction.SHOW_HELP
            else -> null
        }
        return action?.let { VoiceCommand.DisplayAction(it) }
    }

    private fun isAssistantTrigger(text: String) =
        text in setOf("asisten", "buka asisten", "panggil asisten", "assistant")

    // ── Maps ──────────────────────────────────────────────────────────────────

    private fun parseMapsCommand(text: String): VoiceCommand.MapsNavigate? {
        val prefixes = listOf(
            "maps arahan ke ", "maps arahkan ke ", "maps ke ", "maps cari ",
            "buka maps ke ", "arahkan maps ke ", "arahkan ke ", "pergi ke ",
            "jalan ke ", "cari alamat ", "cari lokasi ", "alamat ",
        )
        for (p in prefixes) {
            if (text.startsWith(p)) {
                val dest = text.removePrefix(p).trim()
                if (dest.isNotEmpty()) return VoiceCommand.MapsNavigate(dest)
            }
        }
        Regex("^(?:cari|buka)\\s+(.+?)\\s+di\\s+maps$").find(text)?.let {
            val dest = it.groupValues[1].trim()
            if (dest.isNotEmpty()) return VoiceCommand.MapsNavigate(dest)
        }
        if (text.startsWith("arahkan ") && text.length > 8) {
            val dest = text.removePrefix("arahkan ").removePrefix("ke ").trim()
            if (dest.isNotEmpty() && dest != "maps") return VoiceCommand.MapsNavigate(dest)
        }
        return null
    }

    // ── Radio ─────────────────────────────────────────────────────────────────

    private fun parseRadioCommand(text: String, stations: List<RadioStation>): VoiceCommand? {
        if (text in setOf("radio", "buka radio")) return VoiceCommand.DisplayAction(VoiceDisplayAction.OPEN_RADIO)
        if (text in setOf("hentikan radio", "stop radio", "tutup radio", "matikan radio"))
            return VoiceCommand.RadioStop
        if (text in setOf("radio next", "ganti radio", "ganti stasiun", "stasiun next"))
            return VoiceCommand.MediaAction(VoiceMediaAction.NEXT)
        val radioPrefixes = listOf("putar radio ", "buka radio ", "radio ", "dengarkan radio ")
        for (p in radioPrefixes) {
            if (text.startsWith(p)) {
                val query = text.removePrefix(p).trim()
                val station = matchRadioStation(query, stations)
                if (station != null) return VoiceCommand.RadioPlay(station)
            }
        }
        return null
    }

    fun matchRadioStation(query: String, stations: List<RadioStation>): RadioStation? {
        if (query.isEmpty() || stations.isEmpty()) return null
        val q = query.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
        var best: RadioStation? = null
        var bestScore = 0.0
        for (station in stations) {
            val name = station.name.lowercase(Locale.ROOT).trim()
            val score = maxOf(
                similarity(q, name),
                if (name.contains(q) && q.length >= 3) 0.9 else 0.0,
                if (q.contains(name) && name.length >= 3) 0.88 else 0.0,
            )
            if (score > bestScore) { bestScore = score; best = station }
        }
        return if (bestScore >= 0.65) best else null
    }

    // ── YouTube ───────────────────────────────────────────────────────────────

    private fun parseYoutubeCommand(text: String): VoiceCommand.YoutubeSearch? {
        if (text == "youtube" || text == "buka youtube") return VoiceCommand.YoutubeSearch("", false)
        Regex("^(putar|cari|buka)\\s+(.+?)\\s+di\\s+youtube$").find(text)?.let {
            return VoiceCommand.YoutubeSearch(cleanQuery(it.groupValues[2]), it.groupValues[1] == "putar")
        }
        val ytPrefixes = listOf(
            "youtube putar " to true, "buka youtube putar " to true,
            "youtube cari " to false, "cari di youtube " to false,
            "putar di youtube " to true, "youtube " to true, "buka youtube " to false,
        )
        for ((p, autoPlay) in ytPrefixes) {
            if (text.startsWith(p)) {
                val q = cleanQuery(text.removePrefix(p))
                if (q.isNotEmpty()) return VoiceCommand.YoutubeSearch(q, autoPlay)
            }
        }
        if (text.startsWith("cari ")) {
            val q = cleanQuery(text.removePrefix("cari "))
            if (q.isNotEmpty()) return VoiceCommand.YoutubeSearch(q, false)
        }
        return null
    }

    private fun cleanQuery(raw: String): String {
        var s = raw.trim()
        for (prefix in listOf("lagu ", "video ", "musik ", "klip ", "tentang ")) {
            if (s.startsWith(prefix) && s.length > prefix.length) s = s.removePrefix(prefix).trim()
        }
        return s
    }

    // ── Spotify ───────────────────────────────────────────────────────────────

    private fun parseSpotifyCommand(text: String): VoiceCommand.SpotifyPlay? {
        if (text in setOf("spotify", "buka spotify", "putar spotify")) return VoiceCommand.SpotifyPlay("")
        Regex("^(?:putar|cari|buka|dengar|dengarkan)\\s+(.+?)\\s+di\\s+spotify$").find(text)?.let {
            return VoiceCommand.SpotifyPlay(cleanQuery(it.groupValues[1]))
        }
        for (p in listOf("spotify putar ", "buka spotify putar ", "spotify cari ",
            "cari di spotify ", "putar di spotify ", "buka spotify ", "putar spotify ", "spotify ")) {
            if (text.startsWith(p)) return VoiceCommand.SpotifyPlay(cleanQuery(text.removePrefix(p)))
        }
        return null
    }

    // ── Media control ─────────────────────────────────────────────────────────

    private fun parseMediaControl(text: String): VoiceCommand.MediaAction? {
        val action = when (text) {
            "putar", "putar lagu", "putar video" -> VoiceMediaAction.PLAY
            "pause", "pause lagu", "pause video" -> VoiceMediaAction.PAUSE
            "prev", "lagu prev", "video prev" -> VoiceMediaAction.PREV
            "next", "lagu next", "video next", "ganti lagu" -> VoiceMediaAction.NEXT
            else -> null
        }
        return action?.let { VoiceCommand.MediaAction(it) }
    }

    // ── Fuzzy helpers ─────────────────────────────────────────────────────────

    private fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val max = maxOf(a.length, b.length)
        if (max == 0) return 1.0
        return 1.0 - levenshtein(a, b).toDouble() / max
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]; dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev
                        else minOf(prev, dp[j - 1], dp[j]) + 1
                prev = temp
            }
        }
        return dp[b.length]
    }
}
