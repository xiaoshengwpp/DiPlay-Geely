// Adapted from carlito's PropertyReader, ProjectionVehicleReader and EcarxHotspotReader
// in tianwenbro/DiPlay-GeeLy (GPL-3.0). No separate bridge process or vehicle writes.
package com.shilapi.xcertplay

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.shilapi.xcertplay.host.R
import dalvik.system.PathClassLoader
import java.io.Closeable
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import org.json.JSONObject

internal data class Kx11Sensor(
    val field: String, val id: Int, val scale: Double, val offset: Double, val unit: String,
) {
    fun decode(raw: Double): ProjectionVehicleValue? {
        // Preserve actual zero, including stopped speed and freezing temperatures.
        if (!raw.isFinite() || (raw != 0.0 && abs(raw) < 1e-20) || raw == 255.0 || raw == 65535.0) return null
        val number = raw * scale + offset
        return if (number.isFinite()) ProjectionVehicleValue(number, unit) else null
    }

    companion object {
        fun parse(json: String): List<Kx11Sensor> {
            val root = JSONObject(json)
            require(root.getInt("schema") == 1)
            val rows = root.getJSONArray("bindings")
            return List(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                require(row.getString("kind") == "sensor" && row.getString("encoding") == "LINEAR")
                Kx11Sensor(row.getString("field"), row.getInt("propertyId"), row.getDouble("scale"),
                    row.getDouble("offset"), row.getString("unit"))
            }
        }
    }
}

/** Per subscriber so a late joiner never misses its first sample. Worker thread only. */
internal class Kx11FrameDispatch {
    private var last: ProjectionVehicleFrame? = null
    private var lastStage: String? = null

    fun shouldSend(frame: ProjectionVehicleFrame, stage: String): Boolean {
        val previous = last
        if (previous != null && frame.sampledAt - previous.sampledAt in 0L until 2_000L &&
            lastStage == stage && previous.values == frame.values) return false
        last = frame
        lastStage = stage
        return true
    }
}

/** A subscription. UI and projection listeners share one worker and one set of SDK registrations. */
internal class GeelyVehiclePropertyReader(context: Context, private val onFrame: (ProjectionVehicleFrame) -> Unit) : Closeable {
    @Volatile private var closed = false
    private val dispatch = Kx11FrameDispatch()
    private val poller = synchronized(lock) {
        (current ?: Poller(context.applicationContext).also { current = it }).also { it.listeners += this }
    }
    val stage: String get() = if (closed) "STOPPED" else poller.snapshot.stage

    override fun close() = synchronized(lock) {
        if (closed) return
        closed = true
        poller.listeners -= this
        if (poller.listeners.isEmpty()) {
            current = null
            poller.close()
        }
    }

    companion object {
        private val lock = Any()
        private var current: Poller? = null

        // Diagnostics never start a vendor session or block the UI on a sensor call.
        fun diagnosticSummary(): String {
            val snapshot = synchronized(lock) { current?.snapshot }
                ?: return "KX11 STOPPED car=idle car_function=idle sensor_manager=idle"
            val readings = snapshot.frame.values.keys.mapNotNull { field ->
                snapshot.frame.value(field)?.let { "$field=${it.number} ${it.unit}" }
            }
            val stage = if (snapshot.stage == "READ_OK" && readings.isEmpty()) "STALE" else snapshot.stage
            return "KX11 $stage ${snapshot.channels} ${readings.joinToString()}".trimEnd()
        }
    }

    private data class Snapshot(val stage: String, val channels: String, val frame: ProjectionVehicleFrame)

    private class Poller(private val app: Context) : Closeable {
        val listeners = mutableSetOf<GeelyVehiclePropertyReader>()
        private val main = Handler(Looper.getMainLooper())
        private val worker = Executors.newSingleThreadScheduledExecutor()
        private val sdk = Kx11Sdk(app)
        private val bindings by lazy {
            app.resources.openRawResource(R.raw.xingyue_l_kx11_properties).bufferedReader().use {
                Kx11Sensor.parse(it.readText())
            }
        }
        @Volatile var snapshot = Snapshot("CONNECTING", sdk.channels, ProjectionVehicleFrame())
            private set
        private val task = worker.scheduleWithFixedDelay(::read, 0, 1, TimeUnit.SECONDS)

        private fun read() {
            val started = SystemClock.elapsedRealtime()
            val result = runCatching {
                sdk.connect(started)
                bindings.mapNotNull { binding -> sdk.read(binding)?.let { binding.field to it } }.toMap()
            }
            val frame = ProjectionVehicleFrame(started, result.getOrDefault(emptyMap()))
            val stage = when {
                result.isFailure -> "READ_ERROR"
                frame.values.isEmpty() -> "NO_VALUES"
                else -> "READ_OK"
            }
            snapshot = Snapshot(stage, sdk.channels, frame)
            val subscribers = synchronized(lock) { listeners.filter { it.dispatch.shouldSend(frame, stage) } }
            if (subscribers.isEmpty()) return
            main.post {
                subscribers.forEach { if (!it.closed) it.onFrame(frame) }
            }
        }

