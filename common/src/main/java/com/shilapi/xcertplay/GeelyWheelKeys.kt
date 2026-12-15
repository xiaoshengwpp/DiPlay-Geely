package com.shilapi.xcertplay

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.geely.lib.oneosapi.input.IInputListener
import com.geely.lib.oneosapi.input.IInputManager
import com.shilapi.xcertplay.network.GeelyCapability
import com.shilapi.xcertplay.orchestration.CarPlayController

/**
 * The upstream private Geely input protocol, gated by hardware/opt-in and live service capability.
 * A subscription belongs to one controller generation and one binding attempt. Stop invalidates it
 * synchronously; all Android/Binder work runs on the main handler, without holding the state lock.
 * Passive learning and Bluetooth AVRCP never take key ownership from the head unit.
 */
internal object GeelyWheelKeys {
    private const val TAG = "DiPlay-GeelyWheel"
    internal const val INPUT_PACKAGE = "com.geely.inputservice"
    internal const val INPUT_CLASS = "com.geely.inputservice.InputService"
    private const val INPUT_DESCRIPTOR = "com.geely.lib.oneosapi.input.IInputManager"
    internal const val RETRY_MILLIS = 3_000L
    private const val MAX_RETRIES = 3

    private val handler = Handler(Looper.getMainLooper())
    private val stateLock = Any()
    private var generation = 0L
    private var active: Session? = null

    private class Session(
        val context: Context,
        val controller: CarPlayController?,
        val generation: Long,
        val observer: ((GeelySteeringKeyEvent) -> Unit)?,
    ) {
        var connection: InputConnection? = null
        var retry: Runnable? = null
        var retryCount = 0
    }

    /** Idempotent for the same controller; a replacement invalidates every old callback immediately. */
    fun start(context: Context, controller: CarPlayController) {
        if (!GeelyInputSettings.enabled(context)) {
            stop()
            return
        }
        val app = context.applicationContext
        synchronized(stateLock) {
            if (active?.controller === controller) return
            replace(app, controller, active?.observer)
        }
    }

    // OneOS allows one listener per package. Switch it to passive learning rather than
    // binding a second listener that could silently displace the active CarPlay owner.
    fun observe(context: Context, observer: (GeelySteeringKeyEvent) -> Unit) {
        if (!GeelyInputSettings.enabled(context)) return
        synchronized(stateLock) { replace(context.applicationContext, active?.controller, observer) }
    }

    fun removeObserver(observer: (GeelySteeringKeyEvent) -> Unit) {
        synchronized(stateLock) {
            val previous = active ?: return
            if (previous.observer === observer) replace(previous.context, previous.controller, null)
        }
    }

    fun refresh() {
        synchronized(stateLock) {
            val previous = active ?: return
            replace(previous.context, previous.controller, previous.observer)
        }
    }

    /** Invalidates queued events/retries before scheduling unregister/unbind. */
    fun stop() {
        synchronized(stateLock) {
            val previous = active ?: return
            replace(previous.context, null, previous.observer)
        }
    }

    // Caller owns stateLock. Invalidate synchronously, then serialize Binder work on main.
    private fun replace(
        context: Context,
        controller: CarPlayController?,
        observer: ((GeelySteeringKeyEvent) -> Unit)?,
    ) {
        generation += 1
        val previous = active
        active = null
        previous?.retry?.let(handler::removeCallbacks)
        previous?.retry = null
        val next = if (controller == null && observer == null) null
            else Session(context, controller, generation, observer)
        active = next
        handler.post {
            previous?.connection?.let(::release)
            next?.let(::bind)
        }
    }

    fun sessionChanged() {
        handler.post {
            val connection = synchronized(stateLock) { active?.connection } ?: return@post
            syncInterception(connection)
        }
    }

    private fun current(session: Session): Boolean = synchronized(stateLock) {
        active === session && generation == session.generation
    }

    private fun current(connection: InputConnection): Boolean = synchronized(stateLock) {
        active === connection.session && generation == connection.session.generation &&
            connection.session.connection === connection
    }

    private fun inputIntent() = Intent().setComponent(ComponentName(INPUT_PACKAGE, INPUT_CLASS))

