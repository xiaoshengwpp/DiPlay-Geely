"""Source-only Siri/input contracts. These do not replace the Android/Robolectric suites."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SHARED = ROOT / 'shared/src/main/java/com/shilapi/xcertplay'
COMMON = ROOT / 'common/src/main/java/com/shilapi/xcertplay'

class SiriMediaSourceContractTest(unittest.TestCase):
    def test_siri_choice_is_persisted_separately_and_bad_values_fall_back(self):
        text = (SHARED / 'media/SiriMicrophoneSettings.kt').read_text()
        self.assertIn('AUTO, STANDARD, COMPATIBLE', text)
        self.assertIn('"diplay_siri_microphone"', text)
        self.assertIn('.putString(SOURCE, source.name).apply()', text)
        self.assertIn('getOrDefault(SiriMicrophoneSource.AUTO)', text)
        self.assertNotIn('GeelyInput', text)
        self.assertNotIn('GeelyVendorPolicy', text)

    def test_auto_uses_only_the_narrow_hardware_detector(self):
        text = (SHARED / 'media/SiriMicrophoneSettings.kt').read_text()
        self.assertIn('knownHardware: Boolean = GeelyHeadUnit.detected', text)
        self.assertIn('AUTO -> if (knownHardware) MediaRecorder.AudioSource.VOICE_COMMUNICATION', text)
        self.assertIn('else MediaRecorder.AudioSource.VOICE_RECOGNITION', text)
        self.assertIn('STANDARD -> MediaRecorder.AudioSource.VOICE_RECOGNITION', text)
        self.assertIn('COMPATIBLE -> MediaRecorder.AudioSource.VOICE_COMMUNICATION', text)

    def test_non_siri_sources_keep_upstream_policy(self):
        text = (SHARED / 'media/MicrophoneUplink.kt').read_text()
        policy = text.split('internal fun microphoneAudioSource(', 1)[1]
        self.assertIn('audioType == "telephony" -> telephonyMicrophoneSource(speakerphoneCall, carPhoneState, knownHardware)', policy)
        self.assertIn('carPhoneState && !geelyHeadUnit -> MediaRecorder.AudioSource.VOICE_RECOGNITION', text)
        self.assertIn('speakerphoneCall -> MediaRecorder.AudioSource.MIC', text)
        self.assertIn('else -> MediaRecorder.AudioSource.VOICE_COMMUNICATION', text)
        self.assertIn('audioType == "speechrecognition" -> siriSource.audioSource(knownHardware)', policy)
        self.assertIn('else -> MediaRecorder.AudioSource.MIC', policy)
        self.assertNotIn('GeelyVendorPolicy', policy)

    def test_selected_source_diagnostics_and_creation_fallback_are_kept(self):
        text = (SHARED / 'media/MicrophoneUplink.kt').read_text()
        self.assertLess(text.index('stats.useSource(source)'), text.index('AudioRecord.getMinBufferSize('))
        self.assertIn('!speakerphoneCall && (config.audioType != "speechrecognition" || siriMicrophoneSource == SiriMicrophoneSource.AUTO)', text)
        self.assertIn('MediaRecorder.AudioSource.VOICE_COMMUNICATION.takeIf { source == MediaRecorder.AudioSource.VOICE_RECOGNITION }', ' '.join(text.split()))
        attempts = text.split('listOfNotNull(preferred, source, fallback).distinct().firstNotNullOfOrNull', 1)[1]
        self.assertLess(attempts.index('stats.useSource(candidate)'),
                        attempts.index('createRecorder(candidate, channelMask, bufferSize)'))

    def test_capture_reads_the_saved_siri_choice_at_stream_creation(self):
        text = (SHARED / 'media/AndroidMediaSink.kt').read_text()
        self.assertIn('siriMicrophoneSource = appContext?.let(SiriMicrophoneSettings::load)', text)

    def test_all_media_routes_share_call_session_and_avrcp_guards(self):
        text = (COMMON / 'CarPlayMediaKeys.kt').read_text()
        send = text.split('    private fun send(', 1)[1].split('    internal fun onForegroundMediaKey', 1)[0]
        for guard in ('active !== expectedController', '!stillCurrent()', 'active.activeAirPlaySessionToken() ?: return rejected("no-session")',
                      'inCall(context) || AirPlayPersistence.loadCarBluetoothAudio(context)', 'mediaDispatch.shouldSend('):
            self.assertLess(send.index(guard), send.index('active.sendMediaButton(index, token)'))
        for route in ('FOREGROUND', 'MEDIA_SESSION', 'MEDIA_CONTROLLER', 'GEELY_PRIVATE'):
            self.assertIn('CarPlayMediaInputRoute.' + route, text)
        self.assertIn('if (sent) mediaDispatch.record(', text)
        self.assertIn('const val ECHO_WINDOW_MILLIS = 150L', text)

    def test_standard_foreground_keys_are_not_gated_by_vendor_policy(self):
        text = (COMMON / 'CarPlayHostActivity.kt').read_text()
        dispatch = text.split('override fun dispatchKeyEvent(event: KeyEvent)', 1)[1].split('private fun requestLegacySiri', 1)[0]
        self.assertNotIn('GeelyVendorPolicy.foregroundMediaKeys', dispatch)
        self.assertIn('foregroundMediaKeys.consumeContinuation(event)', dispatch)
        self.assertIn('sessionActive = activeAirPlaySession != null', dispatch)
        self.assertIn('inCall = inCall(this)', dispatch)
        self.assertIn('bluetoothAudio = AirPlayPersistence.loadCarBluetoothAudio(this)', dispatch)
        self.assertIn('CarPlayMediaKeys.onForegroundMediaKey(mediaPress, controller)', dispatch)

    def test_legacy_siri_cannot_escape_session_or_call_guards(self):
        text = (COMMON / 'CarPlayHostActivity.kt').read_text()
        self.assertIn('val siriSession = activeAirPlaySession ?: return super.dispatchKeyEvent(event)', text)
        self.assertIn('if (inCall(this)) return super.dispatchKeyEvent(event)', text)
        self.assertIn('legacySiriPresses[physicalKey] = siriController to siriSession', text)
        body = text.split('private fun requestLegacySiri(', 1)[1].split('override fun onWindowFocusChanged', 1)[0]
        self.assertIn('controller !== expectedController || activeAirPlaySession !== expectedSession || inCall(this)', body)

    def test_byd_voice_pair_cannot_capture_disabled_geely_or_standard_voice_sources(self):
        text = (COMMON / 'CarPlayHostActivity.kt').read_text()
        body = text.split('private fun requestLegacySiri(', 1)[1].split('override fun onWindowFocusChanged', 1)[0]
        self.assertIn('if (GeelyVendorPolicy.bydAdb && keyCode != KeyEvent.KEYCODE_VOICE_ASSIST)', body)
        self.assertIn('val token = expectedController.activeAirPlaySessionToken() ?: return', body)
        self.assertIn('sendGenericKey(android.os.SystemClock.uptimeMillis(), token)', body)
        self.assertIn('else expectedController.requestSiri()', body)
        text = (COMMON / 'WheelKeyService.kt').read_text()
        self.assertIn('fun siriLongPressOnly(context: Context): Boolean = GeelyVendorPolicy.bydAdb &&', text)
        setter = text.split('fun setSiriLongPressOnly(', 1)[1].split('fun setSiriKey(', 1)[0]
        self.assertLess(setter.index('if (!GeelyVendorPolicy.bydAdb) return'), setter.index('prefs(context).edit()'))

    def test_voice_pair_records_only_successful_requests_in_the_same_session(self):
        text = (COMMON / 'WheelKeyService.kt').read_text().split('class VoiceKeyPair {', 1)[1]
        body = text.split('/** Settings for the wheel', 1)[0]
        self.assertIn('if (session?.get() !== owner)', body)
        self.assertIn('carPlayKeyMillis = null', body)
        self.assertIn('genericKeyMillis = null', body)
        self.assertLess(body.index('if (!send()) return false'), body.index('if (carPlay) carPlayKeyMillis = now'))

    def test_byd_voice_hold_cleanup_keeps_only_owned_releases_until_unbind(self):
        text = (COMMON / 'WheelKeyService.kt').read_text()
        for method, end in [('override fun onUnbind(', 'override fun onDestroy('),
                            ('override fun onDestroy(', 'override fun onAccessibilityEvent(')]:
            self.assertIn('carPlayVoicePresses.clear()', text.split(method, 1)[1].split(end, 1)[0])
        interrupt = text.split('override fun onInterrupt()', 1)[1].split('override fun onKeyEvent(', 1)[0]
        self.assertIn('carPlayVoicePresses.values.forEach { it.owner = null }', interrupt)
        event = text.split('override fun onKeyEvent(', 1)[1].split('private fun navigationKey(', 1)[0]
        self.assertLess(event.index('if (!GeelyVendorPolicy.bydAdb) return false'), event.index('carPlayVoicePresses['))
        self.assertIn('carPlayVoicePresses[physicalKey]?.downTime != event.downTime', event)
        eligibility = text.split('private fun refreshEligibility()', 1)[1].split('private fun siriPress(', 1)[0]
        self.assertIn('press.owner = null', eligibility)

    def test_private_siri_rejects_retired_session_and_calls(self):
        text = (COMMON / 'CarPlayMediaKeys.kt').read_text()
        body = text.split('internal fun onExternalSiriKey(', 1)[1].split('    private val callback', 1)[0]
        for guard in ('active !== expectedController', 'active.activeAirPlaySessionToken() ?: return false', '!stillCurrent()', 'inCall(context)'):
            self.assertLess(body.index(guard), body.index('active.requestSiri(token)'))
        self.assertNotIn('loadCarBluetoothAudio', body)
        self.assertIn('controller === active && stillCurrent() && !inCall(context)', body)

    def test_controller_revalidates_session_token_and_owner_inside_command_queue(self):
        text = (SHARED / 'orchestration/CarPlayController.kt').read_text()
        body = text.split('private fun enqueueWheelCommand(', 1)[1].split('    override fun close()', 1)[0]
        self.assertIn('expectedToken != null && token !== expectedToken', body)
        queued = body.split('touchExecutor.execute {', 1)[1]
        for guard in ('executionAllowed', '!closed', '!session.isClosed', 'activeSession === session',
                      'session.mainScreenSessionToken() === token'):
            self.assertLess(queued.index(guard), queued.index('command(session)'))

if __name__ == '__main__':
    unittest.main()
