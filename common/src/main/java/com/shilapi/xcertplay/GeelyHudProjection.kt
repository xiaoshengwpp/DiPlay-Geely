// carlito | Navigation and calibrated vehicle cards share one secondary-display window.
package com.shilapi.xcertplay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.shilapi.xcertplay.glance.CarPlayGlance
import com.shilapi.xcertplay.host.R
import com.shilapi.xcertplay.hud.CarPlayHudGuidance
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

// Never assume a display role from its name, resolution or enumeration order.
internal fun Display.isProjectionTarget(context: Context): Boolean =
    android.os.Build.VERSION.SDK_INT >= 26 && isValid && displayId != Display.DEFAULT_DISPLAY &&
        displayId != (context as? Activity)?.window?.peekDecorView()?.display?.displayId &&
        state == Display.STATE_ON && flags and Display.FLAG_PRIVATE == 0

internal data class GeelyHudDisplay(
    val id: Int,
    val name: String,
    val width: Int,
    val height: Int,
)

/** CarPlay maneuver projection for a Geely head unit's secondary HUD display. */
internal object GeelyHudProjection : DisplayManager.DisplayListener {
    private const val TAG = "DiPlay-GeelyHud"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activityRef: WeakReference<Activity>? = null
    private var displayManager: DisplayManager? = null
    private var windowManager: WindowManager? = null
    private var hudView: GeelyProjectionView? = null
    private var vehicleReader: GeelyVehiclePropertyReader? = null
    private var vehicleFrame = ProjectionVehicleFrame()
    private var windowStage = "IDLE"
    private var clockRunning = false
    private var cachedDisplayContext: Context? = null
    fun hostDisplayId(): Int? = activityRef?.get()?.window?.peekDecorView()?.display?.displayId

    private val refreshValues = object : Runnable {
        override fun run() {
            if (!CarPlayGlance.snapshot().connected || activityRef?.get()?.let { Settings.canDrawOverlays(it) } != true) {
                refresh()
                return
            }
            hudView?.invalidate()
            if (clockRunning) mainHandler.postDelayed(this, 1_000L)
        }
    }
    private var attachedDisplayId = Display.INVALID_DISPLAY
    private var attachedWidth = 0
    private var attachedHeight = 0
    private var guidance: CarPlayHudGuidance? = null
    private var navigationHidden = false

    fun attach(activity: Activity) {
        mainHandler.post {
            if (activityRef?.get() !== activity) {
                detachWindow()
                displayManager?.unregisterDisplayListener(this)
                activityRef = WeakReference(activity)
                displayManager = activity.getSystemService(DisplayManager::class.java)
                displayManager?.registerDisplayListener(this, mainHandler)
            }
            refresh()
        }
    }

    fun detach(activity: Activity) {
        mainHandler.post {
            if (activityRef?.get() !== activity) return@post
            detachWindow()
            guidance = null
            navigationHidden = false
            displayManager?.unregisterDisplayListener(this)
            displayManager = null
            activityRef = null
        }
    }

