package com.shilapi.xcertplay

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.shilapi.xcertplay.adb.AdbCapability
import com.shilapi.xcertplay.display.GeelyClusterCapability
import com.shilapi.xcertplay.media.SiriMicrophoneSettings
import com.shilapi.xcertplay.network.GeelyCapability
import com.shilapi.xcertplay.network.GeelyHeadUnit
import com.shilapi.xcertplay.telecom.PhoneAudioRoute

/** No connection attempts, permissions, private identifiers, recordings, or vehicle commands. */
internal object GeelyCapabilityDiagnostics {
    fun report(context: Context): String = buildString {
        val buildMatch = GeelyCapability.matchesObservedKx11A3Build(Build.DISPLAY, Build.VERSION.INCREMENTAL)
        appendLine("KX11-A3 engineering build 2026.12.3 exactMatch=$buildMatch " +
            "supportedAbis=${Build.SUPPORTED_ABIS.joinToString(",")}")
        appendLine("Geely InputService metadata accessible=${GeelyWheelKeys.serviceUsable(context)} " +
            "(no bind attempted by this check); cluster hardware profile=${GeelyClusterCapability.supported()}")
        appendLine("Known upstream input/microphone profile=${GeelyHeadUnit.detected}; " +
            "manual input opt-in=${GeelyInputSettings.manualEnabled(context)}")
        appendLine("Known profile is not confirmation for this vehicle; binding success is reported in session logs.")
        val microphone = SiriMicrophoneSettings.load(context)
        appendLine("Siri microphone preference=$microphone plannedAudioSource=${microphone.audioSource()}; " +
            "actual source and capture errors are recorded in audio diagnostics, without recording contents.")
        val adbEnabled = runCatching {
            when (Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, -1)) {
                0 -> false
                1 -> true
                else -> null
            }
        }.getOrNull()
        appendLine(AdbCapability.snapshot(adbEnabled).report())
        appendLine(PhoneAudioRoute.capabilityReport())
        append("BYD vehicle control, proprietary navigation/cluster protocols and automatic grants remain unavailable in this product.")
    }
}
