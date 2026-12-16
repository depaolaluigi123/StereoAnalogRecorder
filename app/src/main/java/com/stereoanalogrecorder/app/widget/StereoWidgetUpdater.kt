package com.stereoanalogrecorder.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.stereoanalogrecorder.app.R
import com.stereoanalogrecorder.app.StereoAnalogRecorderApp
import com.stereoanalogrecorder.app.audio.AlsaGainController
import com.stereoanalogrecorder.app.settings.GainControlMode
import com.stereoanalogrecorder.app.settings.LocaleManager
import com.stereoanalogrecorder.app.settings.MeterStyle
import com.stereoanalogrecorder.app.settings.RecordFormat
import com.stereoanalogrecorder.app.state.MicStateStore
import com.stereoanalogrecorder.app.ui.MeterViewBase
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders the Stereo Analog Recorder widget from [MicStateStore]. Meter
 * redraws are throttled so the ~15 fps capture updates do not flood the binder.
 */
object StereoWidgetUpdater {

    private const val THROTTLE_MS = 100L
    private const val METER_W = 100
    private const val METER_H = 162
    private const val ANALOG_SIZE = 120

    private val handler = Handler(Looper.getMainLooper())
    private var pending = false

    private val trackColor = Color.rgb(38, 53, 46)   // dark_meter_track
    private val safeColor = Color.rgb(76, 175, 80)   // dark_meter_safe
    private val warnColor = Color.rgb(255, 179, 0)   // dark_meter_warn
    private val peakColor = Color.rgb(239, 83, 80)   // dark_meter_peak
    private val needleColor = Color.rgb(232, 242, 236)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun scheduleUpdate(context: Context) {
        if (pending) return
        val appContext = context.applicationContext
        if (!hasWidgets(appContext)) return
        pending = true
        handler.postDelayed({
            pending = false
            updateAll(appContext)
        }, THROTTLE_MS)
    }

    fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(
            ComponentName(appContext, StereoWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        val app = appContext as? StereoAnalogRecorderApp ?: return
        val views = buildViews(appContext, app, app.micStateStore.snapshot())
        for (id in ids) manager.updateAppWidget(id, views)
    }

    private fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return manager.getAppWidgetIds(
            ComponentName(context, StereoWidgetProvider::class.java)
        ).isNotEmpty()
    }

    private fun buildViews(
        context: Context,
        app: StereoAnalogRecorderApp,
        state: MicStateStore.State
    ): RemoteViews {
        val localized = LocaleManager.wrapContext(context, app.preferences)
        val views = RemoteViews(context.packageName, R.layout.widget_stereo)

        val primary = ContextCompat.getColor(context, R.color.dark_text_primary)
        val secondary = ContextCompat.getColor(context, R.color.dark_text_secondary)
        val accent = ContextCompat.getColor(context, R.color.dark_accent)
        val reduce = ContextCompat.getColor(context, R.color.dark_gain_reduce)
        val active = ContextCompat.getColor(context, R.color.dark_gain_active)
        val lockedColor = if (state.isRecording) secondary else primary

        val controller = AlsaGainController.get(context)
        val analogReady = controller.isAnalogGainReady
        val effectiveGain = state.gainControlMode == GainControlMode.ANALOG_GAIN &&
            (!controller.isInitialized || analogReady)
        val range = controller.mic1ControlRange()
        val useRaw = effectiveGain && analogReady && range != null

        // Static labels (app language, not system language).
        views.setTextViewText(R.id.widget_control_label, localized.getString(R.string.widget_label_control))
        views.setTextViewText(R.id.widget_format_label, localized.getString(R.string.widget_label_format))
        views.setTextViewText(R.id.widget_sample_label, localized.getString(R.string.widget_label_sample_rate))
        views.setTextViewText(R.id.widget_bitrate_label, localized.getString(R.string.widget_label_bitrate))
        views.setTextViewText(R.id.widget_meter_label, localized.getString(R.string.widget_label_meter_style))

        // Top row: control type, format, record/stop.
        views.setTextViewText(
            R.id.widget_control,
            localized.getString(if (effectiveGain) R.string.widget_control_gain else R.string.widget_control_level)
        )
        views.setTextColor(R.id.widget_control, lockedColor)
        views.setOnClickPendingIntent(
            R.id.widget_control,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_TOGGLE_CONTROL, WidgetIntents.REQ_TOGGLE_CONTROL)
        )

