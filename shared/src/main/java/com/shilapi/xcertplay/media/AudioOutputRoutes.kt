package com.shilapi.xcertplay.media

/** Only media and navigation are user-selectable. Keep telephony on the system call route. */
data class AudioOutputRoutes(
    val media: AudioOutputDevice? = null,
    val navigation: AudioOutputDevice? = null,
) {
    internal fun device(channel: AudioChannel): AudioOutputDevice? = when (channel) {
        AudioChannel.MEDIA -> media
        AudioChannel.NAVIGATION -> navigation
        AudioChannel.PHONE, AudioChannel.ASSISTANT -> null
    }
}
