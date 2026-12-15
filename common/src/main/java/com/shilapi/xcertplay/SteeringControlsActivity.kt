package com.shilapi.xcertplay

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shilapi.xcertplay.host.R

/** Passive while visible. A physical press selects a key; only an explicit choice saves it. */
class SteeringControlsActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var assign: Button
    private var selected: Int? = null
    private val observer: (GeelySteeringKeyEvent) -> Unit = { event ->
        selected = event.keyCode
        updateSelection()
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLocale.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val inset = (INSET_DP * resources.displayMetrics.density).toInt()
            setPadding(inset, inset, inset, inset)
        }
        content.addView(TextView(this).apply {
            setTextAppearance(android.R.style.TextAppearance_Large)
            setText(R.string.settings_steering_controls)
        })
        status = TextView(this)
        content.addView(status)
        assign = Button(this).apply {
            setText(R.string.steering_assign)
            setOnClickListener { selected?.let(::choose) }
        }
        content.addView(assign)
        content.addView(Button(this).apply {
            setText(R.string.steering_reset)
            setOnClickListener {
                SteeringProfiles.reset(this@SteeringControlsActivity)
                updateSelection()
            }
        })
        content.addView(Button(this).apply {
            setText(android.R.string.ok)
            setOnClickListener { finish() }
        })
        setContentView(ScrollView(this).apply { addView(content) })
    }

    override fun onStart() {
        super.onStart()
        selected = null
        updateSelection()
        if (GeelyInputSettings.enabled(this) && GeelyWheelKeys.serviceUsable(this)) {
            GeelyWheelKeys.observe(this, observer)
        } else status.setText(R.string.steering_unavailable)
    }

    override fun onStop() {
        GeelyWheelKeys.removeObserver(observer)
        super.onStop()
    }

    private fun updateSelection() {
        val code = selected
        assign.isEnabled = code != null
        if (code == null) return status.setText(R.string.steering_waiting)
        val action = SteeringProfiles.load(this)[code]
        status.text = getString(R.string.steering_selected, code, getString(action?.title ?: R.string.steering_none))
    }

    private fun choose(code: Int) {
        val actions = SteeringAction.entries
        val labels = actions.map { getString(it.title) } + getString(R.string.steering_none)
        AlertDialog.Builder(this)
            .setTitle(status.text)
            .setItems(labels.toTypedArray()) { _, index ->
                SteeringProfiles.bind(this, code, actions.getOrNull(index))
                updateSelection()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private companion object { const val INSET_DP = 16 }
}
