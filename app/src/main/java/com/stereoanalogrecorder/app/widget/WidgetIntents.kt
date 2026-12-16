package com.stereoanalogrecorder.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * PendingIntents used by the home screen widget. Instant controls go to a
 * BroadcastReceiver; dropdown panels and record/stop open a transparent
 * activity (a background receiver cannot start a microphone foreground
 * service or show a dialog on recent Android versions).
 */
object WidgetIntents {
    const val ACTION_TOGGLE_CONTROL = "com.stereoanalogrecorder.app.widget.TOGGLE_CONTROL"
    const val ACTION_TOGGLE_FORMAT = "com.stereoanalogrecorder.app.widget.TOGGLE_FORMAT"
    const val ACTION_TOGGLE_METER = "com.stereoanalogrecorder.app.widget.TOGGLE_METER"
    const val ACTION_TOGGLE_LINK = "com.stereoanalogrecorder.app.widget.TOGGLE_LINK"
    const val ACTION_GAIN_DELTA = "com.stereoanalogrecorder.app.widget.GAIN_DELTA"
    const val ACTION_RESET_PEAK = "com.stereoanalogrecorder.app.widget.RESET_PEAK"
    const val ACTION_RECORD_TOGGLE = "com.stereoanalogrecorder.app.widget.RECORD_TOGGLE"
    const val ACTION_PANEL_SAMPLE = "com.stereoanalogrecorder.app.widget.PANEL_SAMPLE"
    const val ACTION_PANEL_BITRATE = "com.stereoanalogrecorder.app.widget.PANEL_BITRATE"

    const val EXTRA_MIC_INDEX = "mic_index"
    const val EXTRA_DELTA = "delta"
    const val EXTRA_CHANNEL = "channel"

    const val REQ_TOGGLE_CONTROL = 21
    const val REQ_TOGGLE_FORMAT = 22
    const val REQ_TOGGLE_METER = 23
    const val REQ_TOGGLE_LINK = 24
    const val REQ_GAIN_M1_MINUS = 25
    const val REQ_GAIN_M1_PLUS = 26
    const val REQ_GAIN_M2_MINUS = 27
    const val REQ_GAIN_M2_PLUS = 28
    const val REQ_PANEL_SAMPLE = 29
    const val REQ_PANEL_BITRATE = 30
    const val REQ_RECORD_TOGGLE = 31
    const val REQ_PEAK_M1 = 32
    const val REQ_PEAK_M2 = 33

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun broadcast(
        context: Context,
        action: String,
        requestCode: Int,
        configure: (Intent) -> Unit = {}
    ): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java)
            .setAction(action)
            .also(configure)
        return PendingIntent.getBroadcast(context, requestCode, intent, FLAGS)
    }

    fun activity(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, WidgetActionActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, requestCode, intent, FLAGS)
    }
}
