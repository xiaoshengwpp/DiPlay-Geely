package com.shilapi.xcertplay

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.shilapi.xcertplay.adb.AdbCapability
import com.shilapi.xcertplay.media.SiriMicrophoneSettings
import com.shilapi.xcertplay.network.GeelyCapability
import com.shilapi.xcertplay.telecom.PhoneAudioRoute

/** No connection attempts, permissions, private identifiers, recordings, or vehicle commands. */
internal object GeelyCapabilityDiagnostics {
    fun report(context: Context): String = buildString {
        val buildMatch = GeelyCapability.matchesObservedKx11A3Build(Build.DISPLAY, Build.VERSION.INCREMENTAL)
        appendLine("KX11-A3 engineering build 2026.12.3 exactMatch=$buildMatch " +
            "a3Profile=${GeelyCapability.isKx11A3(Build.MODEL, Build.DISPLAY, Build.VERSION.INCREMENTAL)} " +
            "supportedAbis=${Build.SUPPORTED_ABIS.joinToString(",")}")
        appendLine("KX11 hardware ID match=${GeelyCapability.isKx11(Build.PRODUCT, Build.MODEL)}; " +
            "steering enabled=${GeelyInputSettings.enabled(context)}")
        appendLine("Geely InputService metadata accessible=${GeelyWheelKeys.serviceUsable(context)} " +
            "(no bind attempted; metadata does not confirm key delivery)")
        appendLine("Recent steering decisions (oldest first, local handling only):")
        appendLine(GeelyWheelKeys.recentEventsSummary())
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
        append(GeelyVehiclePropertyReader.diagnosticSummary())
    }
}