        override fun close() {
            task.cancel(false)
            worker.execute { sdk.close() }
            worker.shutdown()
        }
    }
}

/** Cache methods, not readings: some firmware only implements the second getter. */
internal class Kx11SensorGetters(private val manager: Any) {
    private val methods = listOf("getSensorLatestValue", "getSensorValue").mapNotNull { name ->
        runCatching { manager.javaClass.getMethod(name, Integer.TYPE) }.getOrNull()
    }

    fun read(binding: Kx11Sensor): ProjectionVehicleValue? {
        for (method in methods) {
            val raw = runCatching { method.invoke(manager, binding.id) as? Number }.getOrNull() ?: continue
            return binding.decode(raw.toDouble())
        }
        return null
    }
}

/** Worker-confined, read-only ADAPT API adapter. */
private class Kx11Sdk(private val app: Context) : Closeable {
    private var car: Any? = null
    private var function: Any? = null
    private var sensor: Any? = null
    private var sensorGetters: Kx11SensorGetters? = null
    private var listener: Any? = null
    private val registered = mutableSetOf<Int>()
    private var retryAt = 0L
    val channels: String get() = "car=${car != null} car_function=${function != null} sensor_manager=${sensor != null}"

    fun connect(now: Long) {
        if (car != null && sensor != null && listener != null) return
        if (now < retryAt) return
        retryAt = now + 5_000L
        if (car == null) {
            val type = carClass(app) ?: return
            car = type.getMethod("create", Context::class.java).invoke(null, app)
        }
        val target = car ?: return
        fun resolve(vararg names: String) = names.firstNotNullOfOrNull { name ->
            runCatching { target.javaClass.getMethod(name).invoke(target) }.getOrNull()
        }
        if (function == null) function = resolve("getICarFunction", "getCarFunction", "getFunction",
            "getCarFunctionManager", "getICarFunctionManager")
        if (sensor == null) sensor = resolve("getSensorManager", "getISensor", "getSensor")
        val manager = sensor ?: return
        if (sensorGetters == null) sensorGetters = Kx11SensorGetters(manager)
        if (listener == null) listener = runCatching {
            val type = Class.forName("com.ecarx.xui.adaptapi.car.sensor.ISensor\$ISensorListener", false,
                manager.javaClass.classLoader)
            // Registration enables latest-value reads. Never cache callback values across polls.
            Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
                when (method.name) {
                    "hashCode" -> System.identityHashCode(proxy)
                    "equals" -> proxy === args?.firstOrNull()
                    "toString" -> "KX11 sensor listener"
                    else -> null
                }
            }
        }.getOrNull()
    }

    fun read(binding: Kx11Sensor): ProjectionVehicleValue? {
        val manager = sensor ?: return null
        val callback = listener
        if (callback != null && binding.id !in registered && manager.listen("registerListener", callback, binding.id)) {
            registered += binding.id
        }
        return sensorGetters?.read(binding)
    }

    private fun Any.listen(name: String, callback: Any, vararg ids: Int): Boolean = runCatching {
        javaClass.methods.any { method ->
            method.name == name && method.parameterTypes.size == ids.size + 1 &&
                method.parameterTypes.first().isInstance(callback) &&
                method.invoke(this, callback, *ids.toTypedArray()) != false
        }
    }.getOrDefault(false)

    override fun close() {
        val manager = sensor ?: return
        val callback = listener ?: return
        if (registered.isNotEmpty() && !manager.listen("unregisterListener", callback)) {
            registered.forEach { manager.listen("unregisterListener", callback, it) }
        }
        registered.clear()
    }

    private fun carClass(context: Context): Class<*>? {
        fun load(loader: ClassLoader) = runCatching {
            Class.forName("com.ecarx.xui.adaptapi.car.Car", false, loader)
        }.getOrNull()
        val parent = context.classLoader
        load(parent)?.let { return it }
        val jars = listOf("/system/framework", "/system_ext/framework", "/vendor/framework")
            .flatMap { runCatching { File(it).listFiles()?.toList() }.getOrNull().orEmpty() }
            .filter { it.isFile && it.canRead() && it.extension == "jar" &&
                (it.name.contains("ecarx", true) || it.name.contains("adaptapi", true)) }
            .sortedBy { it.absolutePath }
        val framework = if (jars.isEmpty()) parent else runCatching {
            PathClassLoader(jars.joinToString(File.pathSeparator) { it.absolutePath }, parent)
        }.getOrDefault(parent)
        load(framework)?.let { return it }
        return runCatching {
            val settings = context.packageManager.getApplicationInfo("com.geely.settings", PackageManager.GET_SHARED_LIBRARY_FILES)
            check(settings.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
            val paths = (settings.sharedLibraryFiles.orEmpty().toList() + listOfNotNull(settings.sourceDir) +
                settings.splitSourceDirs.orEmpty().toList()).filter { File(it).canRead() }
            if (paths.isEmpty()) null else load(PathClassLoader(paths.joinToString(File.pathSeparator), framework))
        }.getOrNull()
    }
}