    /** Route guidance is event driven: only an explicit clear removes the card. */
    fun update(value: CarPlayHudGuidance?) {
        mainHandler.post {
            val activity = activityRef?.get() ?: return@post
            guidance = value
            val view = hudView
            // Layout, geometry and session events independently drive refresh(). A null
            // maneuver can also mean disconnection, so never skip that lifecycle check.
            if (value != null && view != null && !activity.isFinishing && !activity.isDestroyed &&
                CarPlayGlance.snapshot().connected && Settings.canDrawOverlays(activity) &&
                AirPlayPersistence.loadGeelyHudEnabled(activity) &&
                attachedDisplayId == AirPlayPersistence.loadGeelyHudDisplayId(activity) &&
                view.display?.let { it.isProjectionTarget(activity) &&
                    it.name == AirPlayPersistence.loadGeelyHudDisplayName(activity) } == true) {
                view.guidance = value.takeUnless { navigationHidden }
            } else refresh()
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        AirPlayPersistence.saveGeelyHudEnabled(context, enabled)
        if (enabled && context is Activity && !Settings.canDrawOverlays(context)) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            }.onFailure { Log.w(TAG, "Could not open HUD display permission settings", it) }
        }
        mainHandler.post { if (enabled) navigationHidden = false; refresh() }
    }

    fun availableDisplays(context: Context): List<GeelyHudDisplay> =
        context.getSystemService(DisplayManager::class.java)?.displays.orEmpty()
            .asSequence()
            .filter { it.isProjectionTarget(context) }
            .map {
                val (width, height) = displaySize(context, it)
                GeelyHudDisplay(
                    id = it.displayId,
                    name = it.name,
                    width = width,
                    height = height,
                )
            }
            .sortedBy(GeelyHudDisplay::id)
            .toList()

    fun selectDisplay(context: Context, display: GeelyHudDisplay?) {
        AirPlayPersistence.saveGeelyHudDisplay(
            context,
            display?.id ?: Display.INVALID_DISPLAY,
            display?.name,
        )
        mainHandler.post(::refresh)
    }

    // carlito | The editor, gesture and live window must agree on exactly the same display.
    fun selectedDisplay(context: Context): GeelyHudDisplay? {
        val displays = availableDisplays(context)
        val id = AirPlayPersistence.loadGeelyHudDisplayId(context)
        val name = AirPlayPersistence.loadGeelyHudDisplayName(context)
        return displays.firstOrNull { it.id == id && it.name == name }
    }

    fun setScale(context: Context, percent: Int) {
        AirPlayPersistence.saveGeelyHudScalePercent(context, percent)
        mainHandler.post {
            hudView?.scalePercent = percent
            refresh()
        }
    }

    fun applyLayout() = mainHandler.post(::refresh)
    fun currentGuidance(): CarPlayHudGuidance? = guidance
    fun currentVehicleFrame(): ProjectionVehicleFrame = vehicleFrame

    fun threeFingerEnabled(context: Context) = context.getSharedPreferences("geely_projection_layout", Context.MODE_PRIVATE)
        .getBoolean("three_finger_navigation", false)
    fun setThreeFingerEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences("geely_projection_layout", Context.MODE_PRIVATE).edit()
            .putBoolean("three_finger_navigation", enabled).apply()
    }

    /** carlito | Switch only the guidance element; vehicle cards keep their own visibility. */
    fun flyNavigation(activity: Activity): Int {
        if (guidance == null) return com.shilapi.xcertplay.host.R.string.projection_no_guidance
        if (!Settings.canDrawOverlays(activity)) return com.shilapi.xcertplay.host.R.string.projection_permission_required
        val selected = selectedDisplay(activity)
        if (selected == null) return com.shilapi.xcertplay.host.R.string.projection_select_display
        if (GeelyProjectionLayout.load(activity).none { it.field == ProjectionField.NAVIGATION && it.visible })
            return com.shilapi.xcertplay.host.R.string.projection_add_navigation
        if (!AirPlayPersistence.loadGeelyHudEnabled(activity)) return R.string.projection_open_failed
        navigationHidden = !navigationHidden
        refresh()
        return if (!navigationHidden && hudView == null) com.shilapi.xcertplay.host.R.string.projection_open_failed
            else if (navigationHidden) com.shilapi.xcertplay.host.R.string.projection_navigation_hidden
            else com.shilapi.xcertplay.host.R.string.projection_navigation_shown
    }

    fun diagnosticReport(context: Context): String {
        val selectedId = AirPlayPersistence.loadGeelyHudDisplayId(context)
        val selectedName = AirPlayPersistence.loadGeelyHudDisplayName(context).orEmpty()
        val displays = availableDisplays(context)
        return buildString {
            append("enabled=${AirPlayPersistence.loadGeelyHudEnabled(context)} ")
            append("overlayPermission=${Settings.canDrawOverlays(context)} ")
            append("selectedId=$selectedId selectedName=${selectedName.ifBlank { "none" }} ")
            append("scale=${AirPlayPersistence.loadGeelyHudScalePercent(context)}% ")
            append("attachedId=$attachedDisplayId attachedSize=${attachedWidth}x$attachedHeight")
            append(" stage=$windowStage vehicle=${vehicleReader?.stage ?: "IDLE"}")
            appendLine()
            append("availableDisplays=")
            if (displays.isEmpty()) append("none") else append(
                displays.joinToString { "${it.id}:${it.name}:${it.width}x${it.height}" },
            )
        }
    }

    override fun onDisplayAdded(displayId: Int) = onDisplayChanged(displayId)
    override fun onDisplayRemoved(displayId: Int) {
        if (displayId != attachedDisplayId) return
        detachWindow()
        windowStage = "DISPLAY_SELECTION_REQUIRED"
    }
    override fun onDisplayChanged(displayId: Int) {
        val activity = activityRef?.get() ?: return
        if (displayId != attachedDisplayId && displayId != AirPlayPersistence.loadGeelyHudDisplayId(activity)) return
        cachedDisplayContext = null
        refresh()
    }

    private fun refresh() {
        val activity = activityRef?.get()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            detachWindow()
            return
        }
        if (!AirPlayPersistence.loadGeelyHudEnabled(activity)) {
            windowStage = "DISABLED"
            detachWindow()
            return
        }
        if (!CarPlayGlance.snapshot().connected) {
            windowStage = "DISCONNECTED"
            guidance = null
            navigationHidden = false
            detachWindow()
            return
        }
        val elements = GeelyProjectionLayout.load(activity)
        val hasContent = elements.any { it.visible && (!navigationHidden || it.field != ProjectionField.NAVIGATION) }
        if (android.os.Build.VERSION.SDK_INT < 26 || !Settings.canDrawOverlays(activity) || !hasContent) {
            windowStage = if (!Settings.canDrawOverlays(activity)) "OVERLAY_PERMISSION_REQUIRED" else "WAITING_FOR_CONTENT"
            detachWindow()
            return
        }
        val id = AirPlayPersistence.loadGeelyHudDisplayId(activity)
        val name = AirPlayPersistence.loadGeelyHudDisplayName(activity)
        val display = displayManager?.getDisplay(id)?.takeIf { it.name == name && it.isProjectionTarget(activity) }
        if (display == null) {
            windowStage = "DISPLAY_SELECTION_REQUIRED"
            detachWindow()
            return
        }
        val displayContext = cachedDisplayContext?.takeIf { attachedDisplayId == id }
            ?: activity.createDisplayContext(display)
        val metrics = displayContext.resources.displayMetrics
        val displayWidth = metrics.widthPixels
        val displayHeight = metrics.heightPixels
        if (attachedDisplayId != display.displayId ||
            attachedWidth != displayWidth || attachedHeight != displayHeight
        ) {
            detachWindow()
            val manager = displayContext.getSystemService(WindowManager::class.java) ?: return
            val view = GeelyProjectionView(displayContext)
            val params = WindowManager.LayoutParams(
                displayWidth,
                displayHeight,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                title = "DiPlay HUD Navigation"
            }
            try {
                manager.addView(view, params)
                windowManager = manager
                hudView = view
                attachedDisplayId = display.displayId
                attachedWidth = displayWidth
                attachedHeight = displayHeight
            } catch (error: RuntimeException) {
                windowStage = "WINDOW_REJECTED:${error.javaClass.simpleName}"
                Log.w(TAG, "Could not open the HUD display", error)
                runCatching { manager.removeViewImmediate(view) }
                return
            }
        }
        cachedDisplayContext = displayContext
        if (elements.any { it.visible && it.field.property != null }) {
            if (vehicleReader == null) vehicleReader = GeelyVehiclePropertyReader(activity) { value ->
                vehicleFrame = value; hudView?.vehicle = value
            }
        } else stopVehicleReader()
        hudView?.apply {
            this.elements = elements
            this.scalePercent = AirPlayPersistence.loadGeelyHudScalePercent(activity)
            this.guidance = GeelyHudProjection.guidance.takeUnless { navigationHidden }
            this.vehicle = vehicleFrame
        }
        windowStage = "ACTIVE"
        // Session end and layout changes arrive through applyLayout() even without a route.
        val showClock = elements.any { it.visible && it.field == ProjectionField.CLOCK }
        if (showClock != clockRunning) {
            clockRunning = showClock
            if (showClock) mainHandler.postDelayed(refreshValues, 1_000L)
            else mainHandler.removeCallbacks(refreshValues)
        }
    }

    private fun displaySize(context: Context, display: Display): Pair<Int, Int> {
        val metrics = context.createDisplayContext(display).resources.displayMetrics
        return (metrics.widthPixels.takeIf { it > 0 } ?: display.mode.physicalWidth) to
            (metrics.heightPixels.takeIf { it > 0 } ?: display.mode.physicalHeight)
    }

    private fun detachWindow() {
        cachedDisplayContext = null
        clockRunning = false
        mainHandler.removeCallbacks(refreshValues)
        stopVehicleReader()
        val current = hudView
        hudView = null
        runCatching { current?.let { windowManager?.removeViewImmediate(it) } }
        windowManager = null
        attachedDisplayId = Display.INVALID_DISPLAY
        attachedWidth = 0
        attachedHeight = 0
    }

    private fun stopVehicleReader() {
        if (vehicleReader == null) return
        vehicleReader?.close(); vehicleReader = null
        vehicleFrame = ProjectionVehicleFrame()
        hudView?.vehicle = vehicleFrame
    }
}

