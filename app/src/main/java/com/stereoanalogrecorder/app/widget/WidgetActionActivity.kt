package com.stereoanalogrecorder.app.widget

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.stereoanalogrecorder.app.R
import com.stereoanalogrecorder.app.StereoAnalogRecorderApp
import com.stereoanalogrecorder.app.service.RecordingService
import com.stereoanalogrecorder.app.settings.LocaleManager
import com.stereoanalogrecorder.app.settings.PreferencesRepository

/**
 * Transparent activity used by the widget for record/stop and for the two
 * dropdown panels (sample rate, bitrate). It opens no app screen.
 */
class WidgetActionActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val app = application as? StereoAnalogRecorderApp ?: run { finish(); return }
        val localized = LocaleManager.wrapContext(this, app.preferences)
        when (intent?.action) {
            WidgetIntents.ACTION_RECORD_TOGGLE -> {
                toggleRecording(app, localized)
                finish()
            }
            WidgetIntents.ACTION_PANEL_SAMPLE -> showSampleRatePanel(app, localized)
            WidgetIntents.ACTION_PANEL_BITRATE -> showBitratePanel(app, localized)
            else -> finish()
        }
    }

    private fun toggleRecording(app: StereoAnalogRecorderApp, localized: Context) {
        val state = app.micStateStore.snapshot()
        if (state.isRecording) {
            RecordingService.stop(this)
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(
                this,
                localized.getString(R.string.widget_mic_permission_needed),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        RecordingService.start(
            this,
            state.recordFormat,
            state.aacBitrateKbps,
            state.sampleRateHz
        )
    }

    private fun showSampleRatePanel(app: StereoAnalogRecorderApp, localized: Context) {
        if (app.micStateStore.snapshot().isRecording) {
            showLocked(localized)
            return
        }
        val rates = PreferencesRepository.ALLOWED_SAMPLE_RATES
        if (rates.isEmpty()) { finish(); return }
        val labels = rates.map { localized.getString(R.string.sample_rate_format, it) }
        val checked = rates.indexOf(app.micStateStore.snapshot().sampleRateHz)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(localized.getString(R.string.sample_rate_label))
            .setSingleChoiceItems(labels.toTypedArray(), checked) { d, which ->
                app.micStateStore.setSampleRateHz(rates[which])
                d.dismiss()
                finish()
            }
            .setNegativeButton(localized.getString(R.string.close)) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
        dialog.setOnDismissListener {
            if (!isFinishing) finish()
        }
    }

    private fun showBitratePanel(app: StereoAnalogRecorderApp, localized: Context) {
        if (app.micStateStore.snapshot().isRecording) {
            showLocked(localized)
            return
        }
        val bitrates = PreferencesRepository.ALLOWED_BITRATES
        if (bitrates.isEmpty()) { finish(); return }
        val labels = bitrates.map { localized.getString(R.string.bitrate_format, it) }
        val checked = bitrates.indexOf(app.micStateStore.snapshot().aacBitrateKbps)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(localized.getString(R.string.bitrate_label))
            .setSingleChoiceItems(labels.toTypedArray(), checked) { d, which ->
                app.micStateStore.setAacBitrateKbps(bitrates[which])
                d.dismiss()
                finish()
            }
            .setNegativeButton(localized.getString(R.string.close)) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
        dialog.setOnDismissListener {
            if (!isFinishing) finish()
        }
    }

    private fun showLocked(localized: Context) {
        Toast.makeText(
            this,
            localized.getString(R.string.widget_stop_to_change),
            Toast.LENGTH_SHORT
        ).show()
        finish()
    }
}
