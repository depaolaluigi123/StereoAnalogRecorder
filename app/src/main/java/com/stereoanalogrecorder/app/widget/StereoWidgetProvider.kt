package com.stereoanalogrecorder.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

/** Home screen controls and meters for Stereo Analog Recorder. */
class StereoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        StereoWidgetUpdater.updateAll(context)
    }

    override fun onEnabled(context: Context) {
        StereoWidgetUpdater.updateAll(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        StereoWidgetUpdater.updateAll(context)
    }
}