    private fun bind(session: Session) {
        if (!current(session)) return
        val intent = inputIntent()
        if (!serviceUsable(session.context, intent)) {
            Log.i(TAG, "Geely input service unavailable or inaccessible")
            return
        }
        val connection = InputConnection(session)
        synchronized(stateLock) {
            if (!current(session) || session.connection != null) return
            session.connection = connection
        }
        val result = runCatching {
            session.context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.onFailure { Log.w(TAG, "Geely input bind failed", it) }
        connection.bound = result.getOrDefault(false)
        if (!current(connection)) {
            release(connection)
        } else if (!connection.bound) {
            failed(connection, retry = result.exceptionOrNull() !is SecurityException)
        }
    }

    /** Resolve only this explicit component; do not launch arbitrary services with a matching action. */
    internal fun serviceUsable(context: Context, intent: Intent = inputIntent()): Boolean = runCatching {
        val info = context.packageManager.resolveService(intent, 0)?.serviceInfo
        val permission = info?.permission
        GeelyCapability.inputServiceUsable(
            resolved = info != null && info.packageName == INPUT_PACKAGE && info.name == INPUT_CLASS,
            enabled = info?.enabled == true,
            applicationEnabled = info?.applicationInfo?.enabled == true,
            exported = info?.exported == true,
            permissionGranted = permission.isNullOrBlank() ||
                context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED,
        )
    }.getOrDefault(false)

    private class InputConnection(val session: Session) : ServiceConnection {
        // Lifecycle fields are main-handler owned; subscribed also has command-thread readers.
        var bound = false
        var manager: IInputManager? = null
        var listener: IInputListener? = null
        // Also checked by the command-executor ownership predicate after main-thread dispatch.
        @Volatile var subscribed = false
        var codes = intArrayOf()
        var mappings = emptyMap<Int, SteeringAction>()
        val held = mutableSetOf<Int>()
        var phone: Any? = null
        var presses = SteeringPressFilter()

        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            handler.post { connected(this, service) }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            handler.post { failed(this, retry = true) }
        }
        override fun onBindingDied(name: ComponentName?) {
            handler.post { failed(this, retry = true) }
        }
        override fun onNullBinding(name: ComponentName?) {
            handler.post { failed(this, retry = false) }
        }
    }

    private fun connected(connection: InputConnection, service: IBinder?) {
        if (!current(connection)) {
            release(connection)
            return
        }
        if (connection.manager != null) return // Duplicate callback must not register twice.
        val compatible = runCatching {
            service != null && service.isBinderAlive && service.interfaceDescriptor == INPUT_DESCRIPTOR
        }.getOrDefault(false)
        if (!compatible) {
            Log.w(TAG, "Geely input Binder interface does not match; leaving vendor input untouched")
            failed(connection, retry = false)
            return
        }
        val input = IInputManager.Stub.asInterface(service)
        val listener = object : IInputListener.Stub() {
            override fun onKeyCodeEvent(keyCode: Int, event: Int, softKeyFunction: Int) {
                when (event) {
                    0 -> queueDispatch(connection, keyCode, SteeringGesture.DOWN)
                    1 -> queueDispatch(connection, keyCode, SteeringGesture.UP)
                }
            }
            override fun onShortClick(keyCode: Int, softKeyFunction: Int) {
                queueDispatch(connection, keyCode, SteeringGesture.SHORT)
            }
            override fun onHoldingPressStarted(keyCode: Int, softKeyFunction: Int) = Unit
            override fun onHoldingPressStopped(keyCode: Int, softKeyFunction: Int) = Unit
            override fun onLongPressTriggered(keyCode: Int, softKeyFunction: Int) {
                queueDispatch(connection, keyCode, SteeringGesture.LONG)
            }
            override fun onDoubleClick(keyCode: Int, softKeyFunction: Int) {
                queueDispatch(connection, keyCode, SteeringGesture.DOUBLE)
            }
        }
        connection.manager = input
        connection.listener = listener
        val context = connection.session.context
        val bluetooth = AirPlayPersistence.loadCarBluetoothAudio(context)
        connection.mappings = SteeringProfiles.load(context).filterValues { !bluetooth || it == SteeringAction.SIRI }
        val codes = if (connection.session.observer != null) GeelySteeringKeyCodes.learning.toIntArray()
            else connection.mappings.keys.toIntArray()
        if (codes.isEmpty()) {
            release(connection)
            return
        }
        connection.codes = codes.copyOf()
        val registered = runCatching {
            input.registerListener(listener, connection.session.context.packageName, codes)
        }.onFailure { Log.w(TAG, "Geely input registration failed", it) }
        if (registered.isFailure) {
            failed(connection, retry = registered.exceptionOrNull() !is SecurityException)
        } else if (!current(connection)) {
            release(connection)
        } else {
            connection.subscribed = true
            syncInterception(connection)
            synchronized(stateLock) { connection.session.retryCount = 0 }
            Log.i(TAG, "Geely input registered codes=${codes.joinToString()}")
        }
    }

    private fun failed(connection: InputConnection, retry: Boolean) {
        val wasCurrent = current(connection)
        release(connection)
        if (wasCurrent && retry) scheduleRetry(connection.session)
    }

    private fun release(connection: InputConnection) {
        synchronized(stateLock) {
            if (connection.session.connection === connection) connection.session.connection = null
        }
        connection.subscribed = false
        releaseInterception(connection)
        val listener = connection.listener
        val manager = connection.manager
        connection.listener = null
        connection.manager = null
        if (listener != null && manager != null) runCatching {
            manager.unregisterListener(listener, connection.session.context.packageName)
        }.onFailure { Log.w(TAG, "Geely input unregister failed", it) }
        if (connection.bound) {
            connection.bound = false
            runCatching { connection.session.context.unbindService(connection) }
                .onFailure { Log.w(TAG, "Geely input unbind failed", it) }
        }
    }