internal class GeelyHudGuidanceView(context: Context, initialScalePercent: Int) : View(context) {
    var scalePercent = initialScalePercent
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    var guidance: CarPlayHudGuidance? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(115, 255, 198)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val roadPaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val etaPaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(214, 224, 236)
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val arrow = Path()
    private val arrivalDate = Date()
    private val arrivalFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val route = guidance ?: return
        val checkpoint = canvas.save()
        val contentScale = scalePercent / 100f
        canvas.scale(contentScale, contentScale, width * 0.5f, height * 0.5f)
        val heightScale = min(height.toFloat(), width * 0.45f)
        val centerY = height * 0.5f
        val iconSize = heightScale * 0.47f
        val left = width * 0.22f
        drawArrow(canvas, route.maneuverCode, left, centerY, iconSize)

        val distance = if (route.distanceMeters >= 1_000) {
            String.format(Locale.getDefault(), "%.1f km", route.distanceMeters / 1_000f)
        } else {
            String.format(Locale.getDefault(), "%d m", route.distanceMeters.coerceAtLeast(0))
        }
        val textLeft = width * 0.43f
        accent.textSize = heightScale * 0.19f
        canvas.drawText(distance, textLeft, centerY + accent.textSize * 0.18f, accent)
        if (route.road.isNotBlank()) {
            roadPaint.textSize = heightScale * 0.095f
            val maxWidth = (width - textLeft - width * 0.07f).coerceAtLeast(0f)
            val road = TextUtils.ellipsize(route.road, roadPaint, maxWidth, TextUtils.TruncateAt.END)
            canvas.drawText(road.toString(), textLeft, centerY + accent.textSize * 0.75f, roadPaint)
        }
        // The remaining distance and the iPhone's arrival time share the last line of the card.
        val info = buildList {
            route.remainingMeters?.takeIf { it > 0L }?.let { meters ->
                add(context.getString(R.string.turn_card_info_km, meters / 1000.0))
            }
            route.arrivalEpochSeconds?.takeIf { it > 0L }?.let { epoch ->
                arrivalDate.time = epoch * 1000L
                val arrival = arrivalFormat.format(arrivalDate)
                add(context.getString(R.string.turn_card_info_arrival, arrival))
            }
        }
        if (info.isNotEmpty()) {
            etaPaint.textSize = heightScale * 0.115f
            val maxWidth = (width - textLeft - width * 0.07f).coerceAtLeast(0f)
            val text = TextUtils.ellipsize(info.joinToString(" · "), etaPaint, maxWidth, TextUtils.TruncateAt.END)
            val baseline = if (route.road.isNotBlank()) {
                centerY + accent.textSize * 0.75f + etaPaint.textSize * 1.2f
            } else {
                centerY + accent.textSize * 1.05f
            }
            canvas.drawText(text.toString(), textLeft, baseline, etaPaint)
        }
        canvas.restoreToCount(checkpoint)
    }

    private fun drawArrow(canvas: Canvas, maneuver: Int, x: Float, y: Float, size: Float) {
        arrow.reset()
        when (maneuver) {
            1, 2 -> {
                arrow.moveTo(18f, 36f); arrow.lineTo(18f, 0f)
                arrow.quadTo(18f, -20f, -2f, -20f); arrow.lineTo(-38f, -20f)
                arrow.moveTo(-22f, -34f); arrow.lineTo(-38f, -20f); arrow.lineTo(-22f, -6f)
            }
            3, 5 -> {
                arrow.moveTo(18f, 36f); arrow.lineTo(18f, 0f); arrow.lineTo(-28f, -36f)
                arrow.moveTo(-30f, -16f); arrow.lineTo(-28f, -36f); arrow.lineTo(-8f, -36f)
            }
            7, 8 -> {
                arrow.moveTo(22f, 36f); arrow.lineTo(22f, -8f)
                arrow.cubicTo(22f, -48f, -22f, -48f, -22f, -8f); arrow.lineTo(-22f, 16f)
                arrow.moveTo(-36f, 0f); arrow.lineTo(-22f, 16f); arrow.lineTo(-8f, 0f)
            }
            11 -> {
                arrow.moveTo(0f, 36f); arrow.lineTo(0f, -38f)
                arrow.moveTo(-14f, -22f); arrow.lineTo(0f, -38f); arrow.lineTo(14f, -22f)
            }
            else -> return
        }
        val checkpoint = canvas.save()
        canvas.translate(x, y)
        val scale = size / 88f
        canvas.scale(if (maneuver in listOf(2, 5, 8)) -scale else scale, scale)
        accent.style = Paint.Style.STROKE
        accent.strokeWidth = 9f
        accent.strokeCap = Paint.Cap.ROUND
        accent.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(arrow, accent)
        accent.style = Paint.Style.FILL
        canvas.restoreToCount(checkpoint)
    }
}
