package dev.caraalink.voice

import dev.caraalink.radio.RadioStation

sealed class VoiceCommand {
    object WakeAckOnly : VoiceCommand()
    object OpenAaAssistant : VoiceCommand()
    object NetflixOpen : VoiceCommand()
    object RadioStop : VoiceCommand()

    data class DisplayAction(val action: VoiceDisplayAction) : VoiceCommand()
    data class MapsNavigate(val destination: String) : VoiceCommand()
    data class RadioPlay(val station: RadioStation?) : VoiceCommand()
    data class MediaAction(val action: VoiceMediaAction) : VoiceCommand()
    data class YoutubeSearch(val query: String, val autoPlayFirst: Boolean) : VoiceCommand()
    data class SpotifyPlay(val query: String) : VoiceCommand()
    data class Unknown(val rawText: String) : VoiceCommand()
}

enum class VoiceDisplayAction {
    OPEN_AA, OPEN_RADIO, OPEN_WEB, OPEN_SPLIT, OPEN_HOME,
    CLOSE_WEB, WEB_BACK, WEB_RELOAD, WEB_FULLSCREEN, WEB_MUTE, WEB_UNMUTE,
    VOLUME_UP, VOLUME_DOWN, VOLUME_MUTE, VOLUME_UNMUTE,
    SPLIT_MODE, SPLIT_WIDE_AA, SPLIT_WIDE_WEB, SPLIT_BALANCED, SWAP_SPLIT,
    EXPAND_MAPS, COOL_MODE_ON, COOL_MODE_OFF,
    SAVE_PARKING, NAVIGATE_PARKING,
    SHOW_HELP,
}

enum class VoiceMediaAction { PLAY, PAUSE, NEXT, PREV }