    private fun scheduleRetry(session: Session) {
        synchronized(stateLock) {
            if (!current(session) || session.retry != null) return
            // Failed capabilities are not polled forever. Transient failures get 3 s / 6 s / 12 s;
            // a successful registration restores the budget for a later service restart.
            if (session.retryCount >= MAX_RETRIES) {
                Log.w(TAG, "Geely input retry budget exhausted until the next CarPlay connection")
                return
            }
            val delay = RETRY_MILLIS * (1L shl session.retryCount++)
            val retry = Runnable {
                synchronized(stateLock) { session.retry = null }
                if (current(session)) bind(session)
            }
            session.retry = retry
            handler.postDelayed(retry, delay)
        }
    }

    private fun releaseInterception(connection: InputConnection) {
        val manager = connection.manager ?: return
        for (code in connection.held) {
            runCatching { manager.releaseKeyCode(code, connection.session.context.packageName) }
                .onFailure { Log.w(TAG, "Cannot release OneOS key $code", it) }
        }
        connection.held.clear()
        connection.phone = null
        connection.presses = SteeringPressFilter()
    }

    private fun syncInterception(connection: InputConnection) {
        if (!current(connection) || !connection.subscribed) return
        val session = connection.session
        val manager = connection.manager ?: return
        val phone = session.controller?.activeAirPlaySessionToken()
        if (session.observer != null || phone == null || AirPlayPersistence.loadCarBluetoothAudio(session.context)) {
            releaseInterception(connection)
            return
        }
        if (connection.phone === phone) return
        releaseInterception(connection)
        connection.phone = phone
        for (code in connection.codes) {
            if (!current(connection) || session.controller?.activeAirPlaySessionToken() !== phone) {
                releaseInterception(connection)
                return
            }
            val accepted = runCatching { manager.interceptKeyCode(code, session.context.packageName) }
                .onFailure { Log.w(TAG, "Cannot intercept OneOS key $code", it) }.getOrDefault(false)
            if (accepted) connection.held += code
        }
    }

    // Keep a bounded, process-local history. Never retain the event timestamp, phone token,
    // controller, soft-key function, or free-form text from a vendor callback.
    private const val HISTORY_LIMIT = 20
    private enum class Outcome {
        STALE, UNREGISTERED, OBSERVED, NO_SESSION, UNMAPPED, BLUETOOTH, IGNORED,
        DUPLICATE, ACCEPTED, REJECTED,
    }
    private data class Decision(val keyCode: Int, val gesture: SteeringGesture, val outcome: Outcome)
    private val history = java.util.ArrayDeque<Decision>(HISTORY_LIMIT)

    private fun record(code: Int, gesture: SteeringGesture, outcome: Outcome) {
        synchronized(history) {
            if (history.size == HISTORY_LIMIT) history.removeFirst()
            history.addLast(Decision(code, gesture, outcome))
        }
    }

    fun recentEventsSummary(): String {
        val snapshot = synchronized(history) { history.toList() }
        return snapshot.joinToString("\n") { "key=${it.keyCode} gesture=${it.gesture} outcome=${it.outcome}" }
            .ifEmpty { "none" }
    }

    /** Capture phone ownership and event time on Binder, before waiting for the main handler. */
    private fun queueDispatch(connection: InputConnection, keyCode: Int, gesture: SteeringGesture) {
        if (!current(connection)) return record(keyCode, gesture, Outcome.STALE)
        val event = GeelySteeringKeyEvent(keyCode, gesture, SystemClock.elapsedRealtime())
        val token = connection.session.controller?.activeAirPlaySessionToken()
        handler.post { record(keyCode, gesture, dispatch(connection, event, token)) }
    }

    private fun dispatch(connection: InputConnection, event: GeelySteeringKeyEvent, token: Any?): Outcome {
        val keyCode = event.keyCode
        if (!current(connection) || !connection.subscribed || keyCode !in connection.codes) return Outcome.UNREGISTERED
        connection.session.observer?.let {
            it(event)
            return Outcome.OBSERVED
        }
        val controller = connection.session.controller ?: return Outcome.NO_SESSION
        val stillCurrent = {
            current(connection) && connection.subscribed && token != null &&
                controller.activeAirPlaySessionToken() === token
        }
        syncInterception(connection)
        if (token == null) return Outcome.NO_SESSION
        if (!stillCurrent()) return Outcome.STALE
        val action = connection.mappings[keyCode] ?: return Outcome.UNMAPPED
        val accepted = if (action == SteeringAction.SIRI) {
            if (event.gesture != SteeringGesture.LONG) return Outcome.IGNORED
            CarPlayMediaKeys.onExternalSiriKey(controller, stillCurrent)
        } else {
            if (AirPlayPersistence.loadCarBluetoothAudio(connection.session.context)) return Outcome.BLUETOOTH
            if (!connection.presses.accept(event, keyCode in connection.held)) {
                return if (event.gesture == SteeringGesture.SHORT) Outcome.DUPLICATE else Outcome.IGNORED
            }
            CarPlayMediaKeys.onExternalMediaKey(action.media ?: return Outcome.UNMAPPED, controller, stillCurrent)
        }
        // The local handler accepting a command does not imply playback changed on the phone.
        return if (accepted) Outcome.ACCEPTED else Outcome.REJECTED
    }
}