        val formatText = when (state.recordFormat) {
            RecordFormat.WAV16 -> R.string.widget_format_wav16
            RecordFormat.WAV24 -> R.string.widget_format_wav24
            RecordFormat.M4A -> R.string.widget_format_m4a
        }
        views.setTextViewText(R.id.widget_format, localized.getString(formatText))
        views.setTextColor(R.id.widget_format, lockedColor)
        views.setOnClickPendingIntent(
            R.id.widget_format,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_TOGGLE_FORMAT, WidgetIntents.REQ_TOGGLE_FORMAT)
        )

        views.setTextViewText(
            R.id.widget_record,
            if (state.isRecording) {
                localized.getString(R.string.widget_recording, formatElapsed(state.elapsedMs))
            } else {
                localized.getString(R.string.widget_record)
            }
        )
        views.setTextColor(R.id.widget_record, Color.WHITE)
        views.setInt(
            R.id.widget_record,
            "setBackgroundResource",
            if (state.isRecording) R.drawable.bg_widget_stop else R.drawable.bg_widget_record
        )
        views.setOnClickPendingIntent(
            R.id.widget_record,
            WidgetIntents.activity(context, WidgetIntents.ACTION_RECORD_TOGGLE, WidgetIntents.REQ_RECORD_TOGGLE)
        )

        // Second row: sample rate dropdown, bitrate dropdown (M4A only), meter style.
        views.setTextViewText(
            R.id.widget_sample_rate,
            localized.getString(R.string.widget_sample_rate_format, state.sampleRateHz)
        )
        views.setTextColor(R.id.widget_sample_rate, lockedColor)
        views.setOnClickPendingIntent(
            R.id.widget_sample_rate,
            WidgetIntents.activity(context, WidgetIntents.ACTION_PANEL_SAMPLE, WidgetIntents.REQ_PANEL_SAMPLE)
        )

        val showBitrate = state.recordFormat == RecordFormat.M4A
        views.setViewVisibility(R.id.widget_bitrate_col, if (showBitrate) View.VISIBLE else View.GONE)
        if (showBitrate) {
            views.setTextViewText(
                R.id.widget_bitrate,
                localized.getString(R.string.widget_bitrate_format, state.aacBitrateKbps)
            )
            views.setTextColor(R.id.widget_bitrate, lockedColor)
            views.setOnClickPendingIntent(
                R.id.widget_bitrate,
                WidgetIntents.activity(context, WidgetIntents.ACTION_PANEL_BITRATE, WidgetIntents.REQ_PANEL_BITRATE)
            )
        }

        views.setTextViewText(
            R.id.widget_meter_style,
            localized.getString(
                if (state.meterStyle == MeterStyle.ANALOG) R.string.widget_meter_analog else R.string.widget_meter_digital
            )
        )
        views.setTextColor(R.id.widget_meter_style, primary)
        views.setOnClickPendingIntent(
            R.id.widget_meter_style,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_TOGGLE_METER, WidgetIntents.REQ_TOGGLE_METER)
        )

        // Vertical meters side by side.
        views.setImageViewBitmap(R.id.widget_meter1, drawMeter(state.meterStyle, state.meterDb1, state.peakDb1))
        views.setImageViewBitmap(R.id.widget_meter2, drawMeter(state.meterStyle, state.meterDb2, state.peakDb2))

        // Peak values under each meter; tap resets that channel's peak.
        views.setTextViewText(R.id.widget_peak1, formatPeak(localized, state.peakDb1))
        views.setTextViewText(R.id.widget_peak2, formatPeak(localized, state.peakDb2))
        views.setTextColor(R.id.widget_peak1, if (state.peakDb1 >= 0f) peakColor else secondary)
        views.setTextColor(R.id.widget_peak2, if (state.peakDb2 >= 0f) peakColor else secondary)
        views.setOnClickPendingIntent(
            R.id.widget_peak1,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_RESET_PEAK, WidgetIntents.REQ_PEAK_M1) {
                it.putExtra(WidgetIntents.EXTRA_CHANNEL, 1)
            }
        )
        views.setOnClickPendingIntent(
            R.id.widget_peak2,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_RESET_PEAK, WidgetIntents.REQ_PEAK_M2) {
                it.putExtra(WidgetIntents.EXTRA_CHANNEL, 2)
            }
        )

        // Gain values, +/- buttons and link flag.
        val raw1 = if (useRaw && range != null) {
            ((state.gainMic1Db / range.stepDb) + range.defaultVal).roundToInt().coerceIn(range.min, range.max)
        } else null
        val raw2 = if (useRaw && range != null) {
            ((state.gainMic2Db / range.stepDb) + range.defaultVal).roundToInt().coerceIn(range.min, range.max)
        } else null
        views.setTextViewText(R.id.widget_gain1_value, formatGain(localized, state.gainMic1Db, raw1))
        views.setTextViewText(R.id.widget_gain2_value, formatGain(localized, state.gainMic2Db, raw2))
        views.setTextColor(R.id.widget_gain1_value, gainColor(state.gainMic1Db, raw1, primary, accent, reduce, active))
        views.setTextColor(R.id.widget_gain2_value, gainColor(state.gainMic2Db, raw2, primary, accent, reduce, active))
        views.setTextColor(R.id.widget_gain1_minus, primary)
        views.setTextColor(R.id.widget_gain1_plus, primary)
        views.setTextColor(R.id.widget_gain2_minus, primary)
        views.setTextColor(R.id.widget_gain2_plus, primary)

        views.setOnClickPendingIntent(
            R.id.widget_gain1_minus,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_GAIN_DELTA, WidgetIntents.REQ_GAIN_M1_MINUS) {
                it.putExtra(WidgetIntents.EXTRA_MIC_INDEX, 0).putExtra(WidgetIntents.EXTRA_DELTA, -1)
            }
        )
        views.setOnClickPendingIntent(
            R.id.widget_gain1_plus,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_GAIN_DELTA, WidgetIntents.REQ_GAIN_M1_PLUS) {
                it.putExtra(WidgetIntents.EXTRA_MIC_INDEX, 0).putExtra(WidgetIntents.EXTRA_DELTA, 1)
            }
        )
        views.setOnClickPendingIntent(
            R.id.widget_gain2_minus,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_GAIN_DELTA, WidgetIntents.REQ_GAIN_M2_MINUS) {
                it.putExtra(WidgetIntents.EXTRA_MIC_INDEX, 1).putExtra(WidgetIntents.EXTRA_DELTA, -1)
            }
        )
        views.setOnClickPendingIntent(
            R.id.widget_gain2_plus,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_GAIN_DELTA, WidgetIntents.REQ_GAIN_M2_PLUS) {
                it.putExtra(WidgetIntents.EXTRA_MIC_INDEX, 1).putExtra(WidgetIntents.EXTRA_DELTA, 1)
            }
        )

        views.setTextViewText(
            R.id.widget_link,
            localized.getString(if (state.linkGains) R.string.widget_link_on else R.string.widget_link_off)
        )
        views.setTextColor(R.id.widget_link, if (state.linkGains) accent else secondary)
        views.setInt(
            R.id.widget_link,
            "setBackgroundResource",
            if (state.linkGains) R.drawable.bg_widget_chip_active else R.drawable.bg_widget_chip
        )
        views.setOnClickPendingIntent(
            R.id.widget_link,
            WidgetIntents.broadcast(context, WidgetIntents.ACTION_TOGGLE_LINK, WidgetIntents.REQ_TOGGLE_LINK)
        )

        return views
    }

    private fun formatGain(localized: Context, db: Int, raw: Int?): String {
        if (raw != null) return raw.toString()
        return when {
            db > 0 -> localized.getString(R.string.widget_gain_db_positive, db)
            db < 0 -> localized.getString(R.string.widget_gain_db_negative, db)
            else -> localized.getString(R.string.widget_gain_db_zero)
        }
    }

    private fun formatPeak(localized: Context, db: Float): String {
        if (db.isInfinite() || db.isNaN()) return "−∞ dB"
        if (db >= 0f) return localized.getString(R.string.clip_label)
        return localized.getString(R.string.peak_format, db)
    }

    private fun gainColor(
        db: Int,
        raw: Int?,
        primary: Int,
        accent: Int,
        reduce: Int,
        active: Int
    ): Int = when {
        raw != null -> if (raw == 0) primary else accent
        db < 0 -> reduce
        db > 0 -> active
        else -> primary
    }

    private fun formatElapsed(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }

    private fun drawMeter(style: MeterStyle, db: Float, peakDb: Float): Bitmap {
        if (style == MeterStyle.ANALOG) {
            // Square bitmap and a circular arc: fitCenter in the ImageView keeps
            // the real proportions at every widget size.
            val bitmap = Bitmap.createBitmap(ANALOG_SIZE, ANALOG_SIZE, Bitmap.Config.ARGB_8888)
            drawAnalogMeter(Canvas(bitmap), db)
            return bitmap
        }
        val bitmap = Bitmap.createBitmap(METER_W, METER_H, Bitmap.Config.ARGB_8888)
        drawDigitalMeter(Canvas(bitmap), db, peakDb)
        return bitmap
    }

    private fun drawDigitalMeter(canvas: Canvas, db: Float, peakDb: Float) {
        val w = METER_W.toFloat()
        val h = METER_H.toFloat()
        val pad = 3f
        val gap = 2.5f
        val segments = 16
        val segH = (h - 2f * pad - gap * (segments - 1)) / segments
        val segW = w * 0.58f
        val xc = w / 2f
        val level = MeterViewBase.dbToLevel(db)
        val lit = (level * segments).toInt().coerceIn(0, segments)
        paint.style = Paint.Style.FILL
        val radius = (segW / 3f).coerceAtMost(3.5f)
        for (i in 0 until segments) {
            val ratio = i.toFloat() / (segments - 1)
            paint.color = when {
                i >= lit -> trackColor
                ratio >= 0.86f -> peakColor
                ratio >= 0.70f -> warnColor
                else -> safeColor
            }
            val yTop = h - pad - (i + 1) * segH - i * gap
            rect.set(xc - segW / 2f, yTop, xc + segW / 2f, yTop + segH)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        val peakLevel = MeterViewBase.dbToLevel(peakDb)
        if (peakLevel > 0f) {
            paint.color = needleColor
            val y = h - pad - peakLevel * (h - 2f * pad)
            canvas.drawRect(xc - segW / 2f - 3f, (y - 1f).coerceAtLeast(0f), xc + segW / 2f + 3f, (y + 1f).coerceAtMost(h), paint)
        }
    }

    private fun drawAnalogMeter(canvas: Canvas, db: Float) {
        val size = ANALOG_SIZE.toFloat()
        val pivotX = size / 2f
        val pivotY = size * 0.90f
        val radius = size * 0.40f
        rect.set(pivotX - radius, pivotY - radius, pivotX + radius, pivotY + radius)
        val stroke = 5f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND

        // Semicircle from left to right over the top, as in the app's VU meter.
        paint.color = trackColor
        canvas.drawArc(rect, 180f, 180f, false, paint)
        paint.color = safeColor
        canvas.drawArc(rect, 180f, 126f, false, paint)
        paint.color = warnColor
        canvas.drawArc(rect, 306f, 27f, false, paint)
        paint.color = peakColor
        canvas.drawArc(rect, 333f, 27f, false, paint)

        paint.strokeWidth = 2.5f
        paint.color = Color.rgb(155, 176, 164)
        for (t in listOf(0.25f, 0.5f, 0.7f, 0.85f)) {
            val a = Math.toRadians((180f + t * 180f).toDouble())
            val c = cos(a).toFloat()
            val s = sin(a).toFloat()
            canvas.drawLine(
                pivotX + c * radius * 0.93f, pivotY + s * radius * 0.93f,
                pivotX + c * radius * 1.02f, pivotY + s * radius * 1.02f,
                paint
            )
        }

        val level = MeterViewBase.dbToLevel(db)
        val angle = Math.toRadians((180f + level * 180f).toDouble())
        val nx = pivotX + cos(angle).toFloat() * radius * 0.88f
        val ny = pivotY + sin(angle).toFloat() * radius * 0.88f
        paint.color = needleColor
        paint.strokeWidth = 3.5f
        canvas.drawLine(pivotX, pivotY, nx, ny, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(pivotX, pivotY, 4.5f, paint)
    }
}
