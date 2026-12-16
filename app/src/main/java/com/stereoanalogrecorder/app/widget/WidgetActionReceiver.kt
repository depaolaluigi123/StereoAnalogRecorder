package com.stereoanalogrecorder.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.stereoanalogrecorder.app.R
import com.stereoanalogrecorder.app.StereoAnalogRecorderApp
import com.stereoanalogrecorder.app.audio.AlsaGainController
import com.stereoanalogrecorder.app.audio.CaptureSession
import com.stereoanalogrecorder.app.audio.GainStep
import com.stereoanalogrecorder.app.settings.GainControlMode
import com.stereoanalogrecorder.app.settings.LocaleManager
import com.stereoanalogrecorder.app.settings.RecordFormat

/** Instant widget buttons: switches, link flag and gain +/-. */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? StereoAnalogRecorderApp ?: return
        val store = app.micStateStore
        val localized = LocaleManager.wrapContext(context, app.preferences)
        val state = store.snapshot()

        when (intent.action) {
            WidgetIntents.ACTION_TOGGLE_CONTROL -> {
                if (state.isRecording) {
                    toastLocked(context, localized)
                    return
                }
                if (state.gainControlMode == GainControlMode.ANALOG_GAIN) {
                    store.setGainControlMode(GainControlMode.LEVEL)
                    store.setGainMic1(0)
                    store.setGainMic2(0)
                } else {
                    val controller = AlsaGainController.get(context)
                    if (!controller.isInitialized) controller.initialize()
                    if (controller.isAnalogGainReady) {
                        store.setGainControlMode(GainControlMode.ANALOG_GAIN)
                        store.setGainMic1(0)
                        store.setGainMic2(0)
                    } else {
                        Toast.makeText(
                            context,
                            localized.getString(R.string.widget_root_needed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            WidgetIntents.ACTION_TOGGLE_FORMAT -> {
                if (state.isRecording) {
                    toastLocked(context, localized)
                    return
                }
                val next = when (state.recordFormat) {
                    RecordFormat.WAV16 -> RecordFormat.WAV24
                    RecordFormat.WAV24 -> RecordFormat.M4A
                    RecordFormat.M4A -> RecordFormat.WAV16
                }
                store.setRecordFormat(next)
            }

            WidgetIntents.ACTION_TOGGLE_METER -> {
                store.setMeterStyle(
                    if (state.meterStyle == com.stereoanalogrecorder.app.settings.MeterStyle.DIGITAL)
                        com.stereoanalogrecorder.app.settings.MeterStyle.ANALOG
                    else
                        com.stereoanalogrecorder.app.settings.MeterStyle.DIGITAL
                )
            }

            WidgetIntents.ACTION_TOGGLE_LINK -> {
                store.setLinkGains(!state.linkGains)
            }

            WidgetIntents.ACTION_RESET_PEAK -> {
                val channel = intent.getIntExtra(WidgetIntents.EXTRA_CHANNEL, 1)
                CaptureSession.get()?.resetPeak(channel)
                store.resetPeak(channel)
            }

            WidgetIntents.ACTION_GAIN_DELTA -> {
                val mic = intent.getIntExtra(WidgetIntents.EXTRA_MIC_INDEX, 0)
                val delta = intent.getIntExtra(WidgetIntents.EXTRA_DELTA, 0)
                if (delta == 0) return
                val controller = AlsaGainController.get(context)
                if (state.gainControlMode == GainControlMode.ANALOG_GAIN &&
                    !controller.isInitialized
                ) {
                    controller.initialize()
                }
                val current = if (mic == 0) state.gainMic1Db else state.gainMic2Db
                val next = GainStep.nextAdjustedDb(
                    currentDb = current,
                    delta = delta,
                    gainControlMode = state.gainControlMode,
                    analogGainReady = controller.isAnalogGainReady,
                    range = controller.mic1ControlRange(),
                    maxGainScale = state.maxGainScale
                ) ?: return
                if (mic == 0) store.setGainMic1(next) else store.setGainMic2(next)
            }
        }
        StereoWidgetUpdater.scheduleUpdate(context)
    }

    private fun toastLocked(context: Context, localized: Context) {
        Toast.makeText(
            context,
            localized.getString(R.string.widget_stop_to_change),
            Toast.LENGTH_SHORT
        ).show()
    }
}
